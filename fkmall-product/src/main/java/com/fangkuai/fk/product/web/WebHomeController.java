package com.fangkuai.fk.product.web;

import com.fangkuai.fk.product.entity.CategoryEntity;
import com.fangkuai.fk.product.service.CategoryService;
import com.fangkuai.fk.product.vo.Catelog2Vo;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 首页分类的 C 端 BFF 接口（Vue 版首页 / 分类页用）
 *
 * 前端 api/home.ts 早就已经在调这两个地址了：
 *   GET /product/web/index/categories -> 一级分类（[{catId,name}]）
 *   GET /product/web/index/catalog    -> 二/三级分类树（{"一级id":[{id,name,catalog3List:[...]}]}）
 * 网关 product_route 会把 /api/product/** 的 /api 前缀剥掉再转发到这里，
 * 所以后端 @RequestMapping 写 /product/web/index，浏览器访问 /api/product/web/index/**。
 *
 * 直接复用 CategoryService 已有的方法（都带 @Cacheable 缓存），不要在这里重新查全表：
 *   - getLevel1Categories()：一级分类，按 sort 升序、catId 兜底
 *   - getCatelogJson()：二三级树，返回结构与老接口 /index/catalog.json 完全一致，
 *     前端降级时拿到的形状不变。
 *
 * 鉴权：免登录（Anonymous 可直接访问，网关不拦 /api/product/**）。
 */
@RestController
@RequestMapping("/product/web/index")
@RequiredArgsConstructor
public class WebHomeController {

    private final CategoryService categoryService;

    /** 一级分类：前端顶部分类菜单用 */
    @GetMapping("/categories")
    public List<CategoryEntity> categories() {
        return categoryService.getLevel1Categories();
    }

    /** 二/三级分类树：前端首页左侧分类、分类页用 */
    @GetMapping("/catalog")
    public Map<String, List<Catelog2Vo>> catalog() {
        return categoryService.getCatelogJson();
    }
}
