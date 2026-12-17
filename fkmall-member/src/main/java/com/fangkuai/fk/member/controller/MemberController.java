package com.fangkuai.fk.member.controller;

import java.util.Arrays;
import java.util.Map;

import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.fk.member.exception.PhoneException;
import com.fangkuai.fk.member.exception.UsernameException;
import com.fangkuai.fk.member.vo.MemberUserLoginVo;
import com.fangkuai.fk.member.vo.MemberUserRegisterVo;
import com.fangkuai.fk.member.vo.SocialUserVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.member.entity.MemberEntity;
import com.fangkuai.fk.member.service.MemberService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 会员
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 15:09:23
 */
@RestController
@RequestMapping("member/member")
public class MemberController {
    @Autowired
    private MemberService memberService;

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("member:member:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = memberService.queryPage(params);

        return R.ok().put("page", page);
    }

    @PostMapping("/login")
    public R login(@RequestBody MemberUserLoginVo vo){

        MemberEntity entity = memberService.login(vo);
        if (entity != null) {
            // 成功也带 code=0：认证服务那边用 Integer.valueOf(0).equals(r.getCode()) 判断，
            // 而 R.ok() 是空对象（没有 code 键），只 put("member") 会让 code 为 null，被当成失败
            return R.ok().put("code", 0).put("member", entity);
        }else {
            return R.error(BizCodeEnume.LOGINACCT_PASSWORD_EXCEPTION.getCode(), BizCodeEnume.LOGINACCT_PASSWORD_EXCEPTION.getMessage());
        }
    }

    /**
     * 社交登录（微信 / QQ）
     *
     * 认证服务拿到 openid 后调这里：按 socialUid 找会员，没有就自动注册一个。
     * 成功同样要带 code=0，否则 auth 那边 equals(0) 判断会当成失败。
     */
    @PostMapping("/oauth2/Login")
    public R oauth2Login(@RequestBody SocialUserVo vo) {
        try {
            MemberEntity entity = memberService.oauth2Login(vo);
            return R.ok().put("code", 0).put("member", entity);
        } catch (Exception e) {
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(), "社交登录失败：" + e.getMessage());
        }
    }

    @PostMapping("/regist")
    public R regist(@RequestBody MemberUserRegisterVo vo){

        try {
            memberService.regist(vo);
        }catch (PhoneException e){
            return R.error(BizCodeEnume.PHONE_EXIST_EXCEPTION.getCode(), BizCodeEnume.PHONE_EXIST_EXCEPTION.getMessage());
        }catch (UsernameException e){
            return R.error(BizCodeEnume.USER_EXIST_EXCEPTION.getCode(), BizCodeEnume.USER_EXIST_EXCEPTION.getMessage());
        }catch (DataIntegrityViolationException e){
            /*
             * 兜底：并发注册时两个请求可能都过了 checkPhoneUnique，
             * 最后落库会被 ums_member 上的唯一索引 uk_ums_member_mobile 拦住（1062）。
             * 这里把它翻译成和手动校验一样的提示，别让前端收到 500。
             */
            return R.error(BizCodeEnume.PHONE_EXIST_EXCEPTION.getCode(), BizCodeEnume.PHONE_EXIST_EXCEPTION.getMessage());
        }

        // 成功要显式带上 code=0：认证服务那边是用 Integer.valueOf(0).equals(r.getCode()) 判断的，
        // 而 common 里的 R.ok() 返回空对象（没有 code 键），getCode() 会是 null，被当成失败处理
        return R.ok().put("code", 0);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("member:member:info")
    public R info(@PathVariable("id") Long id){
		MemberEntity member = memberService.getById(id);

        return R.ok().put("member", member);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("member:member:save")
    public R save(@RequestBody MemberEntity member){
		memberService.save(member);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("member:member:update")
    public R update(@RequestBody MemberEntity member){
		memberService.updateById(member);

        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("member:member:delete")
    public R delete(@RequestBody Long[] ids){
		memberService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

}
