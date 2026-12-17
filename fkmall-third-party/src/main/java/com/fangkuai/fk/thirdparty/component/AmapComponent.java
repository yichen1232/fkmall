package com.fangkuai.fk.thirdparty.component;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fangkuai.common.utils.HttpUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * 第三方服务 - 高德地图 Web 服务 API 组件
 *
 * 为什么放在 third-party：和短信/OSS 一个道理，高德是「外部供应商」，
 * 以后可能换百度/腾讯地图、可能加缓存和限流，这些都跟商城自己的业务无关。
 * 别的服务（会员收货地址、订单运费估算、后台门店管理）需要时通过 Feign 调本服务。
 *
 * 用的是高德「Web 服务 API」（HTTP + key），不是 JS API：
 *   - JS API 的 key 会暴露给浏览器，还得配域名白名单；
 *   - Web 服务 key 只在服务端使用，可以开「数字签名」防刷。
 *
 * 官方接口（host 固定 https://restapi.amap.com，v3 版本）：
 *   逆地理编码  GET /v3/geocode/regeo?location=lng,lat&extensions=base|all
 *   地理编码    GET /v3/geocode/geo?address=xxx&city=xxx
 *   IP 定位     GET /v3/ip?ip=x.x.x.x
 *   距离测量    GET /v3/distance?origins=lng,lat&destination=lng,lat&type=0|1|3
 *
 * 两个容易踩的坑：
 *   1. 高德返回 HTTP 都是 200，"成功/失败"看 body 里的 status 字段（1 成功 / 0 失败），
 *      失败原因在 info + infocode 里（常见 INVALID_USER_KEY=10001、SERVICE_NOT_AVAILABLE=10004、
 *      DAILY_QUERY_OVER_LIMIT=10003），所以不能只看 HTTP 状态码。
 *   2. location 是「经度,纬度」（lng 在前），经纬度写反了不报错，只会返回一个莫名其妙的地点。
 *
 * key / secret 不写死在源码里，从配置读（Nacos 的 amap.yml，见 application.yml 的 config.import）。
 * secret 只有在这个 key 开启了「数字签名」时才有值，没开就留空，不要随意添加 sig 参数，
 * 开了签名却没算 sig 会被拒（INVALID_USER_SCODE=10007）。
 *
 * @author fk
 */
@Slf4j
@Component
// @RefreshScope：Nacos 里改了 amap.yml 的 key/secret 之后，不用重启服务即可生效
//（没有这个注解的话 @Value 只在启动时注入一次）
@RefreshScope
public class AmapComponent {

    /** 高德 Web 服务域名（写死也行，但留成配置，以后换代理/内网网关方便） */
    @Value("${fkmall.amap.host:https://restapi.amap.com}")
    private String host;

    /** Web 服务 key；默认空串，没配时不要让整个服务起不来（会由接口返回明确错误） */
    @Value("${fkmall.amap.key:}")
    private String key;

    /** 数字签名私钥，仅当 key 开了「数字签名」时配置 */
    @Value("${fkmall.amap.secret:}")
    private String secret;

    /** key 是否已经配置好，接口里用来给出可读的错误提示 */
    public boolean isConfigured() {
        return key != null && !key.trim().isEmpty();
    }
    /**
     * 逆地理编码：经纬度 -> 地址
     *
     * @param location   "116.481488,39.990464"（经度在前）
     * @param withDetail true 时返回周边 POI/道路（extensions=all），收货地址补全用 base 就够
     */
    public JSONObject regeo(String location, boolean withDetail) throws Exception {
        Map<String, String> querys = new HashMap<>();
        querys.put("location", location);
        querys.put("extensions", withDetail ? "all" : "base");
        querys.put("batch", "false");
        return get("/v3/geocode/regeo", querys);
    }

    /**
     * 地理编码：地址 -> 经纬度
     *
     * @param address 结构化地址，如「北京市朝阳区阜通东大街6号」
     * @param city    可选，限定城市（城市名/adcode/citycode 都行），能显著提高命中率
     */
    public JSONObject geo(String address, String city) throws Exception {
        Map<String, String> querys = new HashMap<>();
        querys.put("address", address);
        if (city != null && !city.trim().isEmpty()) {
            querys.put("city", city);
        }
        return get("/v3/geocode/geo", querys);
    }

    /**
     * IP 定位：IP -> 省市区（只到城市级，不返回街道）
     *
     * @param ip 不传则取高德看到的请求方 IP
     */
    public JSONObject ip(String ip) throws Exception {
        Map<String, String> querys = new HashMap<>();
        if (ip != null && !ip.trim().isEmpty()) {
            querys.put("ip", ip);
        }
        return get("/v3/ip", querys);
    }

    /**
     * 距离测量：两个坐标之间的行驶/直线距离，用来估算配送距离和运费
     *
     * @param origins     "116.481028,39.989643"
     * @param destination "116.434446,39.90816"
     * @param type        "1" 驾车导航距离（默认）/ "0" 直线距离 / "3" 步行距离
     */
    public JSONObject distance(String origins, String destination, String type) throws Exception {
        Map<String, String> querys = new HashMap<>();
        querys.put("origins", origins);
        querys.put("destination", destination);
        querys.put("type", type == null || type.trim().isEmpty() ? "1" : type);
        return get("/v3/distance", querys);
    }

    /**
     * 行政区划查询：省 / 市 / 区三级联动用
     *
     * @param keywords    省份名、市名、区名或 adcode；传「中国」拿全部省
     * @param subdistrict 返回几级下级：1=只返回下一级；2=返回下两级（省 -> 市 + 市下的区，一次到位少一次请求）；
     *                    0=只返回本级信息（拿某一级的 adcode/边界）
     */
    public JSONObject district(String keywords, int subdistrict) throws Exception {
        Map<String, String> querys = new HashMap<>();
        if (keywords != null && !keywords.trim().isEmpty()) {
            querys.put("keywords", keywords);
        }
        querys.put("subdistrict", String.valueOf(subdistrict));
        // base 就够用（不要 extensions=all，那是拿边界坐标 polyline，体积大很多）
        querys.put("extensions", "base");
        return get("/v3/config/district", querys);
    }

    /**
     * 统一发请求 + 解析 + 判业务状态
     *
     * 用 fkmall-common 里的 HttpUtils（阿里云示例那份，底层 httpclient），不额外引 HttpClient 依赖。
     */
    private JSONObject get(String path, Map<String, String> params) throws Exception {
        if (!isConfigured()) {
            throw new IllegalStateException("未配置高德 Key：请在 Nacos 的 amap.yml 里填写 fkmall.amap.key");
        }

        // 从 Nacos 粘贴配置时很容易带上首尾空格/Tab（实测踩到过 key 前面多一个 Tab，
        // 结果高德一直报 INVALID_USER_KEY），这里统一 trim 一下，别让空白字符坑人
        String realKey = key == null ? "" : key.trim();
        String realSecret = secret == null ? "" : secret.trim();
        if (!realKey.equals(key) || !realSecret.equals(secret)) {
            log.warn("【高德】配置里有首尾空白字符，已自动去掉（请在 Nacos 的 amap.yml 里顺手清理）");
        }

        // TreeMap：签名要求参数按 key 升序拼接
        Map<String, String> querys = new TreeMap<>(params);
        querys.put("key", realKey);
        if (!realSecret.isEmpty()) {
            querys.put("sig", sign(querys, realSecret));
        }

        long start = System.currentTimeMillis();
        HttpResponse response = HttpUtils.doGet(host, path, "GET", new HashMap<>(), querys);
        int httpStatus = response.getStatusLine().getStatusCode();
        String body = EntityUtils.toString(response.getEntity(), "UTF-8");
        long cost = System.currentTimeMillis() - start;

        // 注意：日志里只打业务参数，不打 key / sig，避免密钥进日志文件
        log.info("【高德】path={}, params={}, httpStatus={}, cost={}ms", path, params, httpStatus, cost);
        if (httpStatus != 200) {
            throw new IllegalStateException("高德接口 HTTP " + httpStatus);
        }

        JSONObject json = JSON.parseObject(body);
        if (json == null) {
            throw new IllegalStateException("高德接口返回体不是合法 JSON");
        }
        // status=1 才是成功；失败时 info 是人话，infocode 是文档里能查到的错误码
        if (!"1".equals(json.getString("status"))) {
            String info = json.getString("info");
            String infocode = json.getString("infocode");
            log.warn("【高德】业务失败 path={}, info={}, infocode={}", path, info, infocode);
            throw new IllegalStateException("高德接口返回失败：" + info + "（infocode=" + infocode + "）");
        }
        return json;
    }

    /**
     * 高德「数字签名」：sig = md5(按 key 升序拼接的参数串 + 私钥)，32 位小写
     *
     * 规则细节：拼接时不带 sig 本身；参数值用原始值，不做 URL 编码。
     */
    private String sign(Map<String, String> params, String secret) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if ("sig".equals(entry.getKey())) {
                continue;
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue()).append('&');
        }
        // 去掉末尾多余的 &
        sb.setLength(sb.length() - 1);
        String raw = sb + secret;
        return DigestUtils.md5DigestAsHex(raw.getBytes(StandardCharsets.UTF_8));
    }
}
