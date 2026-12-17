package com.fangkuai.fk.member.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.fk.member.entity.MemberEntity;
import com.fangkuai.fk.member.exception.PhoneException;
import com.fangkuai.fk.member.exception.UsernameException;
import com.fangkuai.fk.member.vo.MemberUserLoginVo;
import com.fangkuai.fk.member.vo.MemberUserRegisterVo;
import com.fangkuai.fk.member.vo.SocialUserVo;

import java.util.Map;

/**
 * 会员
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:09:23
 */
public interface MemberService extends IService<MemberEntity> {

    PageUtils queryPage(Map<String, Object> params);

    void regist(MemberUserRegisterVo vo);

    void checkPhoneUnique(String phone) throws PhoneException;
    void checkUsernameUnique(String name) throws UsernameException;

    MemberEntity login(MemberUserLoginVo vo);

    /**
     * 社交登录：按 socialUid 查会员，没有就自动注册一个
     */
    MemberEntity oauth2Login(SocialUserVo socialUserVo);
}

