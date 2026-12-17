package com.fangkuai.fk.product.app;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.common.valid.AddGroup;
import com.fangkuai.common.valid.UpdateGroup;
import com.fangkuai.common.valid.UpdateStatusGroup;
import com.fangkuai.fk.product.entity.BrandEntity;
import com.fangkuai.fk.product.service.BrandService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 品牌
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 13:33:32
 */
@RestController
@RequestMapping("product/brand")
public class BrandController {
    @Autowired
    private BrandService brandService;

    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("product:brand:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = brandService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{brandId}")
    //@RequiresPermissions("product:brand:info")
    public R info(@PathVariable("brandId") Long brandId){
		BrandEntity brand = brandService.getById(brandId);

        return R.ok().put("brand", brand);
    }

    /**
     * 保存
     *
     * 【必须加 @Validated({AddGroup.class})】只写 BindingResult 是没用的：
     * 没有校验注解触发，result.hasErrors() 永远 false，等于完全没有校验。
     * 分组校验用 @Validated({分组}) 而不是 @Valid（@Valid 不支持指定分组）。
     * BindingResult 必须紧跟在被校验的参数后面，否则 Spring 会当成两个普通参数。
     */
    @RequestMapping("/save")
    //@RequiresPermissions("product:brand:save")
    public R save(@Validated({AddGroup.class}) @RequestBody BrandEntity brand, BindingResult result) {
        if (result.hasErrors()) {
            Map<String,String> map = new HashMap<>();
            result.getFieldErrors().forEach((item)->{
                    String message =item.getDefaultMessage();
                    String field = item.getField();
                    map.put(field,message);
            });
            return R.error(400,"提交的数据不合法").put("data",map);
        } else {
            brandService.save(brand);
        }
        return R.ok();
    }

    @GetMapping("/infos")
    public R info(@RequestParam("brandId") List<Long> brandId){
        List<BrandEntity> brand = brandService.listByIds(brandId);
        return R.ok().put("brand", brand);
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("product:brand:update")
    public R update(@Validated({UpdateGroup.class}) @RequestBody BrandEntity brand, BindingResult result){
        if (result.hasErrors()) {
            Map<String,String> map = new HashMap<>();
            result.getFieldErrors().forEach((item)->{
                String message =item.getDefaultMessage();
                String field = item.getField();
                map.put(field,message);
            });
            return R.error(400,"提交的数据不合法").put("data",map);
        }
		brandService.updateDetail(brand);

        return R.ok();
    }

    /**
     * 修改显示状态（后台列表里的"显示/不显示"开关）
     *
     * 这个接口单独一个路径，是因为状态校验用的分组是 UpdateStatusGroup：
     * 只校验 id + showStatus，不能复用 /update（那个分组要求 brandName、logo 都不为空）。
     * 之前这个接口没写，前端点开关会 404。
     */
    @RequestMapping("/update/status")
    //@RequiresPermissions("product:brand:update")
    public R updateStatus(@Validated({UpdateStatusGroup.class}) @RequestBody BrandEntity brand, BindingResult result){
        if (result.hasErrors()) {
            Map<String,String> map = new HashMap<>();
            result.getFieldErrors().forEach((item)->{
                String message =item.getDefaultMessage();
                String field = item.getField();
                map.put(field,message);
            });
            return R.error(400,"提交的数据不合法").put("data",map);
        }
        BrandEntity entity = new BrandEntity();
        entity.setBrandId(brand.getBrandId());
        entity.setShowStatus(brand.getShowStatus());
        brandService.updateById(entity);
        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("product:brand:delete")
    public R delete(@RequestBody Long[] brandIds){
		brandService.removeByIds(Arrays.asList(brandIds));

        return R.ok();
    }

}
