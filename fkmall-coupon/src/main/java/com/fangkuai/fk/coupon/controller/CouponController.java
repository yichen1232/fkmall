package com.fangkuai.fk.coupon.controller;

import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.coupon.entity.CouponEntity;
import com.fangkuai.fk.coupon.service.CouponService;
import com.fangkuai.fk.coupon.vo.CouponPublishVo;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 优惠券信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 14:43:40
 */
@RestController
@RequestMapping("coupon/coupon")
public class CouponController {
    @Autowired
    private CouponService couponService;



    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("coupon:coupon:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = couponService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("coupon:coupon:info")
    public R info(@PathVariable("id") Long id){
		CouponEntity coupon = couponService.getById(id);

        return R.ok().put("coupon", coupon);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("coupon:coupon:save")
    public R save(@RequestBody CouponEntity coupon){
		couponService.save(coupon);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("coupon:coupon:update")
    public R update(@RequestBody CouponEntity coupon){
		couponService.updateById(coupon);

        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("coupon:coupon:delete")
    public R delete(@RequestBody Long[] ids){
		couponService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }


    /**
     * 发布 / 下架
     *
     * <p>POST /coupon/coupon/{id}/publish    body: {"publish":1}    权限: coupon:coupon:publish
     * <p>校验都在 service 里做，失败抛 IllegalArgumentException，
     * 由 CouponExceptionControllerAdvice 统一转成 R.error(400, msg)，这里不用 try/catch。
     */
    @PostMapping("/{id}/publish")
    //@RequiresPermissions("coupon:coupon:publish")
    public R publish(@PathVariable("id") Long id, @Validated @RequestBody CouponPublishVo vo) {
        couponService.publish(id, vo.getPublish());

        return R.ok();
    }

}
