package com.fangkuai.fk.coupon.dao;

import com.fangkuai.fk.coupon.entity.CouponEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 优惠券信息
 * 
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
@Mapper
public interface CouponDao extends BaseMapper<CouponEntity> {

    /**
     * 领券时先加行锁再校验：同一张券的并发领取在这里排队。
     *
     * <p>必须是「当前读」（FOR UPDATE）。普通 SELECT 走快照读，
     * 看不到别的事务刚插入的领取明细，每人限领就校验不住。
     */
    @Select("SELECT * FROM sms_coupon WHERE id = #{id} FOR UPDATE")
    CouponEntity selectByIdForUpdate(@Param("id") Long id);

    /**
     * 扣发行量（条件更新）：返回影响行数，0 表示已经领完。
     *
     * <p>用 COALESCE 是因为这两列可空，NULL 参与比较结果是 NULL，会一条都更新不到。
     * 条件写在 UPDATE 里而不是先查再改，才不会超发。
     */
    @Update("UPDATE sms_coupon SET receive_count = COALESCE(receive_count, 0) + 1 "
            + "WHERE id = #{id} AND COALESCE(receive_count, 0) < COALESCE(publish_count, 0)")
    int increaseReceiveCount(@Param("id") Long id);

}
