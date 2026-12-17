package com.fangkuai.fk.auth.vo;

import lombok.Data;

/**
 * 社交用户信息
 *
 * 各平台的返回字段完全不一样，这里统一成一份：
 *   微信：access_token / openid / nickname / headimgurl / sex
 *   QQ  ：access_token / openid / nickname / figureurl_qq_2 / gender
 *   微博：access_token / uid / nickname / ...
 *
 * socialUid 统一存「平台前缀_openid」，比如 wechat_o6_bAZxxxx、qq_4A2C9xxx，
 * 因为微信和 QQ 的 openid 是两套号段，只存 openid 以后可能撞。
 *
 * 原有字段（access_token / remind_in / expires_in / uid / isRealName）是微博那套的命名，
 * 保留不动，新平台往里加字段即可。
 */
@Data
public class SocialUser {

    private String access_token;

    private String remind_in;

    private long expires_in;

    private String uid;

    private String isRealName;

    /** 平台标识：wechat / qq / weibo */
    private String provider;

    /** 平台内唯一 id，带平台前缀，例如 wechat_o6_bAZxxxx */
    private String socialUid;

    /** 昵称 */
    private String nickname;

    /** 头像 */
    private String header;

    /** 性别：1 男 2 女 0 未知 */
    private Integer gender;

}
