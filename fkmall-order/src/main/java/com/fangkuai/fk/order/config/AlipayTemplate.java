package com.fangkuai.fk.order.config;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.fangkuai.fk.order.vo.PayVo;
import jakarta.annotation.PostConstruct;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 支付宝支付模板（沙箱）
 *
 * <p>配置来源（优先级从高到低）：
 * <ol>
 *   <li>Nacos 的 fkmall-order.yaml（生产环境真正生效的地方）；</li>
 *   <li>本服务 application.yml 的 alipay.* 默认值；</li>
 *   <li>环境变量 ALIPAY_MERCHANT_PRIVATE_KEY / ALIPAY_PUBLIC_KEY / ALIPAY_APP_ID /
 *       ALIPAY_NOTIFY_URL / ALIPAY_RETURN_URL（Nacos/yml 里留空时兜底）。</li>
 * </ol>
 *
 * <p>沙箱密钥在支付宝开放平台 → 沙箱应用 → 开发信息 → 接口加签方式（自定义密钥 / RSA2）里获取：
 * 「应用私钥」填 alipay.merchant_private_key，「支付宝公钥」填 alipay.alipay_public_key。
 * 应用私钥必须是 PKCS8 格式（-----BEGIN PRIVATE KEY-----）。
 * 之前这两个值一直为空（privateKeySize=0），一生成支付表单就报
 * "RSA2签名遭遇异常，请检查私钥格式是否正确"。
 */
@ConfigurationProperties(prefix = "alipay")
@Component
@Data
@Slf4j
public class AlipayTemplate {

    // 应用ID,您的APPID，收款账号既是您的APPID对应支付宝账号
    public String app_id;

    // 商户私钥，您的PKCS8格式RSA2私钥（Nacos 里配置，不要提交到 git）
    public String merchant_private_key;

    // 支付宝公钥（不是应用公钥），用于验签
    public String alipay_public_key;

    // 服务器[异步通知]页面路径：必须是公网可达的完整 https 地址
    // 生产走网关 order_host_route：https://order.fkmall.work/payed/notify
    public String notify_url;

    // 页面跳转同步通知页面路径：付款完成后浏览器跳回的页面
    public String return_url;

    // 签名方式
    private String sign_type;

    // 字符编码格式
    private String charset;

    //订单超时时间
    private String timeout = "1m";

    // 支付宝网关；沙箱地址 https://openapi-sandbox.dl.alipaydev.com/gateway.do
    public String gatewayUrl;

    /**
     * 启动时就把"缺密钥"这件事打出来，别等用户点到支付才看见一堆 SDK 异常
     */
    @PostConstruct
    public void checkConfig() {
        if (!StringUtils.hasText(resolvePrivateKey()) || !StringUtils.hasText(resolveAlipayPublicKey())) {
            log.warn("支付宝沙箱未配置完整：alipay.merchant_private_key / alipay.alipay_public_key 为空，"
                    + "真实支付宝支付不可用（「模拟支付」不受影响）。"
                    + "请在 Nacos 的 fkmall-order.yaml 中填写沙箱应用的「应用私钥（PKCS8 / RSA2）」和「支付宝公钥」，"
                    + "或设置环境变量 ALIPAY_MERCHANT_PRIVATE_KEY / ALIPAY_PUBLIC_KEY，然后重启 fkmall-order。");
        }
    }

    /** 私钥：Nacos / yml 没配时回退到环境变量 */
    private String resolvePrivateKey() {
        return firstNonBlank(merchant_private_key, System.getenv("ALIPAY_MERCHANT_PRIVATE_KEY"));
    }

    /** 支付宝公钥：Nacos / yml 没配时回退到环境变量 */
    private String resolveAlipayPublicKey() {
        return firstNonBlank(alipay_public_key, System.getenv("ALIPAY_PUBLIC_KEY"));
    }

    private static String firstNonBlank(String a, String b) {
        return StringUtils.hasText(a) ? a : (StringUtils.hasText(b) ? b : null);
    }

    /**
     * 异步通知验签用的支付宝公钥（同样是清洗 + 环境变量兜底后的值）
     *
     * <p>OrderPayedListener 里验签不能直接用 getAlipay_public_key()：
     * 那样环境变量兜底不生效，而且带 PEM 头尾/换行的公钥会让验签返回 false。
     */
    public String effectiveAlipayPublicKey() {
        return cleanKey(resolveAlipayPublicKey());
    }

    /**
     * 去掉 PEM 头尾和所有空白字符。
     * 支付宝 SDK 要的是纯 Base64 字符串；把 -----BEGIN PRIVATE KEY----- 或换行一起粘进去
     * 会导致签名时报"私钥格式不正确"（Nacos 里多行粘贴很常见）。
     */
    private static String cleanKey(String key) {
        if (key == null) {
            return null;
        }
        return key.replaceAll("-----BEGIN [A-Z ]*KEY-----", "")
                .replaceAll("-----END [A-Z ]*KEY-----", "")
                .replaceAll("\\s", "");
    }

    /**
     * 创建支付宝客户端，并在创建前校验密钥是否真的配置了
     *
     * <p>不校验的话 SDK 会抛 "私钥[privateKey]不可为空 ... privateKeySize=0"，
     * 用户完全看不出该去哪配什么。
     */
    private AlipayClient buildClient() throws AlipayApiException {
        String privateKey = cleanKey(resolvePrivateKey());
        String publicKey = cleanKey(resolveAlipayPublicKey());
        if (!StringUtils.hasText(privateKey)) {
            throw new AlipayApiException("支付宝商户私钥未配置（alipay.merchant_private_key 为空，privateKeySize=0）。"
                    + "请在 Nacos 的 fkmall-order.yaml 中填写沙箱应用的「应用私钥」（RSA2 / PKCS8），"
                    + "或设置环境变量 ALIPAY_MERCHANT_PRIVATE_KEY，然后重启 fkmall-order 服务。");
        }
        if (!StringUtils.hasText(publicKey)) {
            throw new AlipayApiException("支付宝公钥未配置（alipay.alipay_public_key 为空）。"
                    + "请在 Nacos 的 fkmall-order.yaml 中填写沙箱的「支付宝公钥」，"
                    + "或设置环境变量 ALIPAY_PUBLIC_KEY，然后重启 fkmall-order 服务。");
        }
        return new DefaultAlipayClient(gatewayUrl,
                app_id, privateKey, "json",
                charset, publicKey, sign_type);
    }

    public String pay(PayVo vo) throws AlipayApiException {

        //1、根据支付宝的配置生成一个支付客户端
        AlipayClient alipayClient = buildClient();

        //2、创建一个支付请求 //设置请求参数
        AlipayTradePagePayRequest alipayRequest = new AlipayTradePagePayRequest();
        alipayRequest.setReturnUrl(return_url);
        alipayRequest.setNotifyUrl(notify_url);

        //商户订单号，商户网站订单系统中唯一订单号，必填
        String out_trade_no = vo.getOut_trade_no();
        //付款金额，必填
        String total_amount = vo.getTotal_amount();
        //订单名称，必填
        String subject = vo.getSubject();
        //商品描述，可空
        String body = vo.getBody();

        alipayRequest.setBizContent("{\"out_trade_no\":\"" + out_trade_no + "\","
                + "\"total_amount\":\"" + total_amount + "\","
                + "\"subject\":\"" + subject + "\","
                + "\"body\":\"" + body + "\","
                + "\"timeout_express\":\"" + timeout + "\","
                + "\"product_code\":\"FAST_INSTANT_TRADE_PAY\"}");

        String result;
        try {
            result = alipayClient.pageExecute(alipayRequest).getBody();
        } catch (AlipayApiException e) {
            // 最常见的两种：私钥不是沙箱应用的 RSA2 PKCS8 私钥；app_id 和密钥不是同一应用
            log.error("生成支付宝支付表单失败：请检查 alipay.merchant_private_key 是否为沙箱应用的"
                    + " RSA2/PKCS8 应用私钥、alipay.app_id 是否匹配（当前 app_id={}）", app_id, e);
            throw e;
        }

        //会收到支付宝的响应，响应的是一个页面，只要浏览器显示这个页面，就会自动来到支付宝的收银台页面
        System.out.println("支付宝的响应：" + result);

        return result;
    }

    /**
     * 主动查询交易结果（alipay.trade.query）
     *
     * <p>异步通知 notify_url 如果没配成公网地址（之前是 http://127.0.0.1:9010/payed/notify），
     * 支付宝服务器访问不到，handlePayResult 不会被触发，订单状态就不会变成"已付款"。
     * 这里用「同步跳转 + 主动查询」兜底：用户在支付宝付完款跳回 /paySuccess 时，
     * 我们自己去问一次支付宝"这单到底付没付"。这也是支付宝官方推荐的「异步通知 + 主动查询」双保险。
     *
     * @param outTradeNo 商户订单号，就是我们自己的 orderSn
     */
    public AlipayTradeQueryResponse queryPayResult(String outTradeNo) throws AlipayApiException {
        AlipayClient alipayClient = buildClient();

        AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
        request.setBizContent("{\"out_trade_no\":\"" + outTradeNo + "\"}");

        return alipayClient.execute(request);
    }
}
