package com.fangkuai.fk.aigc.feign;

import com.fangkuai.fk.aigc.feign.dto.SearchResultDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 检索服务 Feign 客户端
 *
 * <p>服务名 fkmall-search 已注册到 Nacos；路径与 C 端搜索页一致：
 * GET /search/web/list?keyword=xxx&pageNum=1
 *
 * @author fk
 */
@FeignClient(name = "fkmall-search", path = "/search/web")
public interface SearchFeignClient {

    /**
     * 商品检索
     *
     * @param keyword 搜索关键词
     * @param pageNum 页码（AI 导购只取第 1 页）
     * @param sort    排序（暂时不传，使用检索服务默认排序）
     */
    @GetMapping("/list")
    SearchResultDto search(@RequestParam("keyword") String keyword,
                           @RequestParam(value = "pageNum", required = false) Integer pageNum,
                           @RequestParam(value = "sort", required = false) String sort);

}
