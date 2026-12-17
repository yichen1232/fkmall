package com.ruoyi.web.controller.system;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.system.service.IMallStatService;

/**
 * 首页平台统计（用户数量 / 商家数量 + 趋势柱状图）
 *
 * <p>只有管理员能看：商家看自己的经营数据，平台侧的用户数、商家数属于平台信息，不给商家透传。
 *
 * <p>数据源说明见 {@code MallStatMapper}：会员表在 fk_ums，商家是 sys_dept 下有 merchant 角色的账号。
 */
@RestController
@RequestMapping("/mall/stat")
public class MallStatController {

    @Autowired
    private IMallStatService mallStatService;

    /**
     * GET /mall/stat/overview?range=7d
     *
     * @param range today / 7d / month / lastMonth / year / lastYear
     */
    @PreAuthorize("@ss.hasRole('admin')")
    @GetMapping("/overview")
    public AjaxResult overview(@RequestParam(value = "range", required = false, defaultValue = "today") String range) {
        Map<String, Object> data = mallStatService.overview(range);
        return AjaxResult.success(data);
    }
}
