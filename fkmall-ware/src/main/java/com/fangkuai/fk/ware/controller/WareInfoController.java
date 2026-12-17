package com.fangkuai.fk.ware.controller;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.fangkuai.fk.ware.entity.WareInfoEntity;
import com.fangkuai.fk.ware.service.WareInfoService;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.R;



/**
 * 仓库信息
 *
 * @author fk
 * @email fk@fangkuai.com
 * @date 2026-09-24 16:03:46
 */
@RestController
@RequestMapping("ware/wareinfo")
public class WareInfoController {
    @Autowired
    private WareInfoService wareInfoService;

    @GetMapping("/fare")
    public R getFare(@RequestParam Long addrId){
        /*
         * 返回 FareVo{address, fare}，和 order 的 WmsFeignService#getFare 对齐。
         * 原来直接 setData(BigDecimal)，order 那边用
         *   fare.getData(new TypeReference<FareVo>() {})
         * 解析，结构对不上会拿到 null，接着 buildOrder 里 fareVo.getFare() 就 NPE。
         */
        return R.ok().setData(wareInfoService.getFare(addrId));
    }



    /**
     * 列表
     */
    @RequestMapping("/list")
    //@RequiresPermissions("ware:wareinfo:list")
    public R list(@RequestParam Map<String, Object> params){
        PageUtils page = wareInfoService.queryPage(params);

        return R.ok().put("page", page);
    }


    /**
     * 信息
     */
    @RequestMapping("/info/{id}")
    //@RequiresPermissions("ware:wareinfo:info")
    public R info(@PathVariable("id") Long id){
		WareInfoEntity wareInfo = wareInfoService.getById(id);

        return R.ok().put("wareInfo", wareInfo);
    }

    /**
     * 保存
     */
    @RequestMapping("/save")
    //@RequiresPermissions("ware:wareinfo:save")
    public R save(@RequestBody WareInfoEntity wareInfo){
		wareInfoService.save(wareInfo);

        return R.ok();
    }

    /**
     * 修改
     */
    @RequestMapping("/update")
    //@RequiresPermissions("ware:wareinfo:update")
    public R update(@RequestBody WareInfoEntity wareInfo){
		wareInfoService.updateById(wareInfo);

        return R.ok();
    }

    /**
     * 删除
     */
    @RequestMapping("/delete")
    //@RequiresPermissions("ware:wareinfo:delete")
    public R delete(@RequestBody Long[] ids){
		wareInfoService.removeByIds(Arrays.asList(ids));

        return R.ok();
    }

}
