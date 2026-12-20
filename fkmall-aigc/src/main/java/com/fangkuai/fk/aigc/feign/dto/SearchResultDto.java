package com.fangkuai.fk.aigc.feign.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * 检索服务返回体（对应 com.fangkuai.fk.search.vo.SearchResult）
 *
 * <p>fkmall-search 的 GET /search/web/list 直接返回 SearchResult，
 * 不是商城统一的 R 包装。这里只取商品列表和总数。
 *
 * @author fk
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SearchResultDto {

    private List<SkuProductDto> product;

    private Integer pageNum;

    private Long total;

    private Integer totalPages;

}
