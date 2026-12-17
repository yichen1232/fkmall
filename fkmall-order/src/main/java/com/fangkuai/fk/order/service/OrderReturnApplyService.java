package com.fangkuai.fk.order.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.order.entity.OrderReturnApplyEntity;
import com.fangkuai.fk.order.vo.ReturnApplyAuditVo;
import com.fangkuai.fk.order.vo.ReturnApplyReceiveVo;

import java.util.Map;

/**
 * 订单退货申请
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
public interface OrderReturnApplyService extends IService<OrderReturnApplyEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 审核：0 待处理 -> 1 退货中（通过） / 3 已拒绝
     *
     * @throws IllegalArgumentException 状态不对、缺回寄地址等
     */
    void audit(ReturnApplyAuditVo vo);

    /**
     * 确认收到退货：1 退货中 -> 2 已完成，并生成一条待退款流水
     *
     * @throws IllegalArgumentException 状态不对
     */
    void receive(ReturnApplyReceiveVo vo);
}

