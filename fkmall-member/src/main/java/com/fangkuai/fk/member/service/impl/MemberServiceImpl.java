package com.fangkuai.fk.member.service.impl;

import com.fangkuai.fk.member.dao.MemberLevelDao;
import com.fangkuai.fk.member.exception.PhoneException;
import com.fangkuai.fk.member.exception.UsernameException;
import com.fangkuai.fk.member.vo.MemberUserLoginVo;
import com.fangkuai.fk.member.vo.MemberUserRegisterVo;
import com.fangkuai.fk.member.vo.SocialUserVo;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.Date;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;

import com.fangkuai.fk.member.dao.MemberDao;
import com.fangkuai.fk.member.entity.MemberEntity;
import com.fangkuai.fk.member.service.MemberService;


@Service("memberService")
@RequiredArgsConstructor
public class MemberServiceImpl extends ServiceImpl<MemberDao, MemberEntity> implements MemberService {

    private final MemberLevelDao memberLevelDao;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<MemberEntity> page = this.page(
                new Query<MemberEntity>().getPage(params),
                new QueryWrapper<MemberEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public void regist(MemberUserRegisterVo vo) {
        MemberEntity memberEntity = new MemberEntity();

        memberEntity.setLevelId(memberLevelDao.getDefaultLevel().getId());

        checkPhoneUnique(vo.getPhone());
        checkUsernameUnique(vo.getUserName());

        memberEntity.setMobile(vo.getPhone());
        memberEntity.setUsername(vo.getUserName());

        /*
         * 昵称/性别必须给默认值：
         * 页面上所有"欢迎, ${session.loginUser.nickname}"（首页、购物车、检索页、订单确认页）
         * 取的都是 ums_member.nickname，注册时不写这一列，登录后顶部就显示空白。
         * gender 给 0（未知）只是避免下游判空，前端性别图标不至于出 undefined。
         */
        memberEntity.setNickname(vo.getUserName());
        memberEntity.setGender(0);

        //密码加密
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        String encode = passwordEncoder.encode(vo.getPassword());
        memberEntity.setPassword(encode);

        // 注册时间：入库后「30 天自动好评」「会员统计」都要用，
        // 不设的话这一列是 NULL（表上允许为空，所以不会报错，但数据是残的）
        memberEntity.setCreateTime(new Date());

        baseMapper.insert(memberEntity);


    }

    @Override
    public void checkPhoneUnique(String phone) throws PhoneException {
        Long count = baseMapper.selectCount(new QueryWrapper<MemberEntity>().eq("mobile", phone));
        if(count > 0){
            throw new PhoneException();
        }

    }

    @Override
    public void checkUsernameUnique(String name) throws UsernameException {
        Long count = baseMapper.selectCount(new QueryWrapper<MemberEntity>().eq("username", name));
        if(count > 0){
            throw new UsernameException();
        }
    }

    @Override
    public MemberEntity login(MemberUserLoginVo vo) {
        String loginacct = vo.getLoginacct();
        String password = vo.getPassword();

        MemberEntity entity = baseMapper.selectOne(new QueryWrapper<MemberEntity>()
                .eq("username", loginacct).or().eq("mobile", loginacct));
        if (entity == null){
            return null;
        }else {
            String passwordDb = entity.getPassword();
            BCryptPasswordEncoder passwordEncoder =new BCryptPasswordEncoder();
            boolean matches = passwordEncoder.matches(password, passwordDb);
            if (matches){
                return entity;
            }else {
                return null;
            }
        }

    }

    /**
     * 社交登录：按 socialUid 找会员，没有就自动注册一个
     *
     * 这里不做密码校验——社交登录的可信度来自平台返回的 openid，
     * 所以 first-time 必须是「找不到就建」，再 next time 直接按 socialUid 命中。
     */
    @Override
    public MemberEntity oauth2Login(SocialUserVo vo) {

        // 1、先按社交 id 找
        MemberEntity entity = baseMapper.selectOne(
                new QueryWrapper<MemberEntity>().eq("social_uid", vo.getSocialUid()));

        if (entity != null) {
            // 2、老用户：刷新 token，防止过期后再次登录拿不到资料
            entity.setAccessToken(vo.getAccess_token());
            baseMapper.updateById(entity);
            return entity;
        }

        // 3、新用户：用平台昵称当一个默认用户名，重名就补上社交 id 后 6 位
        MemberEntity memberEntity = new MemberEntity();
        memberEntity.setLevelId(memberLevelDao.getDefaultLevel().getId());
        memberEntity.setSocialUid(vo.getSocialUid());
        memberEntity.setAccessToken(vo.getAccess_token());
        memberEntity.setNickname(vo.getNickname());
        memberEntity.setHeader(vo.getHeader());
        memberEntity.setGender(vo.getGender());
        memberEntity.setCreateTime(new Date());
        // 社交登录没有手机号，mobile 留空；sourceType 记一下来源（1 表示社交登录）
        memberEntity.setSourceType(1);

        String username = org.apache.commons.lang3.StringUtils.isBlank(vo.getNickname())
                ? vo.getProvider() + "_user"
                : vo.getNickname();
        memberEntity.setUsername(uniqueUsername(username, vo.getSocialUid()));

        baseMapper.insert(memberEntity);
        return memberEntity;
    }

    /**
     * 生成唯一用户名：昵称可能和别人重复，撞了就拼上 socialUid 的后 6 位
     */
    private String uniqueUsername(String username, String socialUid) {
        Long count = baseMapper.selectCount(new QueryWrapper<MemberEntity>().eq("username", username));
        if (count == 0) {
            return username;
        }
        String suffix = socialUid.length() >= 6 ? socialUid.substring(socialUid.length() - 6) : socialUid;
        return username + "_" + suffix;
    }
}