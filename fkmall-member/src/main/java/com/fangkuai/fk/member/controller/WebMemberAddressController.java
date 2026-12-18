package com.fangkuai.fk.member.controller;

import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.member.entity.MemberReceiveAddressEntity;
import com.fangkuai.fk.member.service.MemberReceiveAddressService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 收货地址的 JSON 接口（Vue 版用）
 *
 * 为什么不直接用老的 MemberReceiveAddressController：
 *   它是给后台管理用的（/list 分页、/info、/save 都要求调用方自己传 memberId），
 *   Vue 侧不能信任前端传的 memberId —— 必须从 session 里取当前登录用户，
 *   否则改个 id 就能看别人的地址。
 *
 * 所以这里以「当前登录会员」为准：memberId 一律从 Redis session 的 loginUser 里取，
 * 请求体里带的 memberId 会被覆盖。老的控制器和后台页面一行不改。
 *
 * 依赖：member 模块启动类上有 @EnableRedisHttpSession，
 * Cookie 名/域和其他服务一致（FKMSESSION / fkmall.work），所以能读到 auth 写的登录态。
 */
@RestController
@RequestMapping("/member/web/address")
@RequiredArgsConstructor
public class WebMemberAddressController {

    private final MemberReceiveAddressService addressService;

    /** 当前登录会员的地址列表 */
    @GetMapping("/list")
    public R list(HttpSession session) {
        MemberResponseVo member = currentMember(session);
        if (member == null) {
            return R.error(401, "请先登录");
        }
        return R.ok().put("addresses", addressService.getAddress(member.getId()));
    }

    /** 新增地址（memberId 由后端从 session 决定，忽略请求体里的值） */
    @PostMapping("/add")
    public R add(@RequestBody MemberReceiveAddressEntity address, HttpSession session) {
        MemberResponseVo member = currentMember(session);
        if (member == null) {
            return R.error(401, "请先登录");
        }
        if (address == null) {
            return R.error(400, "参数不能为空");
        }
        if (StringUtils.isAnyBlank(address.getName(), address.getPhone(), address.getDetailAddress())) {
            return R.error(400, "收货人、手机号、详细地址都要填");
        }

        address.setId(null);
        address.setMemberId(member.getId());
        if (address.getDefaultStatus() == null) {
            address.setDefaultStatus(0);
        }

        try {
            addressService.save(address);
        } catch (Exception e) {
            return R.error(500, "保存地址失败：" + e.getMessage());
        }

        // 直接回最新列表，前端不用再请求一次
        return R.ok().put("addresses", addressService.getAddress(member.getId()));
    }

    private MemberResponseVo currentMember(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object attribute = session.getAttribute(AuthServerConstant.LOGIN_USER);
        return attribute instanceof MemberResponseVo ? (MemberResponseVo) attribute : null;
    }
}
