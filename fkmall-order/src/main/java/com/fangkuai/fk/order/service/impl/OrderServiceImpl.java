package com.fangkuai.fk.order.service.impl;

import com.alibaba.fastjson.TypeReference;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fangkuai.common.constant.CartConstant;
import com.fangkuai.common.constant.OrderConstant;
import com.fangkuai.common.constant.PayConstant;
import com.fangkuai.common.exception.NoStockException;
import com.fangkuai.common.merchant.MerchantContext;
import com.fangkuai.common.to.OrderTo;
import com.fangkuai.common.to.mq.SeckillOrderTo;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.order.Feign.CartFeignService;
import com.fangkuai.fk.order.Feign.MemberFeignService;
import com.fangkuai.fk.order.Feign.ProductFeignnService;
import com.fangkuai.fk.order.Feign.WmsFeignService;
import com.fangkuai.fk.order.dao.OrderItemDao;
import com.fangkuai.fk.order.entity.OrderItemEntity;
import com.fangkuai.fk.order.entity.OrderOperateHistoryEntity;
import com.fangkuai.fk.order.enume.OrderStatusEnum;
import com.fangkuai.fk.order.interceptor.LoginUserInterceptor;
import com.fangkuai.fk.order.mq.ReliableMessageSender;
import com.fangkuai.fk.order.service.OrderItemService;
import com.fangkuai.fk.order.service.OrderOperateHistoryService;
import com.fangkuai.fk.order.to.OrderCreateTo;
import com.fangkuai.fk.order.to.SpuInfoVo;
import com.fangkuai.fk.order.vo.*;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.order.dao.OrderDao;
import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.entity.PaymentInfoEntity;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.service.PaymentInfoService;


@Slf4j
@Service("orderService")
@RequiredArgsConstructor
public class OrderServiceImpl extends ServiceImpl<OrderDao, OrderEntity> implements OrderService {

    private final ThreadLocal<OrderSubmitVo> confirmVoThreadLocal = new ThreadLocal<>();

    private final OrderItemService orderItemService;
    private final OrderItemDao orderItemDao;
    private final OrderOperateHistoryService orderOperateHistoryService;
    private final MemberFeignService menberFeignService;
    private final CartFeignService cartFeignService;
    private final ThreadPoolExecutor executor;
    private final WmsFeignService wmsFeignService;
    private final StringRedisTemplate redisTemplate;
    private final ProductFeignnService productFeignnService;
    /*
     * 换成"可靠消息发送器"（mq/ReliableMessageSender）而不是直接用 RabbitTemplate：
     * 它会在发送前把消息落到 mq_message 表，发送后用 Confirm/Returns 回调改状态，
     * 再由 MessageResendScheduler 定时补发，避免消息静默丢失。
     */
    private final ReliableMessageSender reliableMessageSender;
    private final PaymentInfoService paymentInfoService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        /*
         * 这条接口同时被「后台订单管理」调用，原来是一个不带任何条件的全表分页 ——
         * 只要有一个会员登录了，就能翻到所有人的订单（订单号、收货人、手机号、金额）。
         *
         * 现在按身份分流：
         *   - 会员 session 登录（loginUser 有值）：只返回自己的订单；
         *   - 后台管理员 token 放行（loginUser 为 null，见 LoginUserInterceptor）：返回全量。
         */
        MemberResponseVo member = LoginUserInterceptor.loginUser.get();
        QueryWrapper<OrderEntity> wrapper = new QueryWrapper<>();
        if (member != null) {
            wrapper.eq("member_id", member.getId());
        }

        /*
         * 后台列表的筛选条件（都可选）。
         * 注意：前端没选时可能传空串，必须用 hasText 判 —— MySQL 里 0 = '' 为真，
         * 直接 eq 会把"不过滤"静默变成"筛 0"。
         */
        String key = str(params.get("key"));
        if (StringUtils.hasText(key)) {
            wrapper.and(w -> w.like("order_sn", key).or().like("member_username", key));
        }
        String orderSn = str(params.get("orderSn"));
        if (StringUtils.hasText(orderSn)) {
            wrapper.like("order_sn", orderSn);
        }
        String memberUsername = str(params.get("memberUsername"));
        if (StringUtils.hasText(memberUsername)) {
            wrapper.like("member_username", memberUsername);
        }
        String status = str(params.get("status"));
        if (StringUtils.hasText(status)) {
            wrapper.eq("status", status);
        }
        String payType = str(params.get("payType"));
        if (StringUtils.hasText(payType)) {
            wrapper.eq("pay_type", payType);
        }
        String startTime = str(params.get("startTime"));
        if (StringUtils.hasText(startTime)) {
            wrapper.ge("create_time", startTime);
        }
        String endTime = str(params.get("endTime"));
        if (StringUtils.hasText(endTime)) {
            wrapper.le("create_time", endTime);
        }

        wrapper.orderByDesc("create_time");
        IPage<OrderEntity> page = this.page(new Query<OrderEntity>().getPage(params), wrapper);

        return new PageUtils(page);
    }

    /**
     * 后台发货：已付款(1) -> 已发货(2)
     *
     * <p>只动四个字段（状态/物流公司/物流单号/发货时间），不用 updateById(整实体)：
     * 前端只传了物流信息，整实体更新会把没传的字段刷成 null。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delivery(OrderDeliveryVo vo) {
        OrderEntity order = getOrderByOrderSn(vo.getOrderSn());
        if (order == null) {
            throw new IllegalArgumentException("订单不存在：" + vo.getOrderSn());
        }
        if (!OrderStatusEnum.PAYED.getCode().equals(order.getStatus())) {
            throw new IllegalArgumentException("只有已付款的订单才能发货，当前状态：" + statusText(order.getStatus()));
        }

        Date now = new Date();
        boolean updated = update(new LambdaUpdateWrapper<OrderEntity>()
                .eq(OrderEntity::getId, order.getId())
                .set(OrderEntity::getStatus, OrderStatusEnum.SENDED.getCode())
                .set(OrderEntity::getDeliveryCompany, vo.getDeliveryCompany())
                .set(OrderEntity::getDeliverySn, vo.getDeliverySn())
                .set(OrderEntity::getDeliveryTime, now)
                .set(OrderEntity::getModifyTime, now));
        if (!updated) {
            throw new IllegalArgumentException("发货失败，请重试");
        }

        String note = StringUtils.hasText(vo.getNote())
                ? vo.getNote()
                : "后台发货：" + vo.getDeliveryCompany() + " " + vo.getDeliverySn();
        saveOperateHistory(order.getId(), OrderStatusEnum.SENDED.getCode(), note);
    }

    /**
     * 后台关闭订单：待付款(0) / 已付款(1) -> 已取消(4)
     *
     * <p>两种状态的处理不一样，别一把梭：
     * <ul>
     *   <li>未付款：库存还锁着，发 MQ（order.release.other）让 ware 解锁，和定时关单同一条链路</li>
     *   <li>已付款：库存已在支付成功时扣减，再发"释放库存"会把库存加回去；
     *       退款和回补必须走售后流程，这里只改状态并留痕</li>
     * </ul>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeByAdmin(OrderCloseVo vo) {
        OrderEntity order = getOrderByOrderSn(vo.getOrderSn());
        if (order == null) {
            throw new IllegalArgumentException("订单不存在：" + vo.getOrderSn());
        }
        Integer current = order.getStatus();
        boolean unpaid = OrderStatusEnum.CREATE_NEW.getCode().equals(current);
        boolean paid = OrderStatusEnum.PAYED.getCode().equals(current);
        if (!unpaid && !paid) {
            throw new IllegalArgumentException("当前状态不允许关闭：" + statusText(current));
        }

        Date now = new Date();
        boolean updated = update(new LambdaUpdateWrapper<OrderEntity>()
                .eq(OrderEntity::getId, order.getId())
                .set(OrderEntity::getStatus, OrderStatusEnum.CANCLED.getCode())
                .set(OrderEntity::getModifyTime, now));
        if (!updated) {
            throw new IllegalArgumentException("关单失败，请重试");
        }

        String note = StringUtils.hasText(vo.getNote()) ? vo.getNote() : "后台关闭订单";
        if (unpaid) {
            try {
                // 必须发 common 里的 OrderTo：Jackson2JsonMessageConverter 会把类名写进 __TypeId__，
                // 发本模块的 OrderEntity 会让 ware 反序列化失败、消息无限重投（见 closeOrder 里的注释）
                OrderTo orderTo = new OrderTo();
                BeanUtils.copyProperties(order, orderTo);
                reliableMessageSender.send(ReliableMessageSender.ORDER_EVENT_EXCHANGE,
                        ReliableMessageSender.ORDER_RELEASE_OTHER, orderTo);
            } catch (Exception e) {
                // 关单已成功，MQ 失败只记日志等补偿，不能让整个事务回滚
                log.error("关单成功，但通知库存解锁失败，orderSn={}", order.getOrderSn(), e);
            }
        } else {
            note = note + "（已付款订单：需走售后退款与库存回补）";
        }
        saveOperateHistory(order.getId(), OrderStatusEnum.CANCLED.getCode(), note);
    }

    /** 写一条订单操作历史（后台动作都要留痕，运营对账靠它） */
    private void saveOperateHistory(Long orderId, Integer orderStatus, String note) {
        saveOperateHistory(orderId, orderStatus, note, "admin");
    }

    /** 同上，但指定操作人（C 端用户取消时写"用户"，后台写"admin"） */
    private void saveOperateHistory(Long orderId, Integer orderStatus, String note, String operateMan) {
        OrderOperateHistoryEntity history = new OrderOperateHistoryEntity();
        history.setOrderId(orderId);
        history.setOrderStatus(orderStatus);
        history.setOperateMan(operateMan);
        history.setCreateTime(new Date());
        history.setNote(note);
        orderOperateHistoryService.save(history);
    }

    /**
     * 会员取消订单（C 端）：把自己名下的「待付款」订单关掉
     *
     * <p>和后台 closeByAdmin 的区别：
     * <ul>
     *   <li>只能取消自己的订单（order.memberId 必须等于当前登录会员）；</li>
     *   <li>只允许待付款(0)：已付款的要走售后退款，不能在这里直接关；</li>
     *   <li>关单动作复用 closeOrder（状态 0 -> 4 + 发 MQ 让 ware 释放锁定库存），
     *       和超时关单同一条链路。</li>
     * </ul>
     *
     * @throws IllegalArgumentException 订单不存在 / 不是本人 / 状态不允许
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelByMember(String orderSn, Long memberId) {
        OrderEntity order = getOrderByOrderSn(orderSn);
        if (order == null) {
            throw new IllegalArgumentException("订单不存在：" + orderSn);
        }
        if (memberId == null || !memberId.equals(order.getMemberId())) {
            throw new IllegalArgumentException("无权操作该订单");
        }
        if (!OrderStatusEnum.CREATE_NEW.getCode().equals(order.getStatus())) {
            throw new IllegalArgumentException("只有待付款的订单可以取消，当前状态：" + statusText(order.getStatus()));
        }

        closeOrder(order);
        saveOperateHistory(order.getId(), OrderStatusEnum.CANCLED.getCode(), "用户取消订单", "用户");
    }

    /** 状态码转中文，报错信息里给运营看，别只甩个数字 */
    private String statusText(Integer status) {
        if (status == null) {
            return "未知";
        }
        for (OrderStatusEnum item : OrderStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getMsg();
            }
        }

        return String.valueOf(status);
    }

    /** params 里的值取成去空格的字符串，null 安全 */
    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

    /**
     * 近 N 天每日订单数
     *
     * <p>一次 group by 拿到有数据的日期，再把没有订单的日期补 0 ——
     * 不补的话前端画条形图会把"没数据"和"服务挂了"混在一起。
     */
    @Override
    public List<Map<String, Object>> trend(Integer days) {
        int span = days == null || days <= 0 ? 7 : Math.min(days, 90);
        LocalDate start = LocalDate.now().minusDays(span - 1L);

        List<Map<String, Object>> rows = this.baseMapper.selectMaps(new QueryWrapper<OrderEntity>()
                .select("DATE_FORMAT(create_time, '%Y-%m-%d') AS d", "COUNT(*) AS c")
                .ge("create_time", start.atStartOfDay())
                .groupBy("DATE_FORMAT(create_time, '%Y-%m-%d')"));

        Map<String, Object> countByDay = new HashMap<>();
        for (Map<String, Object> row : rows) {
            countByDay.put(String.valueOf(row.get("d")), row.get("c"));
        }

        DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        List<Map<String, Object>> result = new ArrayList<>(span);
        for (int i = 0; i < span; i++) {
            String day = start.plusDays(i).format(dayFormat);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day);
            item.put("count", countByDay.getOrDefault(day, 0L));
            result.add(item);
        }

        return result;
    }

    /**
     * 首页看板：订单数 / 销售额（+ 商家的成本、利润、抽成）
     *
     * <p>角色判定不靠前端传参，靠网关注入的 X-Merchant-Id（MerchantContext）：
     * 前端把"商家/管理员"当参数传上来的话，随便改个参数就能越权看全平台数据。
     */
    @Override
    public Map<String, Object> dashboard(String range) {
        String key = range == null || range.isEmpty() ? "today" : range;

        // 时间区间：[start, end)
        LocalDate today = LocalDate.now();
        LocalDateTime start;
        LocalDateTime end;
        String label;
        switch (key) {
            case "7d":
                start = today.minusDays(6).atStartOfDay();
                end = LocalDateTime.now();
                label = "近七天";
                break;
            case "month":
                start = today.withDayOfMonth(1).atStartOfDay();
                end = LocalDateTime.now();
                label = "这个月";
                break;
            case "lastMonth":
                start = today.withDayOfMonth(1).minusMonths(1).atStartOfDay();
                end = today.withDayOfMonth(1).atStartOfDay();
                label = "上个月";
                break;
            case "year":
                start = today.withDayOfYear(1).atStartOfDay();
                end = LocalDateTime.now();
                label = "今年";
                break;
            case "lastYear":
                start = today.withDayOfYear(1).minusYears(1).atStartOfDay();
                end = today.withDayOfYear(1).atStartOfDay();
                label = "去年";
                break;
            case "today":
            default:
                start = today.atStartOfDay();
                end = LocalDateTime.now();
                label = "今天";
                break;
        }

        Date startDate = Date.from(start.atZone(ZoneId.systemDefault()).toInstant());
        Date endDate = Date.from(end.atZone(ZoneId.systemDefault()).toInstant());

        Long merchantId = MerchantContext.get();
        boolean merchant = merchantId != null;
        Map<String, Object> sum = orderItemDao.sumDashboard(startDate, endDate, merchantId);

        BigDecimal sales = toDecimal(sum == null ? null : sum.get("salesAmount"));
        BigDecimal cost = toDecimal(sum == null ? null : sum.get("costAmount"));
        long orderCount = 0L;
        if (sum != null && sum.get("orderCount") != null) {
            orderCount = ((Number) sum.get("orderCount")).longValue();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("range", key);
        result.put("rangeLabel", label);
        result.put("startTime", startDate);
        result.put("endTime", endDate);
        result.put("view", merchant ? "MERCHANT" : "ADMIN");
        // 两个视角都能看的：订单数、销售额
        result.put("orderCount", orderCount);
        result.put("salesAmount", sales.setScale(2, RoundingMode.HALF_UP));

        if (merchant) {
            BigDecimal profit = sales.subtract(cost);
            // 平台从商家利润抽 10%
            BigDecimal commission = profit.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
            result.put("merchantId", merchantId);
            result.put("costAmount", cost.setScale(2, RoundingMode.HALF_UP));
            result.put("profit", profit.setScale(2, RoundingMode.HALF_UP));
            result.put("commissionRate", 10);
            result.put("commission", commission);
            // 商家实际到手 = 利润 - 抽成
            result.put("netProfit", profit.subtract(commission).setScale(2, RoundingMode.HALF_UP));
        }
        // 管理员视角**不返回**成本/利润/抽成：这些是商家经营细节，页面也不该显示

        /*
         * 热门商品 Top10（两个视角都有）
         * 管理员：全平台；商家：只有自己店铺的明细（merchantId 从网关 X-Merchant-Id 来）。
         * 统计口径和上面的销售额一致：同一时间区间、同一个 merchantId 条件。
         */
        result.put("topProducts", normalizeTopProducts(
                orderItemDao.topProducts(startDate, endDate, merchantId, TOP_PRODUCT_LIMIT)));

        return result;
    }

    /** 热销榜取前多少名 */
    private static final int TOP_PRODUCT_LIMIT = 10;

    /**
     * 把 DAO 返回的 Map 规整成前端好用的结构
     *
     * <p>为什么不在 SQL 里直接算好：SUM/COUNT 出来的类型由 JDBC 决定（BigDecimal/Long），
     * 前端只关心数字，这里统一转成 BigDecimal/Long，顺便把 null 的字段兜住。
     */
    private List<Map<String, Object>> normalizeTopProducts(List<Map<String, Object>> rows) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (rows == null) {
            return list;
        }
        int rank = 0;
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            rank++;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rank", rank);
            item.put("skuId", row.get("skuId"));
            item.put("skuName", row.get("skuName"));
            item.put("pic", row.get("pic"));
            item.put("quantity", row.get("quantity") == null ? 0L : ((Number) row.get("quantity")).longValue());
            item.put("amount", toDecimal(row.get("amount")).setScale(2, RoundingMode.HALF_UP));
            item.put("orderCount", row.get("orderCount") == null ? 0L : ((Number) row.get("orderCount")).longValue());
            list.add(item);
        }
        return list;
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(String.valueOf(value));
    }

    @Override
    public OrderConfirmVo confirmOrder() throws ExecutionException, InterruptedException {
        OrderConfirmVo confirmVo = new OrderConfirmVo();
        MemberResponseVo member = LoginUserInterceptor.loginUser.get();


        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();

        CompletableFuture<Void> addressFuture = CompletableFuture.runAsync(() -> {
            // 把上下文塞进当前线程，Feign 拦截器才读得到 Cookie
            RequestContextHolder.setRequestAttributes(requestAttributes);
            try {
                //收货地址列表（按 memberId 查，本身不依赖 Cookie，但保持写法统一）
                List<MemberAddressVo> address = menberFeignService.getAddress(member.getId());
                confirmVo.setMemberAddressVos(address);
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
        }, executor);

        CompletableFuture<Void> cartFuture = CompletableFuture.runAsync(() -> {
            RequestContextHolder.setRequestAttributes(requestAttributes);
            try {
                //购物车中的购物项：购物车服务靠 Cookie 识别当前用户，这里丢了 Cookie 就会拿到空列表
                List<OrderItemVo> items = cartFeignService.getCurrentUserCartItems();
                confirmVo.setItems(items);
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
        }, executor).thenRunAsync(()->{
            List<OrderItemVo> items = confirmVo.getItems();
            // 购物车是空的就别去调远程了，空列表传过去没有意义
            if (items == null || items.isEmpty()) {
                return;
            }
            List<Long> collect = items.stream().map(OrderItemVo::getSkuId).collect(Collectors.toList());

            /*
             * 注意这里直接收 List，不套 R：
             * ware 的 WareSkuController#getSkuHasStock 返回的就是 List<SkuHasStockVo>，
             * 没有 R.ok().setData(...) 那一层。之前写成 R + getData 会反序列化失败。
             * 字段名 skuId / hasStock 和本模块的 SkuStockVo 一致，直接能转。
             */
            List<SkuStockVo> data = wmsFeignService.getSkusHasStock(collect);

            if (data != null){
                /*
                 * toMap 的两个坑一起处理：
                 *   1) value 为 null 会直接抛 NPE —— 所以过滤掉 hasStock 为 null 的记录；
                 *   2) 同一个 skuId 出现两次会抛 IllegalStateException(Duplicate key) ——
                 *      加合并函数 (a, b) -> b，重复时保留后一个，不让它炸。
                 */
                Map<Long, Boolean> map = data.stream()
                        .filter(vo -> vo.getSkuId() != null && vo.getHasStock() != null)
                        .collect(Collectors.toMap(SkuStockVo::getSkuId, SkuStockVo::getHasStock, (a, b) -> b));
                confirmVo.setStocks(map);
            }
        },executor);

        //3.查询积分用户
        Integer integration = member.getIntegration();
        confirmVo.setIntegration(integration);

        CompletableFuture.allOf(addressFuture, cartFuture).get();

        /*
         * 结算页的运费要跟着包邮走：
         * 这一单的商品全部包邮时，运费由商家承担，页面直接显示 0，
         * 和 createOrder() 里 applyFreeShipping() 的口径保持一致，
         * 否则页面算出的 payPrice 会比后端 payAmount 大，提交就报「价格有变化」。
         */
        List<Long> cartSkuIds = confirmVo.getItems() == null ? Collections.emptyList()
                : confirmVo.getItems().stream().map(OrderItemVo::getSkuId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        confirmVo.setAllFreeShipping(isAllFreeShipping(cartSkuIds));

        //为用户设置一个token，三十分钟过期时间（存在redis）
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(OrderConstant.USER_ORDER_TOKEN_PREFIX+member.getId(),token,30, TimeUnit.MINUTES);
        confirmVo.setOrderToken(token);

        return confirmVo;
    }

    @Override
    public OrderEntity getOrderByOrderSn(String orderSn) {
        // 第二个参数 false = 查到多条也不抛 TooManyResultsException（order_sn 理论上唯一，但不值得赌）
        return this.getOne(new QueryWrapper<OrderEntity>().eq("order_sn", orderSn), false);

    }

    @Override
    /*
     * 【为什么必须加 @GlobalTransactional】
     *
     * submitOrder 是一条跨服务链路：
     *   本服务：写 oms_order / oms_order_item（本地事务）
     *   ware ：锁库存 wms_ware_sku.stock_locked（远程调用，另一个库、另一个事务）
     *   MQ   ：写 mq_message 并发延迟关单消息
     *
     * 只有 @Transactional 时，本地回滚 **管不到 ware 已经提交的扣减**。
     * 实测踩过：mq_message 缺 try_count 列 -> 插入抛异常 -> 订单行回滚了，
     * 但 ware 上 sku1/sku10 的 stock_locked 一直挂着（库存泄漏），只能手工清零。
     *
     * 加 @GlobalTransactional 后，Seata AT 模式在各库 undo_log 里记前镜像，
     * 任何分支抛异常，TC 会协调所有分支按前镜像回滚 —— 订单行和库存锁一起撤。
     *
     * 前置条件（已核实）：
     *   1) fk_oms / fk_wms 都有 undo_log 表（docker/seata/undo_log.sql）
     *   2) order 是 TM（发起方），ware 是 RM（参与者），两边 seata.enabled=true，
     *      tx-service-group / vgroup-mapping 配好，TC 在 Nacos 里注册为 seata-server
     *   3) ware 的 orderLockStock 上有 @Transactional，Seata 才能拿到分支事务
     *
     * 为什么同时保留 @Transactional：前者开全局分支，后者保证本地 SQL 原子性，不冲突。
     *
     * 另外：早期那些「业务性失败」是 setCode 之后直接 return（令牌失效 / 价格不符），
     * 那时还没写任何本地数据，全局事务正常提交，不会误回滚。
     */
    @GlobalTransactional(rollbackFor = Exception.class)
    @Transactional
    public SubmitOrderResponseVo submitOrder(OrderSubmitVo vo) {
        SubmitOrderResponseVo response = new SubmitOrderResponseVo();
        response.setCode(0);

        /*
         * 前置校验：收货地址 / 应付金额
         *
         * 确认页的 addrId、payPrice 是两个隐藏域，由页面 JS 从「默认地址」回填：
         *   会员没有默认地址（default_status=1）→ 选择器 .addr-item p[def='1'] 匹配不到
         *   → addrId 为空 → buildOrder 里调 ware 的 getFare(null) → ware 返回 400
         *   → Feign 抛异常 → 整个请求 500 白页，看不出是"没地址"导致的。
         * 这里提前拦掉，返回可读提示（code=4），由 OrderWebController 转成页面提示。
         *
         * 注意：校验放在 confirmVoThreadLocal.set(vo) 之前，
         * 因为下面 buildOrder() 里会 remove()，提前 return 时就不会残留 ThreadLocal。
         */
        if (vo.getAddrId() == null) {
            response.setCode(4);
            return response;
        }
        if (vo.getPayPrice() == null) {
            // 价格没回填（同样是页面 JS 没跑到），按价格校验失败处理
            response.setCode(2);
            return response;
        }

        confirmVoThreadLocal.set(vo);

        MemberResponseVo memberResponseVo = LoginUserInterceptor.loginUser.get();


        //验证令牌
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
        String orderToken = vo.getOrderToken();
        //原子令牌验证和删除令牌
        Long result = redisTemplate.execute(new DefaultRedisScript<>(script, Long.class),
                Arrays.asList(OrderConstant.USER_ORDER_TOKEN_PREFIX + memberResponseVo.getId()),
                orderToken);
        /*
         * 令牌校验：Lua 脚本"取到且相等就删掉并 return 1，否则 return 0"，
         * 所以 1 = 校验通过，0 = 令牌无效（过期/被用过/不存在）。
         * 原来写的是 if (result == 1L) 当失败处理，正好写反了 ——
         * 表现是正常用户点提交永远"令牌过期"，反而令牌不对的时候才真的下单。
         */
        if (result == null || result == 0L) {
            response.setCode(1);
            return response;
        }else {
            //执行下单逻辑
            OrderCreateTo order = createOrder();
            //2.验证价格
            BigDecimal payAmount = order.getOrder().getPayAmount();
            BigDecimal payPrice = vo.getPayPrice();
            if (Math.abs(payAmount.subtract(payPrice).doubleValue())<0.01){
                //价格验证通过
                //3.保存订单
                saveOrder(order);
                //4.锁定库存
                WareSkuLockVo lockVo = new WareSkuLockVo();
                lockVo.setOrderSn(order.getOrder().getOrderSn());
                List<OrderItemVo> orderItemVos = order.getOrderItems().stream().map(item -> {
                    OrderItemVo orderItemVo = new OrderItemVo();
                    orderItemVo.setSkuId(item.getSkuId());
                    orderItemVo.setCount(item.getSkuQuantity());
                    orderItemVo.setTitle(item.getSkuName());
                    return orderItemVo;
                }).collect(Collectors.toList());
                lockVo.setLocks(orderItemVos);
                R r = wmsFeignService.orderLockStock(lockVo);
                if (r.getCode() == 0){
                    //成功
                    response.setOrder(order.getOrder());

                    /*
                     * 发的是 order.getOrder()（OrderEntity），不是整个 order（OrderCreateTo）。
                     * 因为 OrderCloseListener 的方法签名是 listener(OrderEntity, Channel, Message)，
                     * Jackson2JsonMessageConverter 会按目标类型反序列化：
                     * 发 OrderCreateTo 的话，消息体是 {"order":{...},"orderItems":[...]}，
                     * 转成 OrderEntity 后所有字段都是 null，关单时 getById(null) 直接失败。
                     *
                     * 走 reliableMessageSender：先落 mq_message（status=0）再发，
                     * 之后的 Confirm/Returns 回调和定时补发都在 mq 包里。
                     */
                    reliableMessageSender.send(ReliableMessageSender.ORDER_EVENT_EXCHANGE,
                            ReliableMessageSender.ORDER_CREATE_ORDER, order.getOrder());

                    /*
                     * 【下单成功后清空购物车】
                     * 提交订单成功后要清购物车：redisTemplate.delete(CART_PREFIX + memberId)。
                     * 不做的话购物车里的商品一直都在，同一批商品可以反复下单
                     * （点两次"提交订单"就生成两张一样的订单）。
                     * key 的拼法和购物车服务一致：CartConstant.CART_PREFIX + 用户id
                     * （见 CartServiceimpl#getCartKey），所以这里直接删就行。
                     */
                    redisTemplate.delete(CartConstant.CART_PREFIX + memberResponseVo.getId());

                    return response;
                }else {
                    //失败
                   String msg =r.get("msg").toString();
                   throw new NoStockException(msg);
                }

            }else {
                //价格验证失败
                response.setCode(2);
                return response;
            }

        }
//        String s = redisTemplate.opsForValue().get(OrderConstant.USER_ORDER_TOKEN_PREFIX + memberResponseVo.getId());
//        if (s != null || s.equals(orderToken)) {
//            redisTemplate.delete(OrderConstant.USER_ORDER_TOKEN_PREFIX + memberResponseVo.getId());
//
//            response.setCode(1);
//            return response;
//        }else {
//            return null;
//        }

    }

    /**
     * 保存订单数据
     * @param order
     */
    private void saveOrder(OrderCreateTo order) {
        /*
         * 【必须】保存的是 createOrder() 造好的那个订单对象。
         * 原来这里写的是 new OrderEntity()，保存进去的是一条
         * order_sn / member_id / 金额 全都是 null 的空订单。
         */
        OrderEntity orderEntity = order.getOrder();
        orderEntity.setModifyTime(new Date());
        /*
         * 【下单时间必须落库】
         * buildOrder() 只设了 modifyTime，从来没设 createTime，导致 oms_order.create_time 一直是 NULL：
         *   - 「我的订单」列表的下单时间显示为空
         *   - 任何按时间做的报表/统计都拿不到下单时刻
         * 这里补齐（只在为空时设置，重复调用不会覆盖原值）。
         */
        if (orderEntity.getCreateTime() == null) {
            orderEntity.setCreateTime(new Date());
        }
        this.save(orderEntity);

        List<OrderItemEntity> orderItems = order.getOrderItems();
        if (orderItems != null && !orderItems.isEmpty()) {
            /*
             * 【明细必须回填 order_id】
             * buildOrderItems() 只写了 order_sn，从来没用过上一步自动生成的订单主键，
             * 导致 oms_order_item.order_id 全是 NULL：
             *   - 订单详情按 order_id 查明细查不到
             *   - 看板/统计都靠 oms_order_item JOIN oms_order ON o.id = oi.order_id，
             *     明细全被过滤掉，销售额和成本直接算成 0
             * 这里在批量保存前统一补上（此时 orderEntity 已 insert，id 有值）。
             */
            for (OrderItemEntity item : orderItems) {
                item.setOrderId(orderEntity.getId());
            }
            orderItemService.saveBatch(orderItems);
        }

    }

    private OrderCreateTo createOrder(){
        OrderCreateTo to = new OrderCreateTo();
        String orderSn = IdWorker.getTimeId();
        //创建订单
        OrderEntity orderEntity = buildOrder(orderSn);

        //2.获取订单项
        List<OrderItemEntity> orderItemEntities = buildOrderItems(orderSn);

        /*
         * 包邮联动：必须放在 computePrice() 之前。
         * computePrice 里 payAmount = 商品总额 + freightAmount，
         * 所以运费得先改成 0，算出来的应付才不会多一笔，
         * 才能和结算页显示的价格对上（submitOrder 会重新校验 payPrice）。
         */
        applyFreeShipping(orderEntity, orderItemEntities);

        //3.验证价格
        computePrice(orderEntity, orderItemEntities);

        // 【必须】把造好的订单和订单项塞回 to 里！
        // 原来这里只 new 了个空壳就 return，导致 submitOrder 里
        // order.getOrder() 是 null，下一行 getPayAmount() 直接 NPE。
        to.setOrder(orderEntity);
        to.setOrderItems(orderItemEntities);

        return to;
    }

    /**
     * 包邮联动：整单商品都包邮时，运费改由商家承担
     *
     * <p>运算是这样的：ware 先按收货地址/手机号给出一个运费，
     * 如果这单全部包邮，就把这笔钱从买家应付里拿掉（freightAmount = 0），
     * 同时记到 merchantFreightAmount（订单级 + 分摊到明细），
     * 看板算成本时再把它加回去，商家利润才不会虚高。
     *
     * <p>三个前置条件直接跳过（不改价格）：
     * 没有明细、运费本来就是 0、有任意一件商品不包邮。
     */
    private void applyFreeShipping(OrderEntity order, List<OrderItemEntity> items) {
        if (order == null || items == null || items.isEmpty()) {
            return;
        }
        BigDecimal freight = order.getFreightAmount();
        if (freight == null || freight.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        List<Long> skuIds = items.stream().map(OrderItemEntity::getSkuId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (!isAllFreeShipping(skuIds)) {
            return;
        }

        order.setMerchantFreightAmount(freight);
        order.setFreightAmount(BigDecimal.ZERO);
        distributeMerchantFreight(items, freight);
    }

    /**
     * 把商家承担的运费按实付金额占比摊到每条明细上
     *
     * <p>为什么要摊：看板的成本是 SUM(明细)，运费只挂在订单上就算不进来；
     * 分成到明细才能和 sku_cost 一起被聚合出来。
     * 最后一条吃舍入尾差，保证 SUM(明细) 恰好等于订单级金额。
     */
    private void distributeMerchantFreight(List<OrderItemEntity> items, BigDecimal freight) {
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemEntity item : items) {
            if (item.getRealAmount() != null) {
                total = total.add(item.getRealAmount());
            }
            item.setMerchantFreightAmount(BigDecimal.ZERO);
        }

        // 商品金额为 0（赠品/0 元单）：整笔运费挂在第一条，别把它丢掉
        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            items.get(0).setMerchantFreightAmount(freight);
            return;
        }

        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < items.size(); i++) {
            OrderItemEntity item = items.get(i);
            BigDecimal share;
            if (i == items.size() - 1) {
                share = freight.subtract(allocated);
            } else {
                BigDecimal real = item.getRealAmount() == null ? BigDecimal.ZERO : item.getRealAmount();
                share = freight.multiply(real).divide(total, 2, RoundingMode.HALF_UP);
                allocated = allocated.add(share);
            }
            item.setMerchantFreightAmount(share);
        }
    }

    /**
     * 判断一组 SKU 是不是全部包邮（走 product 的批量接口）
     *
     * <p>远程失败/返回异常一律按「不包邮」处理：
     * 宁可让买家多付运费，也不能因为 product 挂了就白送运费。
     */
    private boolean isAllFreeShipping(List<Long> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return false;
        }
        try {
            R r = productFeignnService.allFreeShipping(skuIds);
            if (r == null) {
                return false;
            }
            Object all = r.get("allFreeShipping");
            return all != null && Boolean.parseBoolean(all.toString());
        } catch (Exception e) {
            log.warn("查询商品包邮状态失败，按不包邮处理，skuIds={}", skuIds, e);
            return false;
        }
    }

    private void computePrice(OrderEntity orderEntity, List<OrderItemEntity> itemEntities) {
        BigDecimal total = new BigDecimal("0.00");
        BigDecimal coupon = new BigDecimal("0.00");
        BigDecimal integration = new BigDecimal("0.00");
        BigDecimal promotion = new BigDecimal("0.00");
        BigDecimal gift = new BigDecimal("0.00");
        BigDecimal growth = new BigDecimal("0.00");
        for (OrderItemEntity entity : itemEntities){
            coupon =coupon.add(entity.getCouponAmount());
            integration = integration.add(entity.getIntegrationAmount());
            promotion = promotion.add(entity.getPromotionAmount());
            total = total.add(entity.getRealAmount());
            gift = gift.add(new BigDecimal(entity.getGiftIntegration().toString()));
            growth = growth.add(new BigDecimal(entity.getGiftGrowth().toString()));
        }
        //1.订单价格相关
        orderEntity.setTotalAmount(total);
        //应付总额
        orderEntity.setPayAmount(total.add(orderEntity.getFreightAmount()));

        orderEntity.setPromotionAmount(promotion);
        orderEntity.setIntegrationAmount(integration);
        orderEntity.setCouponAmount(coupon);

        //设置积分等信息
        orderEntity.setIntegration(gift.intValue());
        orderEntity.setGrowth( growth.intValue());
        orderEntity.setDeleteStatus(0);
    }

    private OrderEntity buildOrder(String orderSn) {
        MemberResponseVo responseVo = LoginUserInterceptor.loginUser.get();
        OrderEntity entity = new OrderEntity();
        entity.setOrderSn(orderSn);
        entity.setMemberId(responseVo.getId());
        /*
         * 会员用户名（登录名）落一份快照。
         * 原来这里只写了 memberId，oms_order.member_username 永远是 NULL，
         * 后台订单列表只能退回显示「ID 3 / ID 14」，看不出是谁下的单。
         * 用 username 而不是 nickname：nickname 可以随时改、可以为空，username 是登录用唯一名。
         */
        entity.setMemberUsername(responseVo.getUsername());

        //收获地址
        OrderSubmitVo submitVo = confirmVoThreadLocal.get();
        // 读完立刻清掉：ThreadLocal 挂在 Tomcat 线程上，不清会被下一个请求复用（串数据）
        confirmVoThreadLocal.remove();

        R fare = wmsFeignService.getFare(submitVo.getAddrId());
        FareVo fareVo = fare.getData(new TypeReference<FareVo>() {});
        // fare 返回错误 / 地址不存在时 fareVo 是 null，直接 getFare() 会 NPE，给个兜底
        if (fareVo == null) {
            throw new IllegalStateException("运费计算失败，addrId=" + submitVo.getAddrId());
        }
        entity.setFreightAmount(fareVo.getFare() == null ? BigDecimal.ZERO : fareVo.getFare());
        //收货人信息
        MemberAddressVo address = fareVo.getAddress();
        if (address != null) {
            entity.setReceiverCity(address.getCity());
            entity.setReceiverDetailAddress(address.getDetailAddress());
            entity.setReceiverName(address.getName());
            entity.setReceiverPhone(address.getPhone());
            entity.setReceiverPostCode(address.getPostCode());
            entity.setReceiverProvince(address.getProvince());
            entity.setReceiverRegion(address.getRegion());
        }

        /*
         * 买家留言（结算页「留言」输入框，前端通过 /order/web/submit 的 remarks 参数传进来）。
         * 原来 OrderSubmitVo.remarks 收了但一次都没读，等于用户填了留言直接丢掉，
         * 所以这里落到 oms_order.note（订单备注列，后台订单详情看得到）。
         * 空字符串不写，避免把 note 写成 "" 而不是 null。
         */
        if (StringUtils.hasText(submitVo.getRemarks())) {
            entity.setNote(submitVo.getRemarks().trim());
        }

        //设置订单状态信息
        entity.setStatus(OrderStatusEnum.CREATE_NEW.getCode());
        entity.setAutoConfirmDay(7);

        return entity;
    }

    @Override
    public void closeOrder(OrderEntity entity) {
        //查询订单当前状态
        OrderEntity orderEntity = getById(entity.getId());
        if (orderEntity == null) {
            log.warn("关单失败：订单不存在，id={}", entity.getId());
            return;
        }
        /*
         * 注意：getStatus() 和 getCode() 都是 Integer，用 == 比较的是【引用】。
         * 值是 0（落在 Integer 缓存 -128~127 内）时侥幸能相等，
         * 但一旦状态码超过 127 就永远 false。这里改成 equals 才是对的。
         */
        if (OrderStatusEnum.CREATE_NEW.getCode().equals(orderEntity.getStatus())) {
            //关单
            OrderEntity update = new OrderEntity();
            update.setId(entity.getId());
            update.setStatus(OrderStatusEnum.CANCLED.getCode());
            updateById(update);

            try {
                /*
                 * 【必须发 common 里的 OrderTo，不能发本模块的 OrderEntity】
                 * Jackson2JsonMessageConverter 会把生产端类名写进消息头 __TypeId__，
                 * 消费端(ware)按这个名字反射加载类再反序列化：
                 *   发 OrderEntity -> ware 的 classpath 里没有 com.fangkuai.fk.order.entity.OrderEntity
                 *                  -> 消息转换失败 -> StockReleaseListener 里 basicReject(requeue=true)
                 *                  -> 消息无限重投，库存永远解不了锁
                 * 发 OrderTo(在 fkmall-common 里，两边都看得见) 才能被 ware 的
                 * handleOrderCloseRelease(OrderTo ...) 正常接住。
                 *
                 * routingKey 必须是 order.release.other —— MyRabbitMQConfig 里只有这一条
                 * 绑定到 stock.release.stock.queue（pattern = order.release.other.#）。
                 */
                OrderTo orderTo = new OrderTo();
                BeanUtils.copyProperties(orderEntity, orderTo);
                reliableMessageSender.send(ReliableMessageSender.ORDER_EVENT_EXCHANGE,
                        ReliableMessageSender.ORDER_RELEASE_OTHER, orderTo);
            } catch (Exception e) {
                // 消息发送失败不能让关单回滚，记日志后续补偿（可靠消息那一节的活）
                log.error("关单成功，但通知库存解锁失败，orderSn={}", orderEntity.getOrderSn(), e);
            }
        }
    }

    /**
     * 创建订单项数据
     * @return
     */
    private List<OrderItemEntity> buildOrderItems(String orderSn) {
        List<OrderItemVo> items = cartFeignService.getCurrentUserCartItems();
        if (items != null && items.size()>0){
            List<OrderItemEntity> orderItems = items.stream().map(cartitem -> {
                OrderItemEntity orderItem = buildOrderItem(cartitem);

                orderItem.setOrderSn(orderSn);

                return orderItem;
            }).collect(Collectors.toList());
            return orderItems;
        }
        /*
         * 购物车为空时必须返回空集合，不能返回 null。
         * createOrder() 拿到 null 会传给 computePrice()，
         * 那里的 for-each 立刻 NPE。
         */
        return new ArrayList<>();
    }

    /**
     * 构建每一个订单项
     * @param cartitem
     * @return
     */
    private OrderItemEntity buildOrderItem(OrderItemVo cartitem) {
        OrderItemEntity itemEntity =new OrderItemEntity();
        //1.订单信息：
        //2.商品的spu信息
        Long skuId = cartitem.getSkuId();
        R r = productFeignnService.getSpuInfoBySkuId(skuId);
        SpuInfoVo data = r.getData(new TypeReference<SpuInfoVo>() {
        });
        // 商品服务查不到 spu（下架/删除/Feign 失败）时 data 是 null，直接取值会 NPE
        if (data == null) {
            throw new IllegalStateException("下单失败：查不到商品信息，skuId=" + skuId);
        }
        itemEntity.setSpuId(data.getId());
        itemEntity.setSpuBrand(data.getBrandId() == null ? null : data.getBrandId().toString());
        itemEntity.setSpuName(data.getSpuName());
        itemEntity.setCategoryId(data.getCatalogId());
        //3.商品的sku信息
        itemEntity.setSkuId(cartitem.getSkuId());
        itemEntity.setSkuName(cartitem.getTitle());
        itemEntity.setSkuPic(cartitem.getImage());
        itemEntity.setSkuPrice(cartitem.getPrice());
        String s = StringUtils.collectionToCommaDelimitedString(cartitem.getSkuAttrValues());
        itemEntity.setSkuAttrsVals(s);
        itemEntity.setSkuQuantity(cartitem.getCount());
        //4.优惠信息
        //5.积分信息
        itemEntity.setGiftGrowth(cartitem.getPrice().multiply(new BigDecimal(cartitem.getCount().toString())).intValue());
        itemEntity.setGiftIntegration(cartitem.getPrice().multiply(new BigDecimal(cartitem.getCount().toString())).intValue());

        //订单项价格信息
        itemEntity.setPromotionAmount(new BigDecimal("0.00"));
        itemEntity.setCouponAmount(new BigDecimal("0.00"));
        itemEntity.setIntegrationAmount(new BigDecimal("0.00"));
        //实际金额
        BigDecimal orign = itemEntity.getSkuPrice().multiply(new BigDecimal(itemEntity.getSkuQuantity()));
        BigDecimal subtract = orign.subtract(itemEntity.getCouponAmount())
                .subtract(itemEntity.getPromotionAmount())
                .subtract(itemEntity.getIntegrationAmount());
        itemEntity.setRealAmount(subtract );
        return itemEntity;
    }

    /**
     * 处理支付宝的异步支付通知（OrderPayedListener 验签通过后调用）
     * 注意时间字段用 Date 而不是字符串：PayAsyncVo 里 gmt_payment 之类是支付宝给的字符串，
     * 直接塞进 Date 字段会报类型不匹配，这里统一用服务器当前时间，够学习用。
     */
    @Override
    public String handlePayResult(PayAsyncVo asyncVo) {
        //1、保存交易流水
        PaymentInfoEntity paymentInfo = new PaymentInfoEntity();
        paymentInfo.setOrderSn(asyncVo.getOut_trade_no());
        paymentInfo.setAlipayTradeNo(asyncVo.getTrade_no());
        // buyer_pay_amount 是买家实付，可能为空（比如优惠全免），兜底用 total_amount
        String amount = StringUtils.hasText(asyncVo.getBuyer_pay_amount())
                ? asyncVo.getBuyer_pay_amount() : asyncVo.getTotal_amount();
        if (StringUtils.hasText(amount)) {
            paymentInfo.setTotalAmount(new BigDecimal(amount));
        }
        paymentInfo.setSubject(asyncVo.getBody());
        paymentInfo.setPaymentStatus(asyncVo.getTrade_status());
        paymentInfo.setCreateTime(new Date());
        paymentInfo.setCallbackTime(new Date());
        paymentInfo.setCallbackContent(asyncVo.getBody());
        this.paymentInfoService.save(paymentInfo);

        //2、修改订单状态
        String tradeStatus = asyncVo.getTrade_status();
        if ("TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus)) {
            this.updateOrderStatus(asyncVo.getOut_trade_no(), OrderStatusEnum.PAYED.getCode());
        }

        // 必须返回 success，否则支付宝会按策略一直重发通知
        return "success";
    }

    /**
     * 修改订单状态（支付成功、关单都用它）
     *
     * <p>【为什么还要写 pay_type / payment_time】
     * updateOrderStatus 一条 SQL 干了三件事：
     *   set status = #{code}, pay_type = #{payType}, payment_time = NOW()
     * 而这里用 MyBatis-Plus 的 UpdateWrapper 手写，很容易只 set 了 status，
     * 结果订单列表/详情页的"支付方式""支付时间"永远是空的。
     * 所以：状态改成【已付款】时，顺手把支付方式和支付时间一起落库。
     *
     * @param orderSn 订单号
     * @param status  目标状态，见 enume/OrderStatusEnum
     */
    @Override
    public void updateOrderStatus(String orderSn, Integer status) {
        LambdaUpdateWrapper<OrderEntity> wrapper = new LambdaUpdateWrapper<OrderEntity>()
                .eq(OrderEntity::getOrderSn, orderSn)
                .set(OrderEntity::getStatus, status)
                .set(OrderEntity::getModifyTime, new Date());

        // 只有"支付成功"才需要记支付方式和支付时间；关单(已取消)不写这两列
        if (OrderStatusEnum.PAYED.getCode().equals(status)) {
            wrapper.set(OrderEntity::getPayType, PayConstant.ALIPAY)
                    .set(OrderEntity::getPaymentTime, new Date());
        }

        this.update(wrapper);
    }

    /**
     * 其它支付渠道（微信等）的异步通知。
     *
     * <p>【为什么这里是占位实现 —— 不是漏做】
     * 微信支付没有沙箱环境，必须企业主体认证、拿到真实商户号(mchId)+API 密钥、
     * 并且回调域名备案，个人开发者根本跑不通。所以本项目的支付能力只用支付宝沙箱。
     * 详见 config/BestPayConfig 的头部说明。
     *
     * <p>如果以后真的接了微信支付，这里要做：
     *   1) 用 BestPayService.asyncNotify(notifyData) 解析报文并验签
     *   2) 按返回的 outTradeNo + paySuccess 走和 handlePayResult 一样的落库/改单逻辑
     *      （保存 oms_payment_info 流水 + updateOrderStatus(orderSn, PAYED)）
     *
     * @param notifyData 通知报文
     * @return 处理结果
     */
    @Override
    public String asyncNotify(String notifyData) {
        log.warn("收到其它渠道的支付通知，但本项目未接入微信支付（无沙箱/需企业认证），直接忽略：{}", notifyData);
        return "success";
    }

    /**
     * 处理秒杀单（OrderSeckillListener 收到 seckill 发来的 MQ 后调用）
     *
     * 秒杀服务那边只做「限购 + 扣 Redis 库存 + 发一条消息」，建单落库全在这里，
     * 这样高并发时数据库不会被打穿。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createSeckillOrder(SeckillOrderTo orderTo) {
        // 1、保存订单信息
        OrderEntity orderEntity = new OrderEntity();
        orderEntity.setOrderSn(orderTo.getOrderSn());
        orderEntity.setMemberId(orderTo.getMemberId());
        // 秒杀单同样把用户名快照写进去（由 seckill 服务在 MQ 消息里带过来）
        orderEntity.setMemberUsername(orderTo.getMemberUsername());
        orderEntity.setStatus(OrderStatusEnum.CREATE_NEW.getCode());

        BigDecimal multiply = orderTo.getSeckillPrice().multiply(new BigDecimal("" + orderTo.getNum()));
        orderEntity.setPayAmount(multiply);
        orderEntity.setCreateTime(new Date());
        save(orderEntity);

        // 2、保存订单项信息
        // 原来只 set 了 orderSn / realAmount / skuQuantity，没有 skuId 和商品名，
        // 结果「我的订单」「订单详情」里这一单是空的，看不出买的是什么
        OrderItemEntity orderItemEntity = new OrderItemEntity();
        orderItemEntity.setOrderSn(orderTo.getOrderSn());
        orderItemEntity.setRealAmount(multiply);
        orderItemEntity.setSkuQuantity(orderTo.getNum());

        // 补商品信息（spuId / 名字 / 分类 / 品牌）
        R r = productFeignnService.getSpuInfoBySkuId(orderTo.getSkuId());
        SpuInfoVo data = r.getData(new TypeReference<SpuInfoVo>() {
        });
        if (data != null) {
            orderItemEntity.setSpuId(data.getId());
            orderItemEntity.setSpuName(data.getSpuName());
            orderItemEntity.setCategoryId(data.getCatalogId());
            orderItemEntity.setSpuBrand(data.getBrandId() == null ? null : data.getBrandId().toString());
        }
        // sku 维度：秒杀价就是成交价
        orderItemEntity.setSkuId(orderTo.getSkuId());
        orderItemEntity.setSkuPrice(orderTo.getSeckillPrice());
        /*
         * 【skuName 必须补】
         * 上面只 set 了 spuName（商品级名字），但「我的订单」「订单详情」展示的是 skuName（sku 级名字），
         * 明细表里 sku_name 全是 NULL，页面上这一单商品名就是空的。
         * 秒杀场景拿不到 sku 标题（消息里只有 skuId），用 spuName 兜底即可 —— 至少能看出买的是什么。
         */
        if (!StringUtils.hasText(orderItemEntity.getSkuName())) {
            orderItemEntity.setSkuName(StringUtils.hasText(orderItemEntity.getSpuName())
                    ? orderItemEntity.getSpuName()
                    : "秒杀商品 " + orderTo.getSkuId());
        }

        // 优惠金额字段照普通下单一起置 0，避免页面算总价时 NPE
        orderItemEntity.setPromotionAmount(new BigDecimal("0.00"));
        orderItemEntity.setCouponAmount(new BigDecimal("0.00"));
        orderItemEntity.setIntegrationAmount(new BigDecimal("0.00"));

        orderItemService.save(orderItemEntity);
    }

    @Override
    public PayVo getOrderPay(String orderSn) {
        PayVo payVo = new PayVo();

        /*
         * 1、先按订单号把订单查出来。
         *    原来这里写的是 new OrderEntity()，那是个空对象，所有字段都是 null，
         *    下一行 order.getPayAmount() 立刻 NPE。
         */
        OrderEntity order = this.getOne(new LambdaQueryWrapper<OrderEntity>()
                .eq(OrderEntity::getOrderSn, orderSn), false);
        if (order == null) {
            throw new IllegalStateException("订单不存在，orderSn=" + orderSn);
        }

        /*
         * 2、金额：支付宝的 total_amount 单位是【元】、最多两位小数。
         *    订单表里可能存的是 4 位小数（比如 6299.0000），直接传容易被拒，所以这里统一 setScale(2)。
         */
        BigDecimal payAmount = order.getPayAmount() == null ? BigDecimal.ZERO : order.getPayAmount();
        payVo.setTotal_amount(payAmount.setScale(2, RoundingMode.HALF_UP).toString());
        payVo.setOut_trade_no(order.getOrderSn());

        // 3、商品名称：取第一个订单项的名字当 subject/body（支付宝收银台会显示它）
        List<OrderItemEntity> itemEntities = orderItemService.list(new LambdaQueryWrapper<OrderItemEntity>()
                .eq(OrderItemEntity::getOrderSn, orderSn));
        if (!itemEntities.isEmpty()) {
            String spuName = itemEntities.get(0).getSpuName();
            payVo.setSubject(spuName);
            payVo.setBody(spuName);
        } else {
            // 没有订单项也不能返回 null，否则支付宝那边会因为缺参数报错
            payVo.setSubject("方块商城订单 " + orderSn);
            payVo.setBody("方块商城订单 " + orderSn);
        }

        return payVo;
    }

    @Override
    public PageUtils queryPageWithItem(Map<String, Object> params) {
        MemberResponseVo memberResponseVo = LoginUserInterceptor.loginUser.get();
        // 拦截器正常会挡住未登录请求，但这个方法也可能被内部调用/白名单路径调到，判空更稳
        if (memberResponseVo == null) {
            throw new IllegalStateException("未登录，无法查询我的订单");
        }
        IPage<OrderEntity> page = this.page(
                new Query<OrderEntity>().getPage(params),
                new QueryWrapper<OrderEntity>()
                        .eq("member_id", memberResponseVo.getId())
                        /*
                         * 【按状态筛选】前端「待付款 / 已付款 / 已取消」tab 传 status 过来。
                         * 原来是写死只按 member_id 查，页面做不了状态筛选（只能前端假过滤，翻页就露馅）。
                         * 这里加一个可选条件：不传就查全部。
                         */
                        .eq(StringUtils.hasText(Objects.toString(params.get("status"), null)), "status",
                                params.get("status"))
                        /*
                         * 【排序改成最新在前】原来 orderByAsc("id")，最新订单排到最后一页，
                         * 「我的订单」打开看到的是最老的订单，体验很怪。改成倒序。
                         */
                        .orderByDesc("id")
        );

        List<OrderEntity> order_Sn = page.getRecords().stream().map(order -> {
            List<OrderItemEntity> itemEntities = orderItemService.list(new LambdaQueryWrapper<OrderItemEntity>()
                    .eq(OrderItemEntity::getOrderSn, order.getOrderSn()));
            order.setOrderItemEntityList(itemEntities);

            return order;
        }).collect(Collectors.toList());

        page.setRecords(order_Sn);

        return new PageUtils(page);
    }

    /**
     * 管理端订单查询（后台选订单用，不依赖 C 端会员 session）
     *
     * key 支持模糊搜「订单号 / 收货人 / 手机号」——后台填库存工单时，运营手里通常只有其中一个。
     * 排序按创建时间倒序：新建的订单排最前，选订单时基本不用翻页。
     */
    @Override
    public PageUtils queryAdminPage(Map<String, Object> params) {
        String key = Objects.toString(params.get("key"), "").trim();
        QueryWrapper<OrderEntity> wrapper = new QueryWrapper<>();
        if (!key.isEmpty()) {
            wrapper.and(w -> w.like("order_sn", key)
                    .or().like("receiver_name", key)
                    .or().like("receiver_phone", key));
        }
        wrapper.orderByDesc("create_time");
        IPage<OrderEntity> page = this.page(new Query<OrderEntity>().getPage(params), wrapper);
        return new PageUtils(page);
    }
}
