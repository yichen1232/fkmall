// ============================================================
// 【暂不启用】微信支付账号配置（支付章节）
// 这个文件本身编译没问题（只有注解 + lombok），只是现在没有任何代码读它，
// 而且 yml 里还没有 wx.* 配置，先整体注释掉，保持 config 包干净。
// 学到这里时：去掉每行开头的 "// "，在 yml 里补 wx.app-id / mch-id / mch-key / notify-url / return-url。
// ============================================================
// package com.fangkuai.fk.order.config;
//
// import lombok.Data;
// import org.springframework.boot.context.properties.ConfigurationProperties;
// import org.springframework.stereotype.Component;
//
// /**
//  * @Description:
//  * @Created: with IntelliJ IDEA.
//  * @author: 夏沫止水
//  * @createTime: 2020-07-08 22:52
//  **/
//
// @Component
// @ConfigurationProperties(prefix = "wx")
// @Data
// public class WxAccountConfig {
//
//     private String appId;
//
//     private String mchId;
//
//     private String mchKey;
//
//     private String notifyUrl;
//
//     private String returnUrl;
//
// }
