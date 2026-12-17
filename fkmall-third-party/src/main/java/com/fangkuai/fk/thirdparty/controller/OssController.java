package com.fangkuai.fk.thirdparty.controller;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.common.utils.BinaryUtil;
import com.aliyun.oss.model.MatchMode;
import com.aliyun.oss.model.PolicyConditions;
import com.fangkuai.common.utils.R;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 方块商城 - 阿里云 OSS 签名直传
 *
 * 流程（前端直传，文件不经过网关和本服务）：
 *   1. 前端 GET /api/thirdparty/oss/policy 拿到 policy / signature / host / dir
 *   2. 前端把文件连同这些字段直接 POST 到 OSS（host）
 *   3. 上传成功后前端拿 host + '/' + key 当图片地址存进业务表
 *
 * 与常见写法的差别（有意为之）：
 *   - endpoint / accessKeyId / accessKeySecret / bucket 全部从配置读，不硬编码在源码里；
 *     这里改成从配置读，不把密钥写进代码；
 *   - 凭证有效期 30 分钟，避免前端选完文件就过期；
 *   - 异常分支记日志并返回错误，避免前端拿到空 data。
 *
 * 注意：本模块用的是裸 SDK（aliyun-sdk-oss），没有 alicloud-oss starter，
 * 所以 spring.cloud.alicloud.* 这些属性不会被自动装配，必须像下面这样手动 @Value 注入。
 *
 * @author fk
 */
@RestController
@RequestMapping("/oss")
public class OssController {

    private static final Logger log = LoggerFactory.getLogger(OssController.class);

    private static final DateTimeFormatter DIR_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /** 直传凭证有效期：30 分钟 */
    private static final long EXPIRE_SECONDS = 30 * 60L;

    /** 单文件大小上限：1GB */
    private static final long MAX_SIZE = 1024L * 1024L * 1000L;

    @Value("${spring.cloud.alicloud.access-key}")
    private String accessKeyId;

    @Value("${spring.cloud.alicloud.secret-key}")
    private String accessKeySecret;

    @Value("${spring.cloud.alicloud.oss.endpoint}")
    private String endpoint;

    @Value("${spring.cloud.alicloud.oss.bucket}")
    private String bucket;

    @GetMapping("/policy")
    public R policy() {
        String host = "https://" + bucket + "." + endpoint;
        String dir = LocalDate.now().format(DIR_FORMAT) + "/";

        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
        try {
            long expireEndTime = System.currentTimeMillis() + EXPIRE_SECONDS * 1000L;
            Date expiration = new Date(expireEndTime);

            PolicyConditions conditions = new PolicyConditions();
            conditions.addConditionItem(PolicyConditions.COND_CONTENT_LENGTH_RANGE, 0, MAX_SIZE);
            conditions.addConditionItem(MatchMode.StartWith, PolicyConditions.COND_KEY, dir);

            String postPolicy = ossClient.generatePostPolicy(expiration, conditions);
            String encodedPolicy = BinaryUtil.toBase64String(postPolicy.getBytes(StandardCharsets.UTF_8));
            String postSignature = ossClient.calculatePostSignature(postPolicy);

            Map<String, String> respMap = new LinkedHashMap<>();
            respMap.put("accessid", accessKeyId);
            respMap.put("policy", encodedPolicy);
            respMap.put("signature", postSignature);
            respMap.put("dir", dir);
            respMap.put("host", host);
            respMap.put("expire", String.valueOf(expireEndTime / 1000));

            return R.ok().put("data", respMap);
        } catch (Exception e) {
            log.error("生成 OSS 直传 policy 失败, endpoint={}, bucket={}", endpoint, bucket, e);
            return R.error("生成 OSS 上传凭证失败");
        } finally {
            ossClient.shutdown();
        }
    }
}