package com.fangkuai.fk.product.cache;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.fangkuai.fk.product.dao.CategoryDao;
import com.fangkuai.fk.product.entity.CategoryEntity;
import com.fangkuai.fk.product.vo.Catelog2Vo;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 【学习参考用，不参与运行】手写 Redis 缓存 + 分布式锁的完整实现
 *
 * <p>背景：项目现已改成 Spring Cache 注解方案（业务代码 CategoryServiceImpl 里的
 * {@code @Cacheable} / {@code @CacheEvict}）。这里保留接入注解之前手写的那一版，
 * 方便以后复习「缓存三大问题」的解决过程：
 *
 * <ol>
 *   <li>{@link #getCatelogJsonFromDBWithLocalLock()} —— 本地锁 {@code synchronized}
 *       （只能防住单机并发，多实例部署失效）</li>
 *   <li>{@link #getCatelogJsonFromDBWithRedisLock()} —— Redis 自己实现分布式锁
 *       （SETNX 占锁 + UUID 防误删 + Lua 保证「判断+删除」原子性 + 重试上限）</li>
 *   <li>{@link #getCatelogJsonFromDBWithRedissonLock()} —— Redisson 分布式锁
 *       （看门狗自动续期、可重入，生产推荐）</li>
 *   <li>{@link #getDataFromDB()} —— 双重检查 + 查库组装 + 锁内回填缓存</li>
 * </ol>
 *
 * <p>为什么放在测试类里：这些方法依赖 CategoryDao / StringRedisTemplate / RedissonClient，
 * 只有放进 Spring 上下文里才能编译和调试；同时加 {@code @Disabled} 保证不会被 {@code mvn test} 执行，
 * 不影响构建。
 *
 * <p>想手动跑一下：去掉类上的 @Disabled，在 {@link #demo()} 打断点或直接运行。
 *
 * @author fk
 */
@Disabled("学习参考用：手写缓存 + 分布式锁的旧实现，保留复习，不参与测试")
@SpringBootTest
class CategoryCacheManualReferenceTests {

    /** 命名与业务代码保持一致，方便和 CategoryServiceImpl 对照阅读 */
    @Autowired
    private CategoryDao baseMapper;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedissonClient redisson;

    /** 分类展示顺序（与 CategoryServiceImpl.CATEGORY_ORDER 完全一致） */
    private static final Comparator<CategoryEntity> CATEGORY_ORDER =
            Comparator.comparing(CategoryEntity::getSort,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(CategoryEntity::getCatId);

    /**
     * 手动验证入口（默认被 @Disabled 禁用）
     */
    @Test
    void demo() {
        Map<String, List<Catelog2Vo>> json = getCatelogJson2();
        System.out.println("一级分类数量 = " + json.size());
        System.out.println("一级分类 key = " + json.keySet());
    }

    // ==================================================================
    // 以下方法原样搬自 CategoryServiceImpl（手写缓存方案），仅做复习用途
    // ==================================================================

    /**
     * 手写缓存版入口：先读 Redis，没有就加锁查库。
     * 对应现在业务代码里的 {@code getCatelogJson()} + {@code @Cacheable}
     */
    public Map<String, List<Catelog2Vo>> getCatelogJson2() {
        //1.加入缓存逻辑
        String catelogJSON = redisTemplate.opsForValue().get("catelogJSON");
        if (StringUtils.isEmpty(catelogJSON)) {
            //3.缓存中没有,查询数据库
            //  回填缓存的动作已经移到 getDataFromDB 里（在锁内完成），这里不再重复写
            Map<String, List<Catelog2Vo>> catelogJsonFormDB = getCatelogJsonFromDBWithRedissonLock();

            return catelogJsonFormDB;
        }

        //2.缓存中有：直接反序列化返回
        Map<String, List<Catelog2Vo>> result = JSON.parseObject(catelogJSON, new TypeReference<Map<String, List<Catelog2Vo>>>() {
        });

        return result;
    }

    /**
     * 方案三：Redisson 分布式锁（生产推荐）
     */
    private Map<String, List<Catelog2Vo>> getCatelogJsonFromDBWithRedissonLock() {

        //锁的名字： 锁的粒度，越细越强
        RLock rLock = redisson.getLock("CatelogJson-lock");
        rLock.lock();
        //加锁成功
        Map<String, List<Catelog2Vo>> dataFromDB;
        try {
            dataFromDB = getDataFromDB();
        } finally {
            // 必须判断是不是自己持有的锁：lock() 之后线程被中断、或锁已超时释放时，
            // 直接 unlock() 会抛 IllegalMonitorStateException，把真正的业务异常盖掉
            if (rLock.isHeldByCurrentThread()) {
                rLock.unlock();
            }
        }

        return dataFromDB;
    }

    /**
     * 方案二：用 Redis 自己实现分布式锁（SETNX + UUID + Lua 解锁）
     */
    private Map<String, List<Catelog2Vo>> getCatelogJsonFromDBWithRedisLock() {

        String uuid = UUID.randomUUID().toString();

        // 最多重试 10 次：原来加锁失败直接递归调用自己，锁长期被占用时会无限递归 -> 栈溢出 + 线程堆积
        for (int i = 0; i < 10; i++) {
            Boolean lock = redisTemplate.opsForValue().setIfAbsent("lock", uuid, 300, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(lock)) {
                //加锁成功
                Map<String, List<Catelog2Vo>> dataFromDB;
                try {
                    dataFromDB = getDataFromDB();
                } finally {
                    String script = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
                    redisTemplate.execute(new DefaultRedisScript<>(script, Long.class)
                            , Collections.singletonList("lock"), uuid);
                }

                // 获取值对比+对比成功删除=原子操作 lua脚本解锁
//            String lockvalue = redisTemplate.opsForValue().get("lock");
//            if (uuid.equals(lockvalue)){
//                redisTemplate.delete("lock");
//            }
                return dataFromDB;
            }

            //加锁失败...等一会儿重试
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        // 重试 10 次仍拿不到锁：降级为直接查库（getDataFromDB 内部还会再确认一次缓存），
        // 保证接口不会一直卡住或抛异常
        return getDataFromDB();
    }

    /**
     * 方案一：本地锁 synchronized（只能防单机并发）
     */
    private Map<String, List<Catelog2Vo>> getCatelogJsonFromDBWithLocalLock() {

        /*从缓存中抽取
//        Map<String, List<Catelog2Vo>> catalogJson = (Map<String, List<Catelog2Vo>>) cache.get("catelogJson");
//        if (catalogJson == null){
//
//        }
        */

        synchronized (this) {
            return getDataFromDB();
        }
    }

    /**
     * 双重检查 + 查库组装 + 锁内回填缓存
     */
    private Map<String, List<Catelog2Vo>> getDataFromDB() {
        String catelogJSON = redisTemplate.opsForValue().get("catelogJSON");
        if (StringUtils.isNotEmpty(catelogJSON)) {
            //2.缓存中有：直接反序列化返回
            Map<String, List<Catelog2Vo>> result = JSON.parseObject(catelogJSON, new TypeReference<Map<String, List<Catelog2Vo>>>() {
            });

            return result;
        }

        // 1. 只查一次库，把全部分类捞进内存。
        //    用 new ArrayList<> 包一层再排序：不依赖 MyBatis 返回的 List 是否可变（实现细节）

        List<CategoryEntity> all = new ArrayList<>(baseMapper.selectList(null));

        // 排序规则唯一来源：CATEGORY_ORDER（sort 升序 → null 排最后 → catId 兜底）
        all.sort(CATEGORY_ORDER);

        // 2. 按 parentCid 分桶：把「逐条查库」和「反复全量 stream 过滤」都降为一次 O(n) 遍历 + O(1) 查找
        Map<Long, List<CategoryEntity>> childrenByParentCid = all.stream()
                .filter(c -> c.getParentCid() != null)
                .collect(Collectors.groupingBy(CategoryEntity::getParentCid,
                        LinkedHashMap::new, Collectors.toList()));

        // 3. 一级分类直接从桶里取，不必再发一次 eq(parent_cid, 0)
        List<CategoryEntity> level1Categories = childrenByParentCid.getOrDefault(0L, List.of());

        // 用 LinkedHashMap 保序（toMap 默认的 HashMap 会让左侧菜单顺序随机）
        Map<String, List<Catelog2Vo>> result = new LinkedHashMap<>((int) (level1Categories.size() / 0.75f) + 1);

        for (CategoryEntity level1 : level1Categories) {
            List<Catelog2Vo> level2Vos = new ArrayList<>();
            for (CategoryEntity level2 : childrenByParentCid.getOrDefault(level1.getCatId(), List.of())) {
                Catelog2Vo vo2 = new Catelog2Vo(
                        level1.getCatId().toString(),
                        null,
                        level2.getCatId().toString(),
                        level2.getName());

                // 三级分类同样来自内存。
                vo2.setCatalog3List(childrenByParentCid.getOrDefault(level2.getCatId(), List.of()).stream()
                        .map(level3 -> new Catelog2Vo.Category3Vo(
                                level2.getCatId().toString(),
                                level3.getCatId().toString(),
                                level3.getName()))
                        .collect(Collectors.toList()));

                level2Vos.add(vo2);
            }
            result.put(level1.getCatId().toString(), level2Vos);
        }

        // 4. 查完库立刻回填缓存。
        //    关键：这一步在锁内完成（调用方持有分布式锁），否则锁释放后到写缓存之间，
        //    并发线程会看到空缓存又去查一次库，锁就白加了。
        String s = JSON.toJSONString(result);
        redisTemplate.opsForValue().set("catelogJSON", s, 1, TimeUnit.DAYS);

        return result;
    }
}
