package com.fangkuai.fk.seckill.service;

import com.fangkuai.fk.seckill.to.SeckillSkuRedisTo;
import com.fangkuai.fk.seckill.vo.SeckillSessionGroupVo;

import java.util.List;

/**
 * 秒杀服务 - 业务接口（骨架，先建空接口）
 *
 * <p>补齐这几个方法（秒杀场次展示与下单）：
 * <ul>
 *   <li>{@code List<SeckillSkuRedisTo> getCurrentSeckillSkus()}：当前能参与的秒杀商品</li>
 *   <li>{@code SeckillSkuRedisTo getSkuSeckilInfo(Long skuId)}：查某个 sku 的秒杀信息</li>
 *   <li>{@code String kill(String killId, String key, Integer num)}：秒杀下单，返回订单号</li>
 *   <li>{@code void uploadSeckillSkuLatest3Days()}：预热最近 3 天的秒杀场次（给定时任务调）</li>
 *   <li>{@code List<SeckillSessionGroupVo> listSessionGroups(int)}：所有进行中/即将开始的场次（秒杀页 tab 用）</li>
 * </ul>
 *
 * @author fk
 */
public interface SeckillService {
    void uploadSeckillSkuLatest3Days();


    List<SeckillSkuRedisTo> currentSeckillSkus();

    SeckillSkuRedisTo getSkuSeckillInfo(Long skuId);

    String kill(String killId, String key, Integer num);

    /**
     * 列出未来 N 天内还没结束的秒杀场次（含每场的商品）
     *
     * <p>秒杀页顶部那排「20点场 / 22:00 即将开抢 / 00:00 即将开抢」就是它。
     * 只读 Redis（{@code seckill:session:*} + {@code seckill:sku:}），不回表、不依赖 ES。
     *
     * @param daysAhead 往后看几天（至少 1；默认给 2，正好覆盖"今天剩余 + 明天"）
     * @return 按开始时间升序；Redis 没预热时返回空列表（不抛异常）
     */
    List<SeckillSessionGroupVo> listSessionGroups(int daysAhead);
}
