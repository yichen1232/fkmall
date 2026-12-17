package com.fangkuai.fk.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.order.dao.OrderReturnApplyDao;
import com.fangkuai.fk.order.entity.OrderEntity;
import com.fangkuai.fk.order.entity.OrderReturnApplyEntity;
import com.fangkuai.fk.order.entity.RefundInfoEntity;
import com.fangkuai.fk.order.enume.OrderReturnStatusEnum;
import com.fangkuai.fk.order.enume.OrderStatusEnum;
import com.fangkuai.fk.order.service.OrderReturnApplyService;
import com.fangkuai.fk.order.service.OrderService;
import com.fangkuai.fk.order.service.RefundInfoService;
import com.fangkuai.fk.order.vo.ReturnApplyAuditVo;
import com.fangkuai.fk.order.vo.ReturnApplyReceiveVo;


@Service("orderReturnApplyService")
public class OrderReturnApplyServiceImpl extends ServiceImpl<OrderReturnApplyDao, OrderReturnApplyEntity> implements OrderReturnApplyService {

    @Autowired
    private OrderService orderService;

    @Autowired
    private RefundInfoService refundInfoService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        LambdaQueryWrapper<OrderReturnApplyEntity> wrapper = new LambdaQueryWrapper<>();

        // 状态筛选用等值；空串当"不过滤"（MySQL 里 0 = '' 为真，直接 eq 会筛成 0）
        String status = str(params.get("status"));
        if (StringUtils.isNotBlank(status)) {
            wrapper.eq(OrderReturnApplyEntity::getStatus, Integer.valueOf(status));
        }
        String orderSn = str(params.get("orderSn"));
        if (StringUtils.isNotBlank(orderSn)) {
            wrapper.like(OrderReturnApplyEntity::getOrderSn, orderSn);
        }
        String memberUsername = str(params.get("memberUsername"));
        if (StringUtils.isNotBlank(memberUsername)) {
            wrapper.like(OrderReturnApplyEntity::getMemberUsername, memberUsername);
        }
        String key = str(params.get("key"));
        if (StringUtils.isNotBlank(key)) {
            wrapper.and(w -> w.like(OrderReturnApplyEntity::getOrderSn, key)
                    .or().like(OrderReturnApplyEntity::getMemberUsername, key));
        }

        // 待处理的排前面，同状态按申请时间倒序 —— 运营最关心"还没处理的"
        wrapper.orderByAsc(OrderReturnApplyEntity::getStatus)
                .orderByDesc(OrderReturnApplyEntity::getCreateTime)
                .orderByDesc(OrderReturnApplyEntity::getId);

        IPage<OrderReturnApplyEntity> page = this.page(new Query<OrderReturnApplyEntity>().getPage(params), wrapper);

        return new PageUtils(page);
    }

    /**
     * 审核退货申请
     *
     * <p>状态机：0 待处理 --通过--> 1 退货中；0 --拒绝--> 3 已拒绝。
     * 通过时必须给回寄地址，否则用户不知道货寄到哪；同时把订单置为「售后中(5)」。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(ReturnApplyAuditVo vo) {
        OrderReturnApplyEntity apply = this.getById(vo.getId());
        if (apply == null) {
            throw new IllegalArgumentException("退货申请不存在：" + vo.getId());
        }
        if (!OrderReturnStatusEnum.WAIT_HANDLE.getCode().equals(apply.getStatus())) {
            throw new IllegalArgumentException("当前状态不能审核：" + OrderReturnStatusEnum.text(apply.getStatus()));
        }

        boolean pass = OrderReturnStatusEnum.RETURNING.getCode().equals(vo.getStatus());
        boolean reject = OrderReturnStatusEnum.REJECTED.getCode().equals(vo.getStatus());
        if (!pass && !reject) {
            throw new IllegalArgumentException("审核结果只能是 1(通过) 或 3(拒绝)");
        }
        if (pass && StringUtils.isBlank(vo.getCompanyAddress())) {
            throw new IllegalArgumentException("审核通过必须填写回寄地址");
        }

        LambdaUpdateWrapper<OrderReturnApplyEntity> update = new LambdaUpdateWrapper<OrderReturnApplyEntity>()
                .eq(OrderReturnApplyEntity::getId, vo.getId())
                .set(OrderReturnApplyEntity::getStatus, vo.getStatus())
                .set(OrderReturnApplyEntity::getHandleTime, new Date())
                .set(OrderReturnApplyEntity::getHandleMan, "admin")
                .set(OrderReturnApplyEntity::getHandleNote, vo.getHandleNote());
        if (pass) {
            update.set(OrderReturnApplyEntity::getCompanyAddress, vo.getCompanyAddress())
                    .set(OrderReturnApplyEntity::getReceiveMan, vo.getReceiveMan())
                    .set(OrderReturnApplyEntity::getReceivePhone, vo.getReceivePhone());
        }
        this.update(update);

        // 通过后订单进"售后中"；拒绝则订单保持原样（用户还能继续收货/使用）
        if (pass && apply.getOrderId() != null) {
            orderService.update(new LambdaUpdateWrapper<OrderEntity>()
                    .eq(OrderEntity::getId, apply.getOrderId())
                    .set(OrderEntity::getStatus, OrderStatusEnum.SERVICING.getCode()));
        }
    }

    /**
     * 确认收到退货
     *
     * <p>状态机：1 退货中 -> 2 已完成；同时生成一条「待退款」流水。
     * 真正打款走退款接口（RefundInfo），这里不擅自退钱。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(ReturnApplyReceiveVo vo) {
        OrderReturnApplyEntity apply = this.getById(vo.getId());
        if (apply == null) {
            throw new IllegalArgumentException("退货申请不存在：" + vo.getId());
        }
        if (!OrderReturnStatusEnum.RETURNING.getCode().equals(apply.getStatus())) {
            throw new IllegalArgumentException("只有「退货中」的申请才能确认收货，当前状态："
                    + OrderReturnStatusEnum.text(apply.getStatus()));
        }

        this.update(new LambdaUpdateWrapper<OrderReturnApplyEntity>()
                .eq(OrderReturnApplyEntity::getId, vo.getId())
                .set(OrderReturnApplyEntity::getStatus, OrderReturnStatusEnum.FINISHED.getCode())
                .set(OrderReturnApplyEntity::getReceiveTime, new Date())
                .set(OrderReturnApplyEntity::getReceiveMan,
                        StringUtils.isNotBlank(vo.getReceiveMan()) ? vo.getReceiveMan() : "admin")
                .set(OrderReturnApplyEntity::getReceiveNote, vo.getReceiveNote()));

        RefundInfoEntity refund = new RefundInfoEntity();
        refund.setOrderReturnId(apply.getId());
        refund.setRefund(apply.getReturnAmount());
        refund.setRefundSn("RF" + System.currentTimeMillis());
        // 0 = 待退款，真正打款由后台「退款管理」或支付渠道完成
        refund.setRefundStatus(0);
        refund.setRefundChannel(1);
        refund.setRefundContent("退货退款：" + (apply.getSkuName() == null ? "" : apply.getSkuName()));
        refundInfoService.save(refund);

        if (apply.getOrderId() != null) {
            orderService.update(new LambdaUpdateWrapper<OrderEntity>()
                    .eq(OrderEntity::getId, apply.getOrderId())
                    .set(OrderEntity::getStatus, OrderStatusEnum.SERVICED.getCode()));
        }
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }

}
