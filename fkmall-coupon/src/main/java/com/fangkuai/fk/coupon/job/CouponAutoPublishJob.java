package com.fangkuai.fk.coupon.job;

import com.fangkuai.fk.coupon.service.CouponService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 优惠券服务 - 定时任务
 *
 * <p>在 xxl-job admin（http://192.168.150.103:8888/xxl-job-admin）里新建任务：
 * <ul>
 *   <li>执行器：fkmall-coupon-executor</li>
 *   <li>JobHandler：couponAutoPublishJobHandler</li>
 *   <li>Cron：0 * * * * ?（每分钟一次，够用；券的领取窗口精确到天）</li>
 *   <li>运行模式：BEAN</li>
 * </ul>
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CouponAutoPublishJob {

    private final CouponService couponService;

    /**
     * 到领取开始时间自动发布优惠券
     *
     * <p>不加分布式锁：UPDATE 自带 publish=0 条件，多实例并发时只有第一个能改到行，
     * 其余影响行数为 0，结果是幂等的。
     */
    @XxlJob("couponAutoPublishJobHandler")
    public void autoPublish() {
        // 任务参数在 admin 任务页面的「任务参数」里填，这里能取到（本任务暂时用不到）
        String param = XxlJobHelper.getJobParam();
        try {
            int rows = couponService.autoPublish();
            // 用 XxlJobHelper.log 写才会落到调度中心「执行日志」里
            XxlJobHelper.log("自动发布完成，本次上架 {} 张券，任务参数：[{}]", rows, param);
            log.info("xxl-job 触发：自动发布优惠券，rows={}, param={}", rows, param);
        } catch (Exception e) {
            // 失败要让调度中心知道，否则页面显示成功、实际没执行
            XxlJobHelper.log(e);
            XxlJobHelper.handleFail("自动发布优惠券失败：" + e.getMessage());
        }
    }

}
