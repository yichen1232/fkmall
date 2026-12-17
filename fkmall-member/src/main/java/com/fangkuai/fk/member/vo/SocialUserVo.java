package com.fangkuai.fk.member.vo;

import lombok.Data;

/**
 * 社交用户（member 侧接收 auth 服务 Feign 传过来的数据）
 *
 * 字段名必须和认证服务的 SocialUser 一致，否则 JSON 反序列化后是 null。
 */
@Data
public class SocialUserVo {

    /** wechat / qq */
    private String provider;

    /** 平台内唯一 id，带前缀，例如 wechat_o6_bAZxxxx */
    private String socialUid;

    private String access_token;

    private String nickname;

    private String header;

    private Integer gender;
}
