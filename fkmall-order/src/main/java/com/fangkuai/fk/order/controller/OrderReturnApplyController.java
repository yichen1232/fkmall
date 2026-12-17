package com.fangkuai.fk.order.controller;

import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fangkuai.fk.order.entity.OrderReturnApplyEntity;
import com.fangkuai.fk.order.service.OrderReturnApplyService;
import com.fangkuai.fk.order.vo.ReturnApplyAuditVo;
import com.fangkuai.fk.order.vo.ReturnApplyReceiveVo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 订单退货申请
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:40:59
 */
@RestController
@RequestMapping("order/orderreturnapply")
public class OrderReturnApplyController {
    @Autowired
    private OrderReturnApplyService orderReturnApplyService;

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("order:orderreturnapply:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = orderReturnApplyService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("order:orderreturnapply:info")
    public R info(@PathVariable("id") Long id){
		OrderReturnApplyEntity orderReturnApply = orderReturnApplyService.getById(id);

        return R.ok().put("orderReturnApply", orderReturnApply);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("order:orderreturnapply:save")
    public R save(@RequestBody OrderReturnApplyEntity orderReturnApply){
		orderReturnApplyService.save(orderReturnApply);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("order:orderreturnapply:update")
    public R update(@RequestBody OrderReturnApplyEntity orderReturnApply){
		orderReturnApplyService.updateById(orderReturnApply);

        return R.ok();
    }

    /**
     * 删除
     *
     * <p>退货单是售后凭证，后台不提供删除入口（前端已去掉），保留接口只用于清测试数据。
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("order:orderreturnapply:delete")
    public R delete(@RequestBody Long[] ids){
		orderReturnApplyService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

    /**
     * 审核退货申请：0 待处理 -> 1 退货中（通过） / 3 已拒绝
     *
     * <p>POST /order/orderreturnapply/audit
     * <br>body: {"id":1,"status":1,"handleNote":"同意退货","companyAddress":"北京市海淀区xx","receiveMan":"售后组","receivePhone":"010-12345678"}
     */
    @PostMapping("/audit")
    //@RequiresPermissions("order:orderreturnapply:audit")
    public R audit(@Validated @RequestBody ReturnApplyAuditVo vo) {
        orderReturnApplyService.audit(vo);

        return R.ok();
    }

    /**
     * 确认收到退货：1 退货中 -> 2 已完成，并生成一条待退款流水
     *
     * <p>POST /order/orderreturnapply/receive   body: {"id":1,"receiveMan":"张三","receiveNote":"外包装完好"}
     */
    @PostMapping("/receive")
    //@RequiresPermissions("order:orderreturnapply:receive")
    public R receive(@Validated @RequestBody ReturnApplyReceiveVo vo) {
        orderReturnApplyService.receive(vo);

        return R.ok();
    }

}
