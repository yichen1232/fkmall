package com.fangkuai.fk.coupon.controller;

import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.coupon.service.CouponHistoryService;
import com.fangkuai.fk.coupon.service.CouponService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 优惠券的 C 端接口（Vue 商城用）
 *
 * <p>和后台的 CouponController 分开：后台走 XxxEntity 的通用 CRUD，
 * C 端只开放"能领哪些券 / 领一张 / 我的券"，并且**会员身份一律从 session 取**，
 * 请求里带的 memberId 一概不认 —— 否则改个 id 就能替别人领券。
 *
 * <p>登录态依赖启动类的 {@code @EnableRedisHttpSession} + config/FkmallSessionConfig
 * （Cookie 名 FKMSESSION、域 fkmall.work），和 auth / cart / order / member 读的是同一份 Redis session。
 *
 * <p>路径在网关下的完整地址：/api/coupon/coupon/web/**
 *
 * @author fk
 */
@RestController
@RequestMapping("/coupon/coupon/web")
@RequiredArgsConstructor
public class WebCouponController {

    private final CouponService couponService;
    private final CouponHistoryService couponHistoryService;

    /**
     * 领券
     *
     * <p>POST /api/coupon/coupon/web/receive?couponId=1
     *
     * <p>业务校验（是否发布/时间窗/库存/每人限领）都在 service 里做，失败抛
     * IllegalArgumentException，由 CouponExceptionControllerAdvice 转成 R.error(400, msg)。
     */
    @PostMapping("/receive")
    public R receive(@RequestParam("couponId") Long couponId, HttpSession session) {
        MemberResponseVo member = currentMember(session);
        if (member == null) {
            return R.error(401, "请先登录");
        }
        if (couponId == null) {
            return R.error(400, "couponId 不能为空");
        }

        couponService.receive(couponId, member.getId(), member.getNickname());

        return R.ok();
    }

    /**
     * 领券中心列表
     *
     * <p>GET /api/coupon/coupon/web/center?couponType=&amp;page=1&amp;limit=12
     *
     * <p>未登录也能看（memberId 传 null，myReceived 全是 0），点「立即领取」时才要求登录。
     */
    @GetMapping("/center")
    public R center(@RequestParam Map<String, Object> params, HttpSession session) {
        MemberResponseVo member = currentMember(session);
        Long memberId = member == null ? null : member.getId();

        return R.ok().put("page", couponService.listCenter(params, memberId));
    }

    /**
     * 我的优惠券（发放记录 + 券面信息）
     *
     * <p>GET /api/coupon/coupon/web/mine
     * <br>返回 { "list": [ {historyId, couponId, couponName, amount, useType, ...} ] }
     */
    @GetMapping("/mine")
    public R mine(HttpSession session) {
        MemberResponseVo member = currentMember(session);
        if (member == null) {
            return R.error(401, "请先登录");
        }

        return R.ok().put("list", couponHistoryService.listMine(member.getId()));
    }

    /**
     * 取当前登录会员。
     *
     * <p>session 里存的是 auth 服务登录成功后写入的 loginUser（MemberResponseVo），
     * 没登录时是 null —— C 端接口统一返回 401，让前端跳登录页。
     */
    private MemberResponseVo currentMember(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object attribute = session.getAttribute(AuthServerConstant.LOGIN_USER);

        return attribute instanceof MemberResponseVo ? (MemberResponseVo) attribute : null;
    }

}
