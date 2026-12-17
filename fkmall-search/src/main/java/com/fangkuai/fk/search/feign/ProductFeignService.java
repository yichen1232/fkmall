package com.fangkuai.fk.search.feign;

import com.fangkuai.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 检索服务 -> 商品服务
 *
 * <p>目前只用到「按 attrId 查属性名」这一个接口，给检索页的面包屑用
 * （页面传过来的是 attrs=1_5寸:8寸，只有 id 没有名字）。
 *
 * <p>商品服务那边对应的是 AttrController：
 * {@code @RequestMapping("product/attr")} + {@code @RequestMapping("/info/{attrId}")}
 * 返回 {@code R.ok().put("attr", attrRespVo)}，所以取值时要指定 key = "attr"。
 *
 * @author fk
 */
@FeignClient("fkmall-product")
public interface ProductFeignService {

    /**
     * 查询属性详情
     *
     * @param attrId 属性 id
     * @return R，其中 data.attr 是 AttrRespVo
     */
    @GetMapping("/product/attr/info/{attrId}")
    R attrInfo(@PathVariable("attrId") Long attrId);

}
