package com.fangkuai.fk.coupon.controller;

import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.coupon.entity.CouponHistoryEntity;
import com.fangkuai.fk.coupon.service.CouponHistoryService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;

/**
 * 优惠券发放（领取）记录
 *
 * <p>这张表是"账目"：一条 = 某张券发给某个会员、怎么发的、用没用掉。
 * 所以这里**只提供查询和清理，没有新增/修改**：
 * 明细由领券流程在「扣减发行量 + 写明细」的同一个事务里写入，
 * 后台手工新增/修改会让 sms_coupon.receive_count 和明细条数对不上，事后没法对账。
 *
 * <p>语义提醒：getType 0=后台赠送 / 1=主动领取；useType 0=未使用 / 1=已使用 / 2=已过期。
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
@RestController
@RequestMapping("coupon/couponhistory")
public class CouponHistoryController {

    @Autowired
    private CouponHistoryService couponHistoryService;

    /**
     * 列表（分页 + 条件）
     *

     * <p>所有条件都可选，统一放 params 里由 service 拼装；
     * 前端现在只传 key，以后加筛选控件时后端不用改。
     */
    @RequestMapping("/list")
    //@RequiresPermissions("coupon:couponhistory:list")
    public R list(@RequestParam Map<String, Object> params) {
        PageUtils page = couponHistoryService.queryPage(params);

        return R.ok().put("page", page);
    }

    /**
     * 详情
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("coupon:couponhistory:info")
    public R info(@PathVariable("id") Long id) {
        CouponHistoryEntity history = couponHistoryService.getById(id);
        if (history == null) {
            return R.error(400, "发放记录不存在：" + id);
        }

        return R.ok().put("couponHistory", history);
    }

    /**
     * 按券统计发放情况（列表页顶部卡片 / 券详情页用）
     *
     * <p>GET /coupon/couponhistory/statistics?couponId=1
     * <br>返回 {"received":100,"unused":60,"used":30,"expired":10}
     */
    @RequestMapping("/statistics")
    //@RequiresPermissions("coupon:couponhistory:list")
    public R statistics(@RequestParam("couponId") Long couponId) {
        return R.ok().put("statistics", couponHistoryService.statistics(couponId));
    }

    /**
     * 批量删除
     *
     * <p>只用于清理测试数据或误发回收，**别当常规运营操作**：
     * 删了明细，券的 receive_count 不会跟着回退，对账就断了。
     * 真要做"回收"，应该另开接口：明细置为失效 + receive_count 减回去。
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("coupon:couponhistory:delete")
    public R delete(@RequestBody Long[] ids) {
        couponHistoryService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

}
