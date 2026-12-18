package com.fangkuai.fk.seckill.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.seckill.service.SeckillService;
import com.fangkuai.fk.seckill.to.SeckillSkuRedisTo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * 秒杀服务 - 页面/接口入口
 *
 * <p>【为什么是 @Controller 而不是 @RestController】
 * 这个类里两种返回类型混着：
 *   - {@code /currentSeckillSkus}、{@code /sku/seckill/{skuId}} 返回 JSON（R），走 Ajax/Feign，加 {@code @ResponseBody}；
 *   - {@code /kill} 是【浏览器整页跳转】过来的（商品详情页 item.html 里
 *     {@code location.href = "https://seckill.fkmall.work/kill?..."}），必须返回
 *     success 视图，页面要显示订单号并自动跳支付。
 * 如果整个类用 {@code @RestController}，/kill 返回的 "success" 会被当成 JSON 字符串直接吐给浏览器，
 * 用户点"立即抢购"后看到的就是一个裸字符串/裸 JSON，templates/success.html 变成死文件。
 *
 * @author fk
 */
@Controller
@RequiredArgsConstructor
public class SeckillController {

    private final SeckillService seckillService;

    /**
     * 当前时间可以参与秒杀的商品信息（首页秒杀楼层用）
     *
     * <p>两个路径都接：
     * <ul>
     *   <li>{@code /getCurrentSeckillSkus} —— 首页 Ajax、网关注释都用它；</li>
     *   <li>{@code /currentSeckillSkus} —— 本项目之前用的名字，保留兼容，避免已有调用方 404。</li>
     * </ul>
     */
    @ResponseBody
    @GetMapping({"/getCurrentSeckillSkus", "/currentSeckillSkus"})
    public R getCurrentSeckillSkus() {
        List<SeckillSkuRedisTo> vos = seckillService.currentSeckillSkus();
        return R.ok().setData(vos);
    }

    /**
     * 根据 skuId 查询商品是否参加秒杀活动（商品详情页用）
     */
    @ResponseBody
    @GetMapping("/sku/seckill/{skuId}")
    public R getSkuSeckillInfo(@PathVariable("skuId") Long skuId) {
        SeckillSkuRedisTo to = seckillService.getSkuSeckillInfo(skuId);
        return R.ok().setData(to);
    }

    /**
     * 商品进行秒杀（秒杀开始）—— 浏览器整页跳转，返回视图
     *
     * <p>killId 是 "场次id_skuId" 拼出来的字符串（例如 3_15），
     * 所以必须用 {@code @RequestParam} 收、类型是 String；
     * 写成 {@code @PathVariable("killId") Long} 会抛 "Missing URI template variable"
     * （路径里根本没有 {killId} 占位符），而且 Long 和字符串也永远不相等。
     *
     * <p>成功：把 orderSn 交给 success.html，页面显示订单号并 10 秒后自动跳支付；
     * 失败：同样回 success 视图，模板里 orderSn 为 null 的分支会显示"秒杀失败"。
     *
     * @param killId 场次id_skuId
     * @param key    秒杀商品的随机码（防提前构造请求）
     * @param num    购买数量
     */
    @GetMapping("/kill")
    public String seckill(@RequestParam("killId") String killId,
                          @RequestParam("key") String key,
                          @RequestParam("num") Integer num,
                          Model model) {
        String orderSn = seckillService.kill(killId, key, num);
        // orderSn 为 null 时不要放进 model，success.html 用 ${orderSn == null} 判断秒杀失败
        if (orderSn != null) {
            model.addAttribute("orderSn", orderSn);
        }
        return "success";
    }
}
