package com.fangkuai.fk.product.web;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fangkuai.common.utils.PageUtils;
import com.fangkuai.common.utils.Query;
import com.fangkuai.common.utils.R;
import com.fangkuai.fk.product.entity.SpuCommentEntity;
import com.fangkuai.fk.product.service.SpuCommentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品评价的 C 端接口（详情页左列「买家评价」用）
 *
 * <p>为什么单开一个 controller，而不是给 WebItemController 加方法：
 * 审核/隐藏（show_status）、会员 IP 这些是后台口径，C 端一律只能看"审核通过"的评价。
 * 混在一起迟早有人把 showStatus 参数放出去，变成"用户也能看隐藏评价"。
 *
 * <p>路径：/product/web/comment/list?spuId=1&page=1&limit=10
 * <br>开发：Vite 把 /api/product/** 代理到 10000 并剥掉 /api
 * <br>线上：网关 product_route 做同样的事，路径完全一致。
 */
@Slf4j
@RestController
@RequestMapping("/product/web/comment")
@RequiredArgsConstructor
public class WebSpuCommentController {

    private final SpuCommentService spuCommentService;

    /**
     * 评价列表 + 汇总（好评率 / 星级分布），一次请求全给
     *
     * @param params spuId（必填）、star（可选，1~5 精确匹配）、page、limit
     */
    @GetMapping("/list")
    public R list(@RequestParam Map<String, Object> params) {
        String spuIdText = str(params.get("spuId"));
        if (!StringUtils.hasText(spuIdText)) {
            return R.error(400, "缺少 spuId");
        }
        Long spuId;
        try {
            spuId = Long.valueOf(spuIdText);
        } catch (NumberFormatException e) {
            return R.error(400, "spuId 不合法");
        }

        LambdaQueryWrapper<SpuCommentEntity> wrapper = new LambdaQueryWrapper<>();
        // 只给 C 端看审核通过的：show_status = 1
        wrapper.eq(SpuCommentEntity::getSpuId, spuId)
                .eq(SpuCommentEntity::getShowStatus, 1);

        String starText = str(params.get("star"));
        if (StringUtils.hasText(starText)) {
            try {
                wrapper.eq(SpuCommentEntity::getStar, Integer.valueOf(starText));
            } catch (NumberFormatException ignore) {
                // 星级非法就当没传，别让页面 500
            }
        }
        // 最新的在前
        wrapper.orderByDesc(SpuCommentEntity::getCreateTime)
                .orderByDesc(SpuCommentEntity::getId);

        IPage<SpuCommentEntity> page = spuCommentService.page(
                new Query<SpuCommentEntity>().getPage(params), wrapper);

        // 会员 IP 不往外给（隐私）：实体是直接序列化出去的，这里置空最省事
        for (SpuCommentEntity comment : page.getRecords()) {
            comment.setMemberIp(null);
        }

        return R.ok()
                .put("page", new PageUtils(page))
                .put("summary", summary(spuId));
    }

    /**
     * 好评率 + 星级分布
     *
     * <p>一次 group by 出全部数字，别写 5 次 count(*)。
     * 好评口径：star >= 4（和京东"好评"一致）。没评价时 goodRate 给 0，别除零。
     */
    private Map<String, Object> summary(Long spuId) {
        List<Map<String, Object>> rows = spuCommentService.listMaps(
                new QueryWrapper<SpuCommentEntity>()
                        .select("star", "count(*) as cnt")
                        .eq("spu_id", spuId)
                        .eq("show_status", 1)
                        .groupBy("star"));

        Map<String, Integer> starCounts = new LinkedHashMap<>();
        for (int star = 1; star <= 5; star++) {
            starCounts.put(String.valueOf(star), 0);
        }

        int total = 0;
        int good = 0;
        for (Map<String, Object> row : rows) {
            Object starValue = row.get("star");
            Object cntValue = row.get("cnt");
            if (!(starValue instanceof Number) || !(cntValue instanceof Number)) {
                continue;
            }
            int star = ((Number) starValue).intValue();
            int cnt = ((Number) cntValue).intValue();
            if (star >= 1 && star <= 5) {
                starCounts.put(String.valueOf(star), cnt);
            }
            total += cnt;
            if (star >= 4) {
                good += cnt;
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("goodRate", total == 0 ? 0 : Math.round(good * 100.0 / total));
        summary.put("starCounts", starCounts);
        return summary;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }
}
