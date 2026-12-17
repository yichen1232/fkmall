// ============================================================
// 【本项目不做微信支付】—— 结论先行：不是漏做，是环境不具备
//
// 直接原因（做过调研的结论）：
//   微信支付【没有沙箱环境】，必须企业主体认证 + 微信商户号(mchId) + API 密钥，
//   回调域名还要备案。个人开发者拿不到这些，代码写了也跑不通，
//   所以支付能力统一走支付宝沙箱（config/AlipayTemplate）。
//   答辩/验收时如果被问"为什么只有支付宝"，答这一条即可。
//
// 下面是留作参考的接入骨架（整体注释，不参与编译），本来还需要补 3 处才能打开：
//   1) pom 里没有 best-pay-sdk 依赖（com.lly835.bestpay.* 全都找不到），
//      坐标大约长这样，需要自己确认可用版本：
//        <dependency>
//            <groupId>com.lly835</groupId>
//            <artifactId>best-pay-sdk</artifactId>
//            <version>1.4.0</version>
//        </dependency>
//   2) 它依赖 WxAccountConfig，而那份配置文件现在是整体注释状态（见同目录）。
//   3) javax.annotation.Resource 在 Boot 3 里已改成 jakarta.annotation.Resource。
//
// 以后真要做（改完上面 3 点再打开）：
//   去掉每行开头的 "// "，并把 import 补全：
//     import com.lly835.bestpay.config.WxPayConfig;
//     import com.lly835.bestpay.service.BestPayService;
//     import com.lly835.bestpay.service.impl.BestPayServiceImpl;
//     import jakarta.annotation.Resource;
//   同时在 yml 里补 wx.app-id / mch-id / mch-key / notify-url / return-url。
// ============================================================
// package com.fangkuai.fk.order.config;
//
// import com.lly835.bestpay.config.WxPayConfig;
// import com.lly835.bestpay.service.BestPayService;
// import com.lly835.bestpay.service.impl.BestPayServiceImpl;
// import jakarta.annotation.Resource;
// import org.springframework.context.annotation.Bean;
// import org.springframework.stereotype.Component;
//
// /**
//  * @Description:
//  * @Created: with IntelliJ IDEA.
//  * @author: 夏沫止水
//  * @createTime: 2020-07-08 22:53
//  **/
//
// @Component
// public class BestPayConfig {
//
//     @Resource
//     private WxAccountConfig wxAccountConfig;
//
//     @Bean
//     public BestPayService bestPayService() {
//
//         BestPayServiceImpl bestPayService = new BestPayServiceImpl();
//         bestPayService.setWxPayConfig(wxPayConfig());
//         return bestPayService;
//     }
//
//     @Bean
//     public WxPayConfig wxPayConfig() {
//         WxPayConfig wxPayConfig = new WxPayConfig();
//         wxPayConfig.setAppId(wxAccountConfig.getAppId());
//         wxPayConfig.setMchId(wxAccountConfig.getMchId());
//         wxPayConfig.setMchKey(wxAccountConfig.getMchKey());
//         //192.168.50.101 同一局域网可访问
//         //125.121.56.227 云服务器可行，家庭宽带不行(路由器、光猫)
//         wxPayConfig.setNotifyUrl(wxAccountConfig.getNotifyUrl());
//         wxPayConfig.setReturnUrl(wxAccountConfig.getReturnUrl());
//         return wxPayConfig;
//     }
//
// }
