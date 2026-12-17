package com.fangkuai.fk.auth.component;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fangkuai.common.utils.HttpUtils;
import com.fangkuai.fk.auth.config.SocialLoginProperties;
import com.fangkuai.fk.auth.vo.SocialUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 社交登录：拼授权地址 + 用 code 换用户信息
 *
 * 微信和 QQ 都是 OAuth2 授权码模式，只是地址和返回字段不同，所以放在一个组件里按 provider 分支。
 * 请求用的是 fkmall-common 里现成的 HttpUtils（底层 httpclient，已随 common 传递进来）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SocialLoginComponent {

    public static final String PROVIDER_WECHAT = "wechat";
    public static final String PROVIDER_QQ = "qq";

    private final SocialLoginProperties properties;

    /**
     * 该平台是否已经配好 appId / appSecret
     *
     * yml 里默认是「你的微信开放平台AppID」这种占位值，个人开发者拿不到真实的，
     * 所以这里用「为空 或 含占位中文」判断，没配好就不往平台跳，直接在页面上提示暂不可用。
     */
    public boolean isConfigured(String provider) {
        if (PROVIDER_WECHAT.equals(provider)) {
            return configured(properties.getWechat().getAppId())
                    && configured(properties.getWechat().getAppSecret());
        }
        if (PROVIDER_QQ.equals(provider)) {
            return configured(properties.getQq().getAppId())
                    && configured(properties.getQq().getAppKey());
        }
        return false;
    }

    private boolean configured(String value) {
        return value != null && !value.isBlank() && !value.contains("你的");
    }

    /**
     * 拼接平台的授权页地址，浏览器跳过去就能看到扫码页
     *
     * @param provider wechat / qq
     * @param state    防 CSRF 的随机串，回调时要原样带回来（存在 Redis 里校验）
     */
    public String buildAuthorizeUrl(String provider, String state) {

        if (PROVIDER_WECHAT.equals(provider)) {
            String redirectUri = URLEncoder.encode(properties.getWechat().getRedirectUri(), StandardCharsets.UTF_8);
            // 微信开放平台「网站应用」扫码登录固定地址，末尾的 #wechat_redirect 不能少
            return "https://open.weixin.qq.com/connect/qrconnect"
                    + "?appid=" + properties.getWechat().getAppId()
                    + "&redirect_uri=" + redirectUri
                    + "&response_type=code"
                    + "&scope=snsapi_login"
                    + "&state=" + state
                    + "#wechat_redirect";
        }

        if (PROVIDER_QQ.equals(provider)) {
            String redirectUri = URLEncoder.encode(properties.getQq().getRedirectUri(), StandardCharsets.UTF_8);
            return "https://graph.qq.com/oauth2.0/authorize"
                    + "?response_type=code"
                    + "&client_id=" + properties.getQq().getAppId()
                    + "&redirect_uri=" + redirectUri
                    + "&state=" + state
                    + "&scope=get_user_info";
        }

        throw new IllegalArgumentException("不支持的社交平台：" + provider);
    }

    /**
     * 用回调带回来的 code 换用户信息
     */
    public SocialUser loginByCode(String provider, String code) throws Exception {

        if (PROVIDER_WECHAT.equals(provider)) {
            return wechat(code);
        }
        if (PROVIDER_QQ.equals(provider)) {
            return qq(code);
        }
        throw new IllegalArgumentException("不支持的社交平台：" + provider);
    }

    // ==================== 微信 ====================

    private SocialUser wechat(String code) throws Exception {
        Map<String, String> tokenQuery = new HashMap<>();
        tokenQuery.put("appid", properties.getWechat().getAppId());
        tokenQuery.put("secret", properties.getWechat().getAppSecret());
        tokenQuery.put("code", code);
        tokenQuery.put("grant_type", "authorization_code");

        JSONObject tokenJson = getJson("https://api.weixin.qq.com", "/sns/oauth2/access_token", tokenQuery);
        String accessToken = tokenJson.getString("access_token");
        String openid = tokenJson.getString("openid");
        if (accessToken == null || openid == null) {
            throw new IllegalStateException("微信换取 access_token 失败：" + tokenJson.toJSONString());
        }

        Map<String, String> userQuery = new HashMap<>();
        userQuery.put("access_token", accessToken);
        userQuery.put("openid", openid);
        userQuery.put("lang", "zh_CN");
        JSONObject userJson = getJson("https://api.weixin.qq.com", "/sns/userinfo", userQuery);

        SocialUser socialUser = new SocialUser();
        socialUser.setProvider(PROVIDER_WECHAT);
        socialUser.setSocialUid(PROVIDER_WECHAT + "_" + openid);
        socialUser.setAccess_token(accessToken);
        socialUser.setNickname(userJson.getString("nickname"));
        socialUser.setHeader(userJson.getString("headimgurl"));
        socialUser.setGender(userJson.getInteger("sex"));
        return socialUser;
    }

    // ==================== QQ ====================

    private SocialUser qq(String code) throws Exception {
        // 1、code 换 access_token（加 fmt=json，否则返回的是 access_token=xxx&expires_in=xxx 这种字符串）
        Map<String, String> tokenQuery = new HashMap<>();
        tokenQuery.put("grant_type", "authorization_code");
        tokenQuery.put("client_id", properties.getQq().getAppId());
        tokenQuery.put("client_secret", properties.getQq().getAppKey());
        tokenQuery.put("code", code);
        tokenQuery.put("redirect_uri", properties.getQq().getRedirectUri());
        tokenQuery.put("fmt", "json");

        JSONObject tokenJson = getJson("https://graph.qq.com", "/oauth2.0/token", tokenQuery);
        String accessToken = tokenJson.getString("access_token");
        if (accessToken == null) {
            throw new IllegalStateException("QQ 换取 access_token 失败：" + tokenJson.toJSONString());
        }

        // 2、拿 openid
        Map<String, String> meQuery = new HashMap<>();
        meQuery.put("access_token", accessToken);
        meQuery.put("fmt", "json");
        JSONObject meJson = getJson("https://graph.qq.com", "/oauth2.0/me", meQuery);
        String openid = meJson.getString("openid");
        if (openid == null) {
            throw new IllegalStateException("QQ 获取 openid 失败：" + meJson.toJSONString());
        }

        // 3、拿昵称头像
        Map<String, String> userQuery = new HashMap<>();
        userQuery.put("access_token", accessToken);
        userQuery.put("oauth_consumer_key", properties.getQq().getAppId());
        userQuery.put("openid", openid);
        JSONObject userJson = getJson("https://graph.qq.com", "/user/get_user_info", userQuery);

        SocialUser socialUser = new SocialUser();
        socialUser.setProvider(PROVIDER_QQ);
        socialUser.setSocialUid(PROVIDER_QQ + "_" + openid);
        socialUser.setAccess_token(accessToken);
        socialUser.setNickname(userJson.getString("nickname"));
        // QQ 头像有 figureurl_qq_2 / figureurl_qq_1 两档，2 是 100x100
        socialUser.setHeader(userJson.getString("figureurl_qq_2"));
        socialUser.setGender("男".equals(userJson.getString("gender")) ? 1 : 2);
        return socialUser;
    }

    /**
     * 发 GET 并把 body 解析成 JSON
     */
    private JSONObject getJson(String host, String path, Map<String, String> querys) throws Exception {
        HttpResponse response = HttpUtils.doGet(host, path, "GET", new HashMap<>(), querys);
        String body = EntityUtils.toString(response.getEntity(), "UTF-8");
        log.info("【社交登录】{} {} -> {}", host, path, body);
        return JSON.parseObject(body);
    }
}
