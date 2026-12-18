package com.fangkuai.fk.seckill.service.impl;

import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fangkuai.common.to.mq.SeckillOrderTo;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.seckill.feign.CouponFeignService;
import com.fangkuai.fk.seckill.feign.ProductFeignService;
import com.fangkuai.fk.seckill.interceptor.LoginUserInterceptor;
import com.fangkuai.fk.seckill.service.SeckillService;
import com.fangkuai.fk.seckill.to.SeckillSkuRedisTo;
import com.fangkuai.fk.seckill.vo.SeckillSessionGroupVo;
import com.fangkuai.fk.seckill.vo.SeckillSessionWithSkusVo;
import com.fangkuai.fk.seckill.vo.SeckillSkuVo;
import com.fangkuai.fk.seckill.vo.SkuInfoVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RSemaphore;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 秒杀服务 - 业务实现
 *
 * <p>Redis 里一共三套 key：
 * <ul>
 *   <li>{@code seckill:session:<开始时间戳>_<结束时间戳>} → List，存这个场次下所有商品的 "场次id_skuId"</li>
 *   <li>{@code seckill:sku:} → Hash，field 是 "场次id_skuId"，value 是 SeckillSkuRedisTo 的 JSON</li>
 *   <li>{@code seckill:stock:<随机码>} → Redisson 信号量，剩多少件可卖</li>
 * </ul>
 * 注意 hash 的 field 必须是「场次id_skuId」：kill 用 killId 去取，也就是这个拼接值。
 *
 * @author fk
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SeckillServiceImpl implements SeckillService {

    private final String SESSION_CACHE_PREFIX = "seckill:session:";
    private final String SKUKILL_CACHE_PREFIX = "seckill:sku:";
    private final String SKU_STOCK_SEMAPHORE = "seckill:stock:";

    /** 一天的毫秒数，算"往后看几天"用 */
    private static final long MILLIS_OF_DAY = 24L * 60 * 60 * 1000;

    private final CouponFeignService couponFeignService;
    private final ProductFeignService productFeignService;
    private final StringRedisTemplate redisTemplate;
    private final RedissonClient redissonClient;
    private final RabbitTemplate rabbitTemplate;

    //TODO 每个数据都有过期时间，后续流程简化了地址这些
    @Override
    public String kill(String killId, String key, Integer num) {

        // 1、登录用户（LoginUserInterceptor 在 /kill 上已经拦过一道，这里再兜一次底）
        MemberResponseVo user = LoginUserInterceptor.loginUser.get();
        if (user == null) {
            return null;
        }

        // 2、从 redis 取出这个秒杀商品；hash 的 field 是 "场次id_skuId"，也就是请求里的 killId
        BoundHashOperations<String, String, String> hashOps = redisTemplate.boundHashOps(SKUKILL_CACHE_PREFIX);
        String s = hashOps.get(killId);
        if (StringUtils.isEmpty(s)) {
            // 没预热过，或者 killId 拼错了
            return null;
        }
        SeckillSkuRedisTo redis = JSON.parseObject(s, SeckillSkuRedisTo.class);

        // 3、校验活动时间（原来 StartTime 取的是 getEndTime()，条件几乎永远不成立，秒杀永远进不来）
        long time = System.currentTimeMillis();
        if (redis.getStartTime() == null || redis.getEndTime() == null
                || time < redis.getStartTime() || time > redis.getEndTime()) {
            return null;
        }
        long ttl = redis.getEndTime() - time;

        // 4、校验随机码和秒杀 id：killId 必须等于 "场次id_skuId"
        String randomCode = redis.getRandomCode();
        String skuId = redis.getPromotionSessionId() + "_" + redis.getSkuId();
        if (!StringUtils.equals(randomCode, key) || !StringUtils.equals(killId, skuId)) {
            return null;
        }

        // 5、校验购买数量：不能超过每人限购（原来只判了上界，num<=0 也能过）
        if (num == null || num <= 0 || num > redis.getSeckillLimit()) {
            return null;
        }

        // 6、限购：同一用户同一件商品只能下一单，这个 key 到秒杀结束自动过期
        String rediskey = user.getId() + "_" + skuId;
        Boolean isBuy = redisTemplate.opsForValue().setIfAbsent(rediskey, num.toString(), ttl, TimeUnit.MILLISECONDS);
        if (!Boolean.TRUE.equals(isBuy)) {
            // 已经买过
            return null;
        }

        // 7、扣库存：信号量抢购，抢不到要把上面的限购标记删掉，否则这个人再也买不了
        RSemaphore semaphore = redissonClient.getSemaphore(SKU_STOCK_SEMAPHORE + redis.getRandomCode());
        if (!semaphore.tryAcquire(num)) {
            redisTemplate.delete(rediskey);
            log.warn("秒杀库存不足，memberId={}, skuId={}, num={}", user.getId(), redis.getSkuId(), num);
            return null;
        }

        // 8、秒杀成功：快速下单 —— 这里不建单，只发 MQ 交给订单服务异步建单（削峰）
        String orderSn = IdWorker.getTimeId();
        SeckillOrderTo orderTo = new SeckillOrderTo();
        orderTo.setOrderSn(orderSn);
        orderTo.setMemberId(user.getId());
        // 用户名快照：订单服务建单时写入 oms_order.member_username（它没有 session，拿不到）
        orderTo.setMemberUsername(user.getUsername());
        orderTo.setNum(num);
        orderTo.setPromotionSessionId(redis.getPromotionSessionId());
        orderTo.setSkuId(redis.getSkuId());
        orderTo.setSeckillPrice(redis.getSeckillPrice());
        // 交换机 / routingKey 和订单服务 MyRabbitMQConfig 里声明的一致
        rabbitTemplate.convertAndSend("order-event-exchange", "order.seckill.order", orderTo);
        log.info("秒杀成功，orderSn={}, memberId={}, skuId={}, num={}", orderSn, user.getId(), redis.getSkuId(), num);

        return orderSn;
    }

    @Override
    public SeckillSkuRedisTo getSkuSeckillInfo(Long skuId) {
        BoundHashOperations<String, String, String> hashOps = redisTemplate.boundHashOps(SKUKILL_CACHE_PREFIX);

        Set<String> keys = hashOps.keys();
        // 原来是 keys != null || keys.size() > 0：keys 为 null 时直接 NPE，条件也写反了
        if (keys != null && !keys.isEmpty()) {
            // 场次 id 可能是多位数，所以是 \d+ 而不是 \d，否则 10 号场次就匹配不到
            String regx = "\\d+_" + skuId;
            for (String key : keys) {
                if (Pattern.matches(regx, key)) {
                    String json = hashOps.get(key);
                    if (StringUtils.isEmpty(json)) {
                        continue;
                    }
                    SeckillSkuRedisTo skuRedisTo = JSON.parseObject(json, SeckillSkuRedisTo.class);

                    Long current = new Date().getTime();

                    if (current < skuRedisTo.getStartTime() || current > skuRedisTo.getEndTime()) {
                        // 不在活动时间内：不告诉前端随机码，避免提前构造秒杀地址
                        skuRedisTo.setRandomCode(null);
                    }
                    return skuRedisTo;

                }
            }
        }
        return null;
    }

    /**
     * 首页秒杀楼层：当前时间所在场次的全部秒杀商品
     *
     * <p>【两层 Sentinel 保护】
     * 1) {@code @SentinelResource}：把整个方法声明成一个 Sentinel 资源
     *    "getCurrentSeckillSkusResource"，被限流/熔断时走 blockHandler，
     *    在 Sentinel 控制台里能按资源名（而不是 URL）配规则。
     * 2) {@code SphU.entry("seckillSkus")}：方法内部更细的埋点，用来统计/限制
     *    真正访问 Redis 的那段（首页楼层是高频读，Redis 也要保护）。
     *
     * 注意：这两处都要求 sentinel 的注解切面生效（spring-cloud-starter-alibaba-sentinel
     * 会自动注册 SentinelResourceAspect），本项目 seckill 的 pom 已经带了这个 starter。
     * 之前全项目一处 @SentinelResource 都没有，等于限流只剩网关/URL 级 429，没有业务降级。
     */
    @SentinelResource(value = "getCurrentSeckillSkusResource", blockHandler = "blockHandler")
    @Override
    public List<SeckillSkuRedisTo> currentSeckillSkus() {

        try (Entry entry = SphU.entry("seckillSkus")) {
            //1.确定当前时间属于哪个秒杀场次
            Long time = new Date().getTime();

            Set<String> keys = redisTemplate.keys(SESSION_CACHE_PREFIX + "*");
            if (keys == null || keys.isEmpty()) {
                return null;
            }
            for (String key : keys){
                String replace = key.replace(SESSION_CACHE_PREFIX, "");
                String[] s = replace.split("_");
                if (s.length < 2) {
                    continue;
                }
                Long start = Long.parseLong(s[0]);
                Long end = Long.parseLong(s[1]);
                if (time >= start && time <= end){
                    List<String> range = redisTemplate.opsForList().range(key, -100, 100);
                    if (range == null || range.isEmpty()) {
                        return null;
                    }
                    BoundHashOperations<String, String, String> hashops = redisTemplate.boundHashOps(SKUKILL_CACHE_PREFIX);
                    // 原来是 multiGet(Collections.singleton(range))：把整个 List 当成一个 field 去查，永远查不到
                    List<String> list = hashops.multiGet(range);
                    if (list != null){
                        return list.stream()
                                .filter(Objects::nonNull)
                                .map((obj) -> JSON.parseObject(obj, SeckillSkuRedisTo.class))
                                .collect(Collectors.toList());
                    }
                    return null;
                }
            }
        } catch (BlockException e) {
            // 被限流：走到这里说明 SphU.entry 拿不到令牌（注意和 blockHandler 是两条不同的路径）
            log.warn("秒杀楼层被限流，resource=seckillSkus：{}", e.getMessage());
            return null;
        }

        //2.获取这个秒杀需要的所有商品信息
        return null;
    }

    /**
     * {@code @SentinelResource} 的降级方法（被限流/熔断时调用）
     *
     * <p>方法名必须和注解里的 blockHandler 一致，返回值/参数必须和原方法一致，
     * 且【末尾多一个 BlockException 参数】，否则运行时会报"blockHandler 找不到"。
     */
    public List<SeckillSkuRedisTo> blockHandler(BlockException e) {
        log.error("资源 getCurrentSeckillSkusResource 被限流了：{}", e.getMessage());
        return null;
    }

    /* ==================== 秒杀页：场次列表（顶部那排 tab） ==================== */

    /**
     * 列出未来 N 天内还没结束的场次，每个场次带上它的商品
     *
     * <p>数据全在 Redis：{@code seckill:session:<start>_<end>} 是场次（List，元素是"场次id_skuId"），
     * {@code seckill:sku:} 是 Hash（field 同名，value 是 SeckillSkuRedisTo 的 JSON）。
     * 也就是把 {@link #currentSeckillSkus()} 的"只挑当前时间那一场"改成"把窗口内的场次都分组返回"。
     *
     * <p>几个刻意的处理：
     * <ul>
     *   <li>已结束的场次直接踢掉（end &lt; now），不然 tab 会越积越多；</li>
     *   <li>商品里的 startTime/endTime <b>以场次 key 为准覆盖</b>，避免历史脏数据和 tab 对不上；</li>
     *   <li>任何 Redis 异常都返回空列表 —— 秒杀页要能"空着但别 500"。</li>
     * </ul>
     */
    @Override
    public List<SeckillSessionGroupVo> listSessionGroups(int daysAhead) {
        Set<String> keys;
        try {
            keys = redisTemplate.keys(SESSION_CACHE_PREFIX + "*");
        } catch (Exception e) {
            log.warn("读取秒杀场次失败（Redis 不可用？）：{}", e.getMessage());
            return Collections.emptyList();
        }
        if (keys == null || keys.isEmpty()) {
            return Collections.emptyList();
        }

        long now = System.currentTimeMillis();
        long deadline = now + Math.max(1, daysAhead) * MILLIS_OF_DAY;

        BoundHashOperations<String, String, String> hashOps = redisTemplate.boundHashOps(SKUKILL_CACHE_PREFIX);
        List<SeckillSessionGroupVo> groups = new ArrayList<>();

        for (String key : keys) {
            long[] range = parseSessionRange(key);
            if (range == null) {
                continue;
            }

            long start = range[0];
            long end = range[1];
            // 已结束的不展示；太远的也不展示（tab 上排不下，也没人看）
            if (end < now || start > deadline) {
                continue;
            }

            List<String> fields = redisTemplate.opsForList().range(key, 0, -1);
            if (fields == null || fields.isEmpty()) {
                continue;
            }

            List<String> jsons = hashOps.multiGet(fields);
            if (jsons == null || jsons.isEmpty()) {
                continue;
            }

            List<SeckillSkuRedisTo> skus = new ArrayList<>();
            for (String json : jsons) {
                if (json == null) {
                    continue;
                }
                SeckillSkuRedisTo to = JSON.parseObject(json, SeckillSkuRedisTo.class);
                if (to == null) {
                    continue;
                }
                // 时间以场次 key 为准：增量预热过的商品可能还带着上一次的 endTime
                to.setStartTime(start);
                to.setEndTime(end);
                skus.add(to);
            }
            if (skus.isEmpty()) {
                continue;
            }

            SeckillSessionGroupVo group = new SeckillSessionGroupVo();
            group.setSessionId(skus.get(0).getPromotionSessionId());
            group.setStartTime(start);
            group.setEndTime(end);
            group.setLabel(formatSessionTime(start));
            group.setState(now < start ? "UPCOMING" : "RUNNING");
            group.setSkus(skus);
            groups.add(group);
        }

        groups.sort(Comparator.comparing(SeckillSessionGroupVo::getStartTime));
        return groups;
    }

    /** 从 seckill:session:&lt;start&gt;_&lt;end&gt; 里解析时间区间；格式不对返回 null（跳过脏 key） */
    private long[] parseSessionRange(String key) {
        String suffix = key.replace(SESSION_CACHE_PREFIX, "");
        String[] parts = suffix.split("_");
        if (parts.length < 2) {
            return null;
        }
        try {
            return new long[]{Long.parseLong(parts[0]), Long.parseLong(parts[1])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 毫秒时间戳 -> "20:00"（按服务器时区格式化，前端就不用各算各的） */
    private static String formatSessionTime(long millis) {
        LocalDateTime time = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
        return time.format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    @Override
    public void uploadSeckillSkuLatest3Days() {
        //1.扫描需要秒杀的活动
        R session = couponFeignService.late3DaySesson();
        if (session.getCode() == 0){
            List<SeckillSessionWithSkusVo> sessionData = session.getData(new TypeReference<List<SeckillSessionWithSkusVo>>() {});
            // 优惠券服务查不到数据时会回 null，不判断的话下面 stream 直接 NPE
            if (sessionData == null || sessionData.isEmpty()) {
                log.info("最近 3 天没有需要预热的秒杀场次");
                return;
            }
            //缓存到redis
            //1.缓存活动信息
            saveSessionInfos(sessionData);

            //2.缓存活动的关联商品信息
            saveSessionSkuInfos(sessionData);
        }

    }

    private void saveSessionSkuInfos(List<SeckillSessionWithSkusVo> sessionData) {
        sessionData.stream().forEach(session ->{
            if (session.getStartTime() == null || session.getEndTime() == null
                    || session.getRelationSkus() == null || session.getRelationSkus().isEmpty()) {
                return;
            }
            Long startTime = session.getStartTime().getTime();
            Long endTime = session.getEndTime().getTime();
            String key = SESSION_CACHE_PREFIX + startTime + "_" + endTime;
            Boolean b = redisTemplate.hasKey(key);
            // hasKey 返回 Boolean，直接 if(!b) 在 b 为 null 时会 NPE
            if (!Boolean.TRUE.equals(b)) {
                List<String> collect = session.getRelationSkus()
                        .stream().map(item -> item.getPromotionSessionId() +"_" + item.getSkuId().toString()).collect(Collectors.toList());

                redisTemplate.opsForList().leftPushAll(key, collect);
                // 场次列表只在这个场次期间有用：过期后自动清掉，避免 seckill:session:* 越积越多
                long ttl = endTime - System.currentTimeMillis() + MILLIS_OF_DAY;
                if (ttl > 0) {
                    redisTemplate.expire(key, ttl, TimeUnit.MILLISECONDS);
                }
            }
            });

    }

    private void saveSessionInfos(List<SeckillSessionWithSkusVo> sessions) {
        sessions.stream().forEach(session -> {
            if (session.getStartTime() == null || session.getEndTime() == null
                    || session.getRelationSkus() == null || session.getRelationSkus().isEmpty()) {
                return;
            }
            long startTime = session.getStartTime().getTime();
            long endTime = session.getEndTime().getTime();
            // 这里缓存的是「秒杀商品」，必须用 SKUKILL_CACHE_PREFIX（seckill:sku:），
            // 原来写成了 SESSION_CACHE_PREFIX（seckill:session:），而 kill / 详情页都是从 seckill:sku: 里读的，
            // 结果就是预热"成功"但一条都查不到
            BoundHashOperations<String, String, String> ops = redisTemplate.boundHashOps(SKUKILL_CACHE_PREFIX);
            session.getRelationSkus().stream().forEach(seckillSkuVo -> {
                // hash 的 field 必须和 kill 里的 killId 一致：场次id_skuId
                String skuKey = seckillSkuVo.getPromotionSessionId() + "_" + seckillSkuVo.getSkuId();
                String existJson = ops.get(skuKey);
                if (StringUtils.isNotEmpty(existJson)) {
                    /*
                     * 场次是按「每日」顺延的（优惠券的 getLate3DaySesson 会算出今天/明天的具体时间），
                     * 同一天场次 id 不变，所以这个 field 第二天还会命中。
                     * 必须把开始/结束时间刷新成这一次的，否则 kill() 里校验活动时间用的是旧的日期，
                     * 现象就是「页面能看到场次，但一到点抢购永远提示失败」。
                     */
                    SeckillSkuRedisTo exist = JSON.parseObject(existJson, SeckillSkuRedisTo.class);
                    if (exist != null) {
                        boolean ended = exist.getEndTime() == null
                                || exist.getEndTime() < System.currentTimeMillis();
                        if (ended) {
                            // 上一场已经结束，这次是新一轮场次：换随机码、重置库存，
                            // 否则昨天抢光的商品今天 0 库存，谁也抢不到
                            String token = UUID.randomUUID().toString().replace("-", "");
                            exist.setStartTime(startTime);
                            exist.setEndTime(endTime);
                            exist.setRandomCode(token);
                            ops.put(skuKey, JSON.toJSONString(exist));

                            RSemaphore semaphore = redissonClient.getSemaphore(SKU_STOCK_SEMAPHORE + token);
                            semaphore.trySetPermits(seckillSkuVo.getSeckillCount());
                        } else if (!Long.valueOf(startTime).equals(exist.getStartTime())
                                || !Long.valueOf(endTime).equals(exist.getEndTime())) {
                            // 同一场次内只刷新时间，随机码和已扣库存保持不动，
                            // 避免正在抢购的商品随机码失效、库存被重置
                            exist.setStartTime(startTime);
                            exist.setEndTime(endTime);
                            ops.put(skuKey, JSON.toJSONString(exist));
                        }
                    }
                    return;
                }

                // 原来是 if (!ops.hasKey(...))，判断反了（hasKey 是"已存在"），
                // 改成「不存在才新建」：第一次预热把商品写进 hash，之后只刷新时间
                SeckillSkuRedisTo redisto = new SeckillSkuRedisTo();

                //随机码（每件商品一个，秒杀地址里要带，防止提前构造请求）
                String token = UUID.randomUUID().toString().replace("-", "");

                //sku的基本信息
                R skuInfo = productFeignService.getskuinfo(seckillSkuVo.getSkuId());
                if (skuInfo.getCode() == 0){
                    SkuInfoVo skuInfoData = skuInfo.getData("skuInfo", new TypeReference<SkuInfoVo>() {});
                    redisto.setSkuInfo(skuInfoData);
                }

                //sku的秒杀信息
                BeanUtils.copyProperties(seckillSkuVo,redisto);

                //设置商品秒杀信息
                redisto.setStartTime(startTime);
                redisto.setEndTime(endTime);


                redisto.setRandomCode(token);

                String s = JSON.toJSONString(redisto);
                ops.put(skuKey, s);

                RSemaphore semaphore = redissonClient.getSemaphore(SKU_STOCK_SEMAPHORE + token);
                semaphore.trySetPermits(seckillSkuVo.getSeckillCount());
            });
        });

    }
}
