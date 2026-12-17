package com.fangkuai.fk.search.controller;

import com.fangkuai.fk.search.service.MallSearchService;
import com.fangkuai.fk.search.vo.SearchParam;
import com.fangkuai.fk.search.vo.SearchResult;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class SearchController {

    private final MallSearchService mallSearchService;

    @GetMapping("/list.html")
    public String listPage(SearchParam param, Model model, HttpServletRequest request) {

        // 原始查询串：面包屑「取消某一个筛选」时，要靠它拼出跳回的地址
        param.set_queryString(request.getQueryString());

        SearchResult result = mallSearchService.search(param);
        model.addAttribute("result", result);

        return "list";
    }
}
