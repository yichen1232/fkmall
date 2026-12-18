package com.fangkuai.fk.search.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.search.service.MallSearchService;
import com.fangkuai.fk.search.service.SearchSuggestService;
import com.fangkuai.fk.search.vo.SearchParam;
import com.fangkuai.fk.search.vo.SearchResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 搜索页的 JSON 接口（Vue 版用）
 *
 * 和老的 SearchController.listPage 是同一份逻辑：
 *   都调 mallSearchService.search(param)，只是这里直接返回 SearchResult 对象，
 *   不再塞 model 交给 Thymeleaf 渲染 list.html。
 *
 * 路径 /search/web/list：
 *   开发：Vite 把 /api/search/** 代理到 12000 并剥掉 /api -> /search/web/list
 *   线上：网关的 search_api_route（Path=/api/search/**，RewritePath 剥 /api）同样转到 12000，
 *        所以开发/线上最终路径一致，前端不用改一行。
 *        （另有一条 search_host_route 走 Host=search.fkmall.work，那是老 Thymeleaf 页面用的）
 *
 * ===== C 端搜索框的联想/热词（新增，和上面的检索页共用同一个前缀）=====
 *   GET  /search/web/suggest?keyword=手&limit=10   输入框下拉联想
 *   GET  /search/web/hotwords?limit=6              搜索框下面那一排热词
 *   POST /search/web/suggest/rebuild               重建词库（运维/开发用）
 *
 * 三个都不需要登录态：游客也要能联想。数据全在 Redis，见 SearchSuggestConstant 的结构说明。
 */
@RestController
@RequestMapping("/search/web")
@RequiredArgsConstructor
public class WebSearchController {

    private final MallSearchService mallSearchService;

    private final SearchSuggestService searchSuggestService;

    /**
     * 检索
     *
     * <p>顺手把真实搜索词记进 Redis（热榜 + 前缀桶），
     * 所以用户搜过的词下次也能被联想出来 —— recordKeyword 内部吞异常，不影响检索。
     */
    @GetMapping("/list")
    public SearchResult list(SearchParam param, HttpServletRequest request) {
        // 原始查询串：只有「属性面包屑」需要它来拼"去掉某个筛选值后的地址"
        param.set_queryString(request.getQueryString());
        // 记录搜索词（失败不影响检索）
        searchSuggestService.recordKeyword(param.getKeyword());
        return mallSearchService.search(param);
    }

    /**
     * 搜索联想（搜索框输入时的下拉）
     *
     * <p>GET /search/web/suggest?keyword=手&limit=10
     * <br>返回 {@code { code:0, list:["手","手套","手机",...] }}，按权重倒序。
     *
     * <p>约定：
     * <ul>
     *   <li>keyword 为空/超长 -> 返回空 list（<b>不报错</b>，前端每次输入都会调，报错会闪提示）</li>
     *   <li>limit 会被夹到 1~20，默认 10</li>
     *   <li>Redis 里没数据也返回空 list，前端自己决定要不要隐藏面板</li>
     * </ul>
     * 前端调用建议：防抖 300ms + 中文输入法 composition 期间不发请求 + 用请求序号丢弃过期响应。
     */
    @GetMapping("/suggest")
    public R suggest(@RequestParam(value = "keyword", required = false) String keyword,
                     @RequestParam(value = "limit", required = false) Integer limit) {
        return R.ok().put("list", searchSuggestService.suggest(keyword, limit));
    }

    /**
     * 热词（搜索框下面那一排）
     *
     * <p>GET /search/web/hotwords?limit=6 -> {@code { code:0, list:["纸尿裤",...] }}
     * <br>数据是真实搜索词 ZSet 的 TopN；词库还没热起来时返回内置兜底词（不会空）。
     */
    @GetMapping("/hotwords")
    public R hotWords(@RequestParam(value = "limit", required = false) Integer limit) {
        return R.ok().put("list", searchSuggestService.hotWords(limit));
    }

    /**
     * 重建联想词库（运维 / 开发用）
     *
     * <p>POST /search/web/suggest/rebuild -> {@code { code:0, count:186 }}
     * <br>数据来源：内置词表 + ES 的品牌名/分类名 + 历史真实搜索词。
     * <br>幂等，可以随时调；首次启动如果 Redis 里没有词库会自动跑一次（见 warmUp）。
     *
     * <p>！线上要么加管理员校验、要么别暴露这个路径 —— 它会把 Redis 里的桶整体重建一遍。
     */
    @PostMapping("/suggest/rebuild")
    public R rebuild() {
        return R.ok().put("count", searchSuggestService.rebuild());
    }
}
