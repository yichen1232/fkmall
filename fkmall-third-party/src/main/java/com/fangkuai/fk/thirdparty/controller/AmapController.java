package com.fangkuai.fk.thirdparty.controller;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.fangkuai.common.exception.BizCodeEnume;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.thirdparty.component.AmapComponent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 第三方服务 - 高德地图接口
 *
 * 网关路由（fkmall-gateway 里已有的 third_party_route）：
 *   浏览器/后台  /api/thirdparty/amap/**  ->  剥掉 /api/thirdparty  ->  本服务的 /amap/**
 * 所以对外的完整地址是 http://localhost:88/api/thirdparty/amap/regeo?lng=...&lat=...
 *
 * 直接访问本服务（服务间调用/本地调试）：http://localhost:30000/amap/regeo?lng=...&lat=...
 *
 * 返回统一是 R：成功 code=0 + data，失败 code=BizCodeEnume.UNKNOW_EXCEPTION + msg，
 * msg 里会带上高德的 info/infocode（比如 INVALID_USER_KEY 代表 key 没配或没开通「Web服务」）。
 *
 * 每个接口都同时返回「整理好的字段」和「高德原始 JSON（raw）」：
 * 字段方便前端直接用，raw 方便排查问题/以后要周边 POI 时不用改后端。
 *
 * @author fk
 */
@Slf4j
@RestController
@RequestMapping("/amap")
@RequiredArgsConstructor
public class AmapController {

    private final AmapComponent amapComponent;

    /**
     * 逆地理编码：经纬度 -> 省市区 + 详细地址
     *
     * 典型用途：用户在地图上点选收货地址（前端高德 JS 选点 -> 拿 lng/lat -> 调本接口回填省市区）
     *
     * 参数：lng 经度、lat 纬度（注意经度在前）、extensions=base|all（all 会带周边 POI）
     */
    @GetMapping("/regeo")
    public R regeo(@RequestParam("lng") String lng,
                   @RequestParam("lat") String lat,
                   @RequestParam(value = "extensions", required = false, defaultValue = "base") String extensions) {

        try {
            JSONObject json = amapComponent.regeo(lng + "," + lat, "all".equalsIgnoreCase(extensions));
            JSONObject regeocode = json.getJSONObject("regeocode");

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("lng", lng);
            data.put("lat", lat);
            if (regeocode != null) {
                data.put("formattedAddress", text(regeocode.getString("formatted_address")));
                JSONObject component = regeocode.getJSONObject("addressComponent");
                if (component != null) {
                    data.put("province", text(component.getString("province")));
                    data.put("city", text(component.getString("city")));
                    data.put("district", text(component.getString("district")));
                    data.put("township", text(component.getString("township")));
                    data.put("adcode", text(component.getString("adcode")));
                    data.put("citycode", text(component.getString("citycode")));
                    data.put("country", text(component.getString("country")));
                }
                data.put("raw", regeocode);
            }
            return R.ok().put("data", data);
        } catch (Exception e) {
            return fail("逆地理编码", e);
        }
    }

    /**
     * 地理编码：地址 -> 经纬度
     *
     * 典型用途：用户手填的收货地址 -> 坐标 -> 再算配送距离
     * 返回里的 level 字段能看出匹配精度（省/市/区/道路/门牌号），门牌号级别的可信度最高。
     */
    @GetMapping("/geo")
    public R geo(@RequestParam("address") String address,
                 @RequestParam(value = "city", required = false) String city) {

        try {
            JSONObject json = amapComponent.geo(address, city);
            JSONArray geocodes = json.getJSONArray("geocodes");

            List<Map<String, Object>> list = new ArrayList<>();
            if (geocodes != null) {
                for (int i = 0; i < geocodes.size(); i++) {
                    JSONObject item = geocodes.getJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("formattedAddress", text(item.getString("formatted_address")));
                    row.put("province", text(item.getString("province")));
                    row.put("city", text(item.getString("city")));
                    row.put("district", text(item.getString("district")));
                    row.put("adcode", text(item.getString("adcode")));
                    row.put("level", text(item.getString("level")));
                    // location 是 "经度,纬度" 字符串，顺手拆开，前端不用再 split
                    String location = text(item.getString("location"));
                    if (location != null && location.contains(",")) {
                        String[] parts = location.split(",");
                        row.put("lng", parts[0]);
                        row.put("lat", parts[1]);
                    }
                    list.add(row);
                }
            }
            return R.ok().put("data", list);
        } catch (Exception e) {
            return fail("地理编码", e);
        }
    }

    /**
     * IP 定位：IP -> 省市区（城市级，精度到不了街道）
     *
     * 典型用途：首页「当前城市」推荐、未登录时估算配送范围。
     * 注意：结果只适合兜底，用户手选的地址优先级永远更高。
     */
    @GetMapping("/ip")
    public R ip(@RequestParam(value = "ip", required = false) String ip) {

        try {
            JSONObject json = amapComponent.ip(ip);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("province", text(json.getString("province")));
            data.put("city", text(json.getString("city")));
            data.put("adcode", text(json.getString("adcode")));
            // rectangle 是该城市的经纬度范围，可以做粗略的「是否同城」判断
            data.put("rectangle", text(json.getString("rectangle")));
            data.put("raw", json);
            return R.ok().put("data", data);
        } catch (Exception e) {
            return fail("IP 定位", e);
        }
    }

    /**
     * 距离测量：两个坐标之间的距离，用来估算配送距离/运费
     *
     * 参数：originLng/originLat 起点（一般填仓库或门店），destLng/destLat 终点（收货地址）
     * type：1 驾车导航距离（默认）/ 0 直线距离 / 3 步行距离
     * 返回：distance 单位米、duration 单位秒（type=1、3 才有 duration）
     */
    @GetMapping("/distance")
    public R distance(@RequestParam("originLng") String originLng,
                      @RequestParam("originLat") String originLat,
                      @RequestParam("destLng") String destLng,
                      @RequestParam("destLat") String destLat,
                      @RequestParam(value = "type", required = false, defaultValue = "1") String type) {

        try {
            JSONObject json = amapComponent.distance(originLng + "," + originLat, destLng + "," + destLat, type);
            JSONArray results = json.getJSONArray("results");
            JSONObject first = results == null || results.isEmpty() ? null : results.getJSONObject(0);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("type", type);
            if (first != null) {
                data.put("distance", first.get("distance"));
                data.put("duration", first.get("duration"));
                String meter = first.getString("distance");
                if (meter != null && !meter.trim().isEmpty()) {
                    // 顺手给一个「公里」值，前端展示不用再换算
                    data.put("distanceKm", Math.round(Double.parseDouble(meter) / 100.0) / 10.0);
                }
            }
            data.put("raw", json);
            return R.ok().put("data", data);
        } catch (Exception e) {
            return fail("距离测量", e);
        }
    }

    /**
     * 行政区划：省 / 市 / 区 三级联动
     *
     * 用法：
     *   /amap/district                                -> 全国省列表（keywords 默认「中国」）
     *   /amap/district?keywords=江苏省&subdistrict=2    -> 江苏省的市，以及每个市下的区（一次到位，少一次请求）
     *   /amap/district?keywords=110105&subdistrict=0   -> 只要这一级（拿 adcode / 中心点）
     *
     * 返回 data 是数组，每项 { name, adcode, level, center, children? }，
     * children 最多再套三层（国 -> 省 -> 市 -> 区），够仓库地址用。
     */
    @GetMapping("/district")
    public R district(@RequestParam(value = "keywords", required = false) String keywords,
                      @RequestParam(value = "subdistrict", required = false, defaultValue = "1") int subdistrict) {
        try {
            String kw = (keywords == null || keywords.trim().isEmpty()) ? "中国" : keywords.trim();
            JSONObject json = amapComponent.district(kw, subdistrict);
            JSONArray districts = json.getJSONArray("districts");
            if (districts == null || districts.isEmpty()) {
                return R.ok().put("data", new ArrayList<>());
            }
            JSONObject root = districts.getJSONObject(0);
            return R.ok()
                    .put("name", text(root.getString("name")))
                    .put("level", text(root.getString("level")))
                    .put("adcode", text(root.getString("adcode")))
                    .put("data", normalize(root, 3));
        } catch (Exception e) {
            return fail("行政区划查询", e);
        }
    }

    /** 高德的 districts 是嵌套结构，这里统一成前端好用的 { name, adcode, level, center, children } */
    private List<Map<String, Object>> normalize(JSONObject node, int depth) {
        List<Map<String, Object>> result = new ArrayList<>();
        JSONArray children = node.getJSONArray("districts");
        if (children == null) {
            return result;
        }
        for (int i = 0; i < children.size(); i++) {
            JSONObject item = children.getJSONObject(i);
            if (item == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", text(item.getString("name")));
            row.put("adcode", text(item.getString("adcode")));
            row.put("level", text(item.getString("level")));
            row.put("center", text(item.getString("center")));
            if (depth > 0) {
                List<Map<String, Object>> kids = normalize(item, depth - 1);
                if (!kids.isEmpty()) {
                    row.put("children", kids);
                }
            }
            result.add(row);
        }
        return result;
    }

    /** 高德对缺失字段返回空数组 [] 而不是 null，这里统一转成 null，前端判断简单些 */
    private String text(String value) {
        if (value == null || value.isEmpty() || "[]".equals(value)) {
            return null;
        }
        return value;
    }

    /** 统一失败返回：配置缺失/高德业务失败都走这里，msg 直接给前端看 */
    private R fail(String action, Exception e) {
        String msg = e.getMessage();
        log.warn("【高德】{}失败：{}", action, msg);
        if (!amapComponent.isConfigured()) {
            return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(),
                    "高德 Key 未配置：请在 Nacos 的 amap.yml 里填写 fkmall.amap.key");
        }
        return R.error(BizCodeEnume.UNKNOW_EXCEPTION.getCode(), "高德" + action + "失败：" + msg);
    }
}
