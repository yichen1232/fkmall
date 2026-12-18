package com.fangkuai.fk.gateway.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 把 fk-vue 的打包产物（fk-vue/dist）直接挂到网关根路径上 ——「老地址」由前端接管
 *
 * 为什么需要它：
 *   Thymeleaf 页面已经迁移到 Vue，各模块的 templates/*.html 也删了，但老链路还是
 *   nginx → 网关 → 对应微服务去渲染页面（网关里那些 Host=fkmall.work / auth.fkmall.work
 *   的路由），微服务找不到模板就是 500（Whitelabel Error Page）。
 *   现在由网关自己把 dist 吐出去，浏览器访问 https://fkmall.work/、https://item.fkmall.work/3.html、
 *   https://auth.fkmall.work/login.html 全都是这个 SPA，路由再由 vue-router 按老地址匹配。
 *
 * 只做三件事，别的都不碰：
 *   1) GET/HEAD 才处理（POST 比如支付宝异步通知 /payed/notify 原样放行）；
 *   2) /api、/static、/error 前缀一律放行，继续走原来的网关路由，签名/会话/联调全部不变；
 *   3) dist 里有这个文件就返回文件；没有就当 SPA 路由回 index.html（*.html 和 /paySuccess 这类）。
 *
 * dist 目录：默认在启动目录附近自动找（fk-vue/dist、../fk-vue/dist、../../fk-vue/dist），
 * 也可以用 fkmall.web.dist-dir 或环境变量显式指定。找不到 index.html 时本过滤器整体不生效，
 * 网关行为跟没加这个类一样（老路由照旧），所以不会因为忘记 npm run build 而把网关搞挂。
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class SpaWebFilter implements WebFilter {

    /** 这些前缀不归前端管，直接放行给网关路由 */
    private static final String[] PASS_PREFIXES = {"/api", "/static", "/error", "/actuator"};

    /** 老页面老资源用得到的后缀（Windows 上 Files.probeContentType 经常返回 null，所以自己列表） */
    private static final Map<String, MediaType> CONTENT_TYPES = new LinkedHashMap<>();

    static {
        CONTENT_TYPES.put("html", MediaType.TEXT_HTML);
        CONTENT_TYPES.put("js", MediaType.parseMediaType("text/javascript;charset=UTF-8"));
        CONTENT_TYPES.put("mjs", MediaType.parseMediaType("text/javascript;charset=UTF-8"));
        CONTENT_TYPES.put("css", MediaType.parseMediaType("text/css;charset=UTF-8"));
        CONTENT_TYPES.put("json", MediaType.APPLICATION_JSON);
        CONTENT_TYPES.put("map", MediaType.APPLICATION_JSON);
        CONTENT_TYPES.put("svg", MediaType.parseMediaType("image/svg+xml"));
        CONTENT_TYPES.put("png", MediaType.IMAGE_PNG);
        CONTENT_TYPES.put("jpg", MediaType.IMAGE_JPEG);
        CONTENT_TYPES.put("jpeg", MediaType.IMAGE_JPEG);
        CONTENT_TYPES.put("gif", MediaType.IMAGE_GIF);
        CONTENT_TYPES.put("ico", MediaType.parseMediaType("image/x-icon"));
        CONTENT_TYPES.put("webp", MediaType.parseMediaType("image/webp"));
        CONTENT_TYPES.put("woff", MediaType.parseMediaType("font/woff"));
        CONTENT_TYPES.put("woff2", MediaType.parseMediaType("font/woff2"));
        CONTENT_TYPES.put("ttf", MediaType.parseMediaType("font/ttf"));
        CONTENT_TYPES.put("txt", MediaType.TEXT_PLAIN);
    }

    private final Path distDir;
    private final Path indexHtml;
    /** dist 里没有 index.html（没 build 或路径配错）时为 false，整个过滤器退化成「什么都不做」 */
    private final boolean enabled;

    public SpaWebFilter(@Value("${fkmall.web.dist-dir:}") String configuredDistDir) {
        Path dir = configuredDistDir != null && !configuredDistDir.trim().isEmpty()
                ? Paths.get(configuredDistDir.trim()).toAbsolutePath().normalize()
                : detectDistDir();
        this.distDir = dir;
        this.indexHtml = dir.resolve("index.html");
        this.enabled = Files.isRegularFile(indexHtml);
        if (enabled) {
            log.info("SPA 静态托管已启用：{}（/api、/static 之外的前端请求由网关直接返回 dist）", distDir);
        } else {
            log.warn("没找到 {}，SPA 静态托管不生效：前端页面请求仍按原路由转给各微服务（先 npm run build 即可）", indexHtml);
        }
    }

    /** 启动目录附近常见位置自动找 fk-vue/dist（从 IDE 跑通常 cwd 是 fkmall-gateway） */
    private static Path detectDistDir() {
        Path cwd = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        String[] candidates = {"fk-vue/dist", "../fk-vue/dist", "../../fk-vue/dist"};
        for (String candidate : candidates) {
            Path path = cwd.resolve(candidate).normalize();
            if (Files.isRegularFile(path.resolve("index.html"))) {
                return path;
            }
        }
        // 一个都没找到时给个最可能的位置，构造器里会打 warn
        return cwd.resolve("../../fk-vue/dist").normalize();
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }

        HttpMethod method = exchange.getRequest().getMethod();
        if (!HttpMethod.GET.equals(method) && !HttpMethod.HEAD.equals(method)) {
            return chain.filter(exchange);
        }

        String rawPath = exchange.getRequest().getURI().getRawPath();
        if (rawPath == null || rawPath.isEmpty()) {
            rawPath = "/";
        }
        for (String prefix : PASS_PREFIXES) {
            if (rawPath.equals(prefix) || rawPath.startsWith(prefix + "/")) {
                return chain.filter(exchange);
            }
        }

        Path file = resolveFile(rawPath);
        if (file == null) {
            // 带扩展名但 dist 里没有（比如 /index/catalog.json 这类老接口）→ 交给后面的路由
            return chain.filter(exchange);
        }

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(contentType(file));
        try {
            response.getHeaders().setContentLength(Files.size(file));
        } catch (Exception ignored) {
            // 拿不到大小就让 Netty 自己分块
        }
        // 带 hash 的资源可以长缓存；index.html 必须每次回源，否则改了前端刷新不到
        boolean isIndex = file.getFileName().toString().equals("index.html");
        response.getHeaders().setCacheControl(isIndex ? "no-cache" : "max-age=31536000, immutable");

        if (HttpMethod.HEAD.equals(method)) {
            return response.setComplete();
        }
        return response.writeWith(DataBufferUtils.read(file, response.bufferFactory(), 8192));
    }

    /**
     * 把 URL 映射到 dist 里的文件
     *
     * /assets/index-xxx.js、/img/home/x.jpg 这类 → 真文件
     * /、/list.html、/memberOrder.html、/3.html、/paySuccess 这类 → index.html（交给 vue-router）
     * 其它不存在的带扩展名路径 → null（放行）
     */
    private Path resolveFile(String rawPath) {
        String relative = rawPath.startsWith("/") ? rawPath.substring(1) : rawPath;
        if (relative.isEmpty()) {
            return indexHtml;
        }
        // 防目录穿越：dist 之外的一律不认
        Path candidate = distDir.resolve(relative).normalize();
        if (!candidate.startsWith(distDir)) {
            return null;
        }
        if (Files.isRegularFile(candidate)) {
            return candidate;
        }
        // 没有扩展名的（/seckill、/toTrade、/paySuccess）→ SPA 路由
        if (!relative.contains(".")) {
            return indexHtml;
        }
        // 老地址都是 *.html 结尾的（/index.html、/cart.html、/3.html）
        if (relative.endsWith(".html")) {
            return indexHtml;
        }
        return null;
    }

    private MediaType contentType(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            MediaType type = CONTENT_TYPES.get(name.substring(dot + 1).toLowerCase());
            if (type != null) {
                return type;
            }
        }
        try {
            String probed = Files.probeContentType(file);
            if (probed != null) {
                return MediaType.parseMediaType(probed);
            }
        } catch (Exception ignored) {
            // fallthrough
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
