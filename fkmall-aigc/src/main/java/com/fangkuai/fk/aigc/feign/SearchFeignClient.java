package com.fangkuai.fk.aigc.feign;

import com.fangkuai.fk.aigc.feign.dto.SearchResultDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "fkmall-search", path = "/search/web")
public interface SearchFeignClient {


    @GetMapping("/list")
    SearchResultDto search(@RequestParam("keyword") String keyword,
                           @RequestParam(value = "pageNum", required = false) Integer pageNum,
                           @RequestParam(value = "sort", required = false) String sort);

}
