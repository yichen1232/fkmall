package com.fangkuai.fk.seckill.controller;

import com.fangkuai.common.constant.AuthServerConstant;
import com.fangkuai.common.utils.R;
import com.fangkuai.common.vo.MemberResponseVo;
import com.fangkuai.fk.seckill.interceptor.LoginUserInterceptor;
import com.fangkuai.fk.seckill.service.SeckillService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 秒杀相关的 JSON 接口（Vue 版用）
 *
 * 只补两件事，其余复用老接口：
 *   1) 抢购：老的 `/kill` 是 @Controller，返回 success.html 整页，Vue 拿不到结构化结果；
 *      这里包一层 JSON，返回订单号或失败原因。
 *   2) 手动预热：秒杀数据平时靠 XXL-Job 的 seckillSkuUploadJobHandler 写进 Redis，
 *      开发时不想开调度中心，就调一下 /warm 直接跑同一段 upload 逻辑。
 *      线上仍然走 XXL-Job，这个接口只是运维/联调入口。
 *
 * 注意登录态：老的 LoginUserInterceptor 只拦 `/kill` 这一个精确路径，
 * 所以 `/seckill/web/kill` 不会被它拦。这里自己从 session 取会员，
 * 取到之后手动塞进 LoginUserInterceptor.loginUser（seckillService.kill 就是从这个 ThreadLocal 读用户的），
 * 用完立刻 remove —— 和拦截器的做法保持一致，避免线程复用串数据。
 */
@Slf4j
@RestController
@RequestMapping("/seckill/web")
@RequiredArgsConstructor
public class WebSeckillController {

    private final SeckillService seckillService;

    /**
     * 秒杀抢购
     *
     * @param killId 场次id_skuId（就是 Redis 里 seckill:skus 这个 hash 的 field）
     * @param key    商品随机码（SeckillSkuRedisTo.randomCode，防提前构造请求）
     * @param num    购买数量，不能超过限购
     */
    @PostMapping("/kill")
    public R kill(@RequestParam("killId") String killId,
                  @RequestParam("key") String key,
                  @RequestParam(value = "num", defaultValue = "1") Integer num,
                  HttpSession session) {

        MemberResponseVo member = session == null
                ? null
                : (MemberResponseVo) session.getAttribute(AuthServerConstant.LOGIN_USER);
        if (member == null) {
            return R.error(401, "请先登录再抢购");
        }

        LoginUserInterceptor.loginUser.set(member);
        try {
            String orderSn = seckillService.kill(killId, key, num);
            if (orderSn == null) {
                /*
                 * kill() 的约定是"任何失败都返回 null"，不抛异常、也不区分原因
                 * （未预热 / 不在场次 / 随机码不对 / 超限购 / 已抢过 / 库存不足）。
                 * 所以这里只能给一个合并提示；要精确原因得改 service（业务代码），本轮不动。
                 */
                return R.error(400, "抢购失败：可能已售罄、已抢过、不在场次或校验失败");
            }
            return R.ok().put("orderSn", orderSn);
        } catch (Exception e) {
            log.error("秒杀抢购异常 killId={}, num={}", killId, num, e);
            return R.error(500, "抢购异常：" + e.getMessage());
        } finally {
            LoginUserInterceptor.loginUser.remove();
        }
    }

    /**
     * 秒杀场次列表（秒杀页顶部那排 tab：20:00 进行中 / 22:00 即将开抢 / 00:00 即将开抢 …）
     *
     * <p>GET /seckill/web/sessions?days=2
     * <pre>
     * { "code":0, "serverTime":1700000000000,
     *   "sessions":[ { "sessionId":7, "startTime":..., "endTime":..., "label":"20:00",
     *                  "state":"RUNNING", "skus":[ {skuId, seckillPrice, randomCode, skuInfo:{...}} ] } ] }
     * </pre>
     *
     * <p>免登录。Redis 没预热时 sessions 是空数组，前端显示"手动预热"。
     * <p>！{@code serverTime} 是给前端算倒计时用的基准 —— 客户端时钟经常不准，别用 Date.now() 当唯一依据。
     * <p>！只读 Redis，不查库不查 ES，可以放心被高频调用（但建议前端整页只拉一次）。
     */
    @GetMapping("/sessions")
    public R sessions(@RequestParam(value = "days", defaultValue = "2") Integer days) {
        int window = days == null || days < 1 ? 2 : days;
        return R.ok()
                .put("serverTime", System.currentTimeMillis())
                .put("sessions", seckillService.listSessionGroups(window));
    }

    /**
     * 手动预热秒杀数据（等价于 XXL-Job 的 seckillSkuUploadJobHandler）
     *
     * 写入：seckill:sessions:<start>_<end>（List）、seckill:skus（Hash）、
     *       seckill:stock:<randomCode>（Redisson 信号量）
     */
    @PostMapping("/warm")
    public R warm() {
        try {
            seckillService.uploadSeckillSkuLatest3Days();
            return R.ok();
        } catch (Exception e) {
            log.error("秒杀数据预热失败", e);
            return R.error(500, "预热失败：" + e.getMessage());
        }
    }
}
