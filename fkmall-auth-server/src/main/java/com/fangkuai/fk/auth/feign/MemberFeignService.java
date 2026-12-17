package com.fangkuai.fk.auth.feign;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.auth.vo.SocialUser;
import com.fangkuai.fk.auth.vo.UserLoginVo;
import com.fangkuai.fk.auth.vo.UserRegisterVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient("fkmall-member")
public interface MemberFeignService {

    @PostMapping("/member/member/regist")
    R regist(@RequestBody UserRegisterVo vo);

    @PostMapping("/member/member/login")
    R login(@RequestBody UserLoginVo vo);

    /**
     * 社交登录：member 侧按 socialUid 找会员，没有就自动建一个
     */
    @PostMapping("/member/member/oauth2/Login")
    R oauth2Login(@RequestBody SocialUser socialUser);
}
