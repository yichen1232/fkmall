package com.fangkuai.fk.seckill.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;

/**
 * 秒杀场次 + 该场次下的所有关联商品
 *
 * <p>字段和优惠券库 fk_sms 的 sms_seckill_session 表对应，
 * relationSkus 是 sms_seckill_sku_relation 里属于这场次的数据。
 * 定时任务预热 Redis 时，拿到的就是这个结构。
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeckillSessionWithSkusVo {

    private Long id;
    /**
     * 场次名称
     */
    private String name;
    /**
     * 每日开始时间
     */
    private Date startTime;
    /**
     * 每日结束时间
     */
    private Date endTime;
    /**
     * 启用状态
     */
    private Integer status;
    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 该场次下参与秒杀的商品
     */
    private List<SeckillSkuVo> relationSkus;


}
