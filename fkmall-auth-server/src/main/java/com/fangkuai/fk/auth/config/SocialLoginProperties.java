package com.fangkuai.fk.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 社交登录配置，绑定 application.yml 里的 fkmall.oauth.*
 *
 * 两个平台都是 OAuth2 授权码模式，流程一样：
 *   1. 浏览器跳到平台的授权页（带 appid + redirect_uri + state）
 *   2. 用户扫码/点同意，平台回调 redirect_uri 并带上 code
 *   3. 后端拿 code 换 access_token，再拿 token 取 openid 和昵称头像
 *   4. 用 openid 找会员，没有就建一个，然后写 session
 *
 * 前置条件（不做完，代码写好了也登不上）：
 *   - 微信：需要「微信开放平台」的【网站应用】，审核通过才给 AppID/AppSecret，
 *           且授权回调域必须是你备案过的域名（不能是 IP、不能带端口）
 *   - QQ ：需要「QQ 互联」创建应用并审核通过，回调地址同样要备案域名
 *   - 平台的服务器要能回调到你：本机开发要用内网穿透（ngrok / natapp / frp），
 *     把穿透域名填到 redirect-uri，并在平台后台登记
 */
@Component
@ConfigurationProperties(prefix = "fkmall.oauth")
@Data
public class SocialLoginProperties {

    private Wechat wechat = new Wechat();

    private Qq qq = new Qq();

    @Data
    public static class Wechat {
        /** 微信开放平台网站应用的 AppID */
        private String appId;
        /** AppSecret */
        private String appSecret;
        /** 授权回调地址，必须与开放平台登记的授权回调域一致 */
        private String redirectUri;
    }

    @Data
    public static class Qq {
        /** QQ 互联的 APP ID */
        private String appId;
        /** APP Key */
        private String appKey;
        /** 授权回调地址 */
        private String redirectUri;
    }
}
