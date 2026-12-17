package com.fangkuai.fk.thirdparty;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.CannedAccessControlList;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 一次性工具：把资料 pics 里的图片批量传到 OSS。
 *
 * 故意不叫 XxxTests：Maven Surefire 默认只跑 Test* / *Test / *Tests / *TestCase 命名的类，
 * 这样以后 `mvn test` 不会顺手把这 12MB 图片又传一遍；但在 IDEA 里照样能对这个 @Test 点绿色三角运行。
 *
 * 三个设计考虑：
 *  1) 源码里不写 AccessKey —— 运行时从 Nacos 的 oss.yml 读，配置只维护一处；
 *  2) 不硬编码文件名 —— 读 fk_pms.sql，从它引用的图片地址反推每个本地文件该传成什么对象名，
 *     这样传完只要把 SQL 里的 bucket 名换掉，品牌 logo + 商品图就全都能显示；
 *  3) 不依赖 Spring 上下文 —— 纯 JUnit，不用起 gateway / third-party 服务。
 *
 * 用法：IDEA 里打开本文件，点 uploadPics() 左边的绿色三角。
 *
 * @author fk
 */
class OssPicsUploadTool {

    /** 资料里的图片目录：运行时用 -Dpics.dir=... 指定，不传则用当前目录下的 pics */
    private static final String PICS_DIR = System.getProperty("pics.dir", "pics");

    /** 商品数据 SQL，里面有它引用的图片地址 */
    private static final String SQL_FILE =
            "C:\\Users\\dyh\\Desktop\\work\\javaweb\\fangkuai\\fk\\fk_pms.sql";

    /** Nacos：oss.yml 所在的地址 / 命名空间 */
    private static final String NACOS_ADDR = "192.168.150.103:8848";
    private static final String NACOS_NAMESPACE = "4380e303-f736-4fe8-99e9-b5e842506888";
    private static final String NACOS_DATA_ID = "oss.yml";
    private static final String NACOS_GROUP = "DEFAULT_GROUP";

    /**
     * 想让图片能被浏览器直接打开（品牌 logo 必须），把这里改成 true 跑一次。
     * 默认 false：不擅自改你 bucket 的权限。
     * 之前测过某个 bucket 返回 403 AccessDenied，就是因为它不是公共读。
     */
    private static final boolean SET_BUCKET_PUBLIC_READ = false;

    /** SQL 没引用到的本地图片放到这个前缀下 */
    private static final String UNREFERENCED_PREFIX = "pics/";

    private static final Pattern CFG_PATTERN =
            Pattern.compile("(?m)^\\s*(access-key|secret-key|endpoint|bucket)\\s*:\\s*(\\S+)\\s*$");

    private static final Pattern IMG_URL_PATTERN =
            Pattern.compile("https?://[^/\\s'\"(),]+/([^\\s'\"(),]+\\.(?:jpg|jpeg|png|gif))",
                    Pattern.CASE_INSENSITIVE);

    @Test
    void uploadPics() throws Exception {
        Map<String, String> cfg = loadNacosConfig();
        String endpoint = cfg.get("endpoint");
        String bucket = cfg.get("bucket");
        System.out.println("Nacos 配置: endpoint=" + endpoint + ", bucket=" + bucket);
        if (endpoint == null || bucket == null || cfg.get("access-key") == null || cfg.get("secret-key") == null) {
            System.out.println("!! Nacos 的 " + NACOS_DATA_ID + " 里缺少 endpoint / bucket / access-key / secret-key，先补全再跑");
            return;
        }

        // 1) 从 SQL 反推：本地文件名(小写) -> 该传成的 OSS 对象名
        Map<String, String> keyByFileName = buildKeyMapFromSql();
        System.out.println("从 " + Paths.get(SQL_FILE).getFileName() + " 解析出 " + keyByFileName.size() + " 个被引用的图片对象名");

        File[] files = new File(PICS_DIR).listFiles();
        if (files == null) {
            System.out.println("!! 图片目录不存在: " + PICS_DIR);
            return;
        }

        // 2) 先报出来哪些被 SQL 引用但本地没有，避免传完才发现缺图
        Set<String> localNames = new LinkedHashSet<>();
        for (File f : files) {
            if (f.isFile()) {
                localNames.add(f.getName().toLowerCase());
            }
        }
        List<String> missing = new ArrayList<>();
        for (String name : keyByFileName.keySet()) {
            if (!localNames.contains(name)) {
                missing.add(name);
            }
        }
        if (!missing.isEmpty()) {
            System.out.println("!! 以下被 SQL 引用、但本地 pics 里没有对应文件：");
            missing.forEach(n -> System.out.println("     " + n));
        }

        // 3) 上传
        OSS oss = new OSSClientBuilder().build(endpoint, cfg.get("access-key"), cfg.get("secret-key"));
        int ok = 0;
        try {
            if (!oss.doesBucketExist(bucket)) {
                System.out.println("!! bucket 不存在: " + bucket + "，先去阿里云控制台建一个（区域要和 endpoint 对应）");
                return;
            }
            if (SET_BUCKET_PUBLIC_READ) {
                oss.setBucketAcl(bucket, CannedAccessControlList.PublicRead);
                System.out.println("已把 bucket ACL 设为公共读");
            }

            for (File f : files) {
                if (!f.isFile()) {
                    continue;
                }
                String key = keyByFileName.get(f.getName().toLowerCase());
                if (key == null) {
                    key = UNREFERENCED_PREFIX + f.getName();
                }
                oss.putObject(bucket, key, f);
                ok++;
                System.out.println("  [" + ok + "] " + f.getName() + "  ->  " + key);
            }
        } finally {
            oss.shutdown();
        }

        System.out.println("共上传 " + ok + " 个文件");
        System.out.println("浏览器打开下面这个地址验证（能出图说明对象和 ACL 都没问题）：");
        System.out.println("  https://" + bucket + "." + endpoint + "/" + keyByFileName.values().iterator().next());
        System.out.println("最后一步：把 SQL 里的 fkmall-hello 全替换成 " + bucket);
    }

    /** 读 SQL，把所有图片地址转成 "本地文件名(小写) -> 对象名" */
    private Map<String, String> buildKeyMapFromSql() throws Exception {
        String sql = new String(Files.readAllBytes(Paths.get(SQL_FILE)), StandardCharsets.UTF_8);
        Map<String, String> map = new LinkedHashMap<>();
        Matcher m = IMG_URL_PATTERN.matcher(sql);
        while (m.find()) {
            // group(1) 是主机名之后的路径，例：2019-11-26/099f297e-xxxx_28f296629cca865e.jpg
            String key = m.group(1);
            String base = key.substring(key.lastIndexOf('/') + 1);
            // 去掉直传时加上的 uuid_ 前缀，剩下的就是本地文件名
            int idx = base.lastIndexOf('_');
            String localName = (idx >= 0 ? base.substring(idx + 1) : base).toLowerCase();
            map.putIfAbsent(localName, key);
        }
        return map;
    }

    /** 从 Nacos 拉 oss.yml 并解析出几个扁平属性 */
    private Map<String, String> loadNacosConfig() throws Exception {
        String url = "http://" + NACOS_ADDR + "/nacos/v1/cs/configs?dataId=" + NACOS_DATA_ID
                + "&group=" + NACOS_GROUP + "&tenant=" + NACOS_NAMESPACE;
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        Map<String, String> cfg = new LinkedHashMap<>();
        Matcher m = CFG_PATTERN.matcher(sb);
        while (m.find()) {
            cfg.put(m.group(1), m.group(2));
        }
        return cfg;
    }
}