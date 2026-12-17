package com.fangkuai.fk.thirdparty.component;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fangkuai.common.utils.HttpUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 第三方服务 - 短信发送组件
 *
 * 为什么放在 third-party 而不是认证服务：
 *   短信是「外部供应商接口」，以后可能换服务商、加签名模板、限流重试，
 *   这些都跟商城自己的登录业务无关。认证服务只需要知道「发一条验证码」这件事，
 *   由本服务封装对外部接口的依赖；认证服务通过 Feign 调它。
 *
 * 接口规矩（阿里云市场「网为短信」，简单身份认证 APPCODE）：
 *   POST {host}{path}
 *   Header: Authorization: APPCODE <appCode>   ← 中间一个英文空格
 *   Header: Content-Type: application/x-www-form-urlencoded; charset=UTF-8
 *   Body  : content=code:1234 & template_id=wangweisms996 & phone_number=13800138000
 *
 * HttpUtils 是 fkmall-common 里现成的（阿里云官方示例那份），底层 httpclient，
 * 本模块通过 fkmall-common 传递获得，不需要额外加依赖。
 *
 * appCode 不硬编码在源码里，从配置读（同 OssController 的思路）。
 *
 * @author fk
 */
@Slf4j
@Component
public class SmsComponent {

    @Value("${fkmall.sms.host}")
    private String host;

    @Value("${fkmall.sms.path}")
    private String path;

    @Value("${fkmall.sms.app-code}")
    private String appCode;

    @Value("${fkmall.sms.template-id}")
    private String templateId;

    /**
     * 发送验证码短信
     *
     * @param phone 手机号
     * @param code  验证码
     * @return 是否成功（以 HTTP 200 为准，body 里的业务码打日志）
     */
    public boolean sendCode(String phone, String code) {

        Map<String, String> headers = new HashMap<>();
        headers.put("Authorization", "APPCODE " + appCode);
        headers.put("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");

        Map<String, String> querys = new HashMap<>();

        Map<String, String> bodys = new HashMap<>();
        bodys.put("content", "code:" + code);
        bodys.put("template_id", templateId);
        bodys.put("phone_number", phone);

        try {
            HttpResponse response = HttpUtils.doPost(host, path, "POST", headers, querys, bodys);

            int status = response.getStatusLine().getStatusCode();
            String body = EntityUtils.toString(response.getEntity(), "UTF-8");

            // 关键日志：httpStatus=200 只代表接口受理，body 里还有业务状态，
            // 真正的送达问题（模板未报备、号码被运营商拦）只能拿 request_id 找供应商查
            // 常见失败：401/403 -> AppCode 没填或填错；400 -> 参数不合规
            log.info("【短信】phone={}, code={}, httpStatus={}, response={}", phone, code, status, body);

            // 收紧成功判定：HTTP 200 且 body 里的 status 是 OK
            if (status != 200) {
                return false;
            }
            try {
                JSONObject json = JSON.parseObject(body);
                String bizStatus = json == null ? null : json.getString("status");
                String requestId = json == null ? null : json.getString("request_id");
                if (!"OK".equalsIgnoreCase(bizStatus)) {
                    log.warn("【短信】接口受理但业务状态异常 phone={}, status={}, requestId={}", phone, bizStatus, requestId);
                    return false;
                }
                log.info("【短信】已受理 phone={}, requestId={}（注意：受理成功不等于已送达）", phone, requestId);
                return true;
            } catch (Exception parseEx) {
                // body 不是 JSON 时退回按 HTTP 状态判断，别把能用的通道判死
                log.warn("【短信】返回体无法解析成 JSON，按 HTTP 状态判断 phone={}, body={}", phone, body);
                return true;
            }
        } catch (Exception e) {
            log.error("【短信】发送异常 phone={}, code={}", phone, code, e);
            return false;
        }
    }
}
