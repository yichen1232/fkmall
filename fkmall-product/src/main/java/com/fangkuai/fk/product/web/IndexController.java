package com.fangkuai.fk.product.web;


import com.fangkuai.fk.product.entity.CategoryEntity;
import com.fangkuai.fk.product.service.CategoryService;
import com.fangkuai.fk.product.vo.Catelog2Vo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;
import java.util.Map;

/**
 * 商城首页
 *
 * <p>注意这里是 @Controller 而不是 @RestController：
 * @RestController = @Controller + 每个方法默认 @ResponseBody，
 * 那样 indexPage() 返回的 "index" 会被当成响应体直接写回浏览器（页面只显示字符串 index），
 * 而不是交给 Thymeleaf 渲染 templates/index.html。
 * 返回 JSON 的方法单独加 @ResponseBody（见 getCatalogJson）。
 */
@Controller
@RequiredArgsConstructor
public class IndexController {

    private final CategoryService categoryService;


    @GetMapping({"/","/index.html"})
    public String indexPage(Model model) {
        //查出所有一级分类
        List<CategoryEntity> level1Categories = categoryService.getLevel1Categories();

        model.addAttribute("Categories", level1Categories);
        return "index";
    }

    @ResponseBody
    @GetMapping("/index/catalog.json")
    public Map<String, List<Catelog2Vo>> getCatalogJson(){

        return categoryService.getCatelogJson();
    }
}
