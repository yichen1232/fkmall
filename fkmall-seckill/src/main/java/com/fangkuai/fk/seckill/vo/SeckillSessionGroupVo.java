package com.fangkuai.fk.seckill.vo;

import com.fangkuai.fk.seckill.to.SeckillSkuRedisTo;
import lombok.Data;

import java.util.List;

/**
 * 一个秒杀场次 + 它下面的商品（秒杀页顶部那排 tab 用）
 *
 * <p>为什么不复用 {@link SeckillSessionWithSkusVo}：
 * 那个是「优惠券库表结构 + 关联表」的镜像（预热时用），字段是 Date/SeckillSkuVo；
 * 这个是给前端直接渲染的（要 Long 时间戳、带 skuInfo/randomCode 的完整商品、还要算状态）。
 * 混用会导致预热逻辑和展示逻辑互相牵制。
 *
 * @author fk
 */
@Data
public class SeckillSessionGroupVo {

    /** 场次 id（sms_seckill_session.id） */
    private Long sessionId;

    /** 场次开始时间（毫秒时间戳，前端直接拿数字算倒计时） */
    private Long startTime;

    /** 场次结束时间（毫秒时间戳） */
    private Long endTime;

    /** tab 上显示的时辰，如 "20:00"（服务端按服务器时区格式化，避免前端时区不一致） */
    private String label;

    /**
     * 场次状态
     * <ul>
     *   <li>{@code RUNNING} 进行中 —— 显示"距结束"倒计时</li>
     *   <li>{@code UPCOMING} 即将开抢 —— 显示"即将开抢"</li>
     *   <li>{@code ENDED} 已结束（列表接口一般不返回，留给以后查历史）</li>
     * </ul>
     */
    private String state;

    /** 该场次下的商品（已带上 skuInfo 和 randomCode，可以直接抢） */
    private List<SeckillSkuRedisTo> skus;
}
