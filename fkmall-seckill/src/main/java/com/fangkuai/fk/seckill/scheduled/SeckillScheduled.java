package com.fangkuai.fk.seckill.scheduled;

import com.fangkuai.fk.seckill.service.SeckillService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

/**
 * 秒杀服务 - 定时任务
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillScheduled {

    private final SeckillService seckillService;
    private final RedissonClient redissonClient;

    private final String uppload_lock = "seckill:upload:lock";

    /**
     * 预热最近 3 天的秒杀场次

     */
    @XxlJob("seckillSkuUploadJobHandler")
    public void uploadSeckillSkuLatest3Days() {
        // 任务参数：在 admin 任务页面的「任务参数」里填，这里能取到（本任务暂时用不到）
        String param = XxlJobHelper.getJobParam();
        // 【重要】日志一定要用 XxlJobHelper.log 写，才会落到调度中心「执行日志」里；
        XxlJobHelper.log("开始预热最近 3 天的秒杀场次，任务参数：[{}]", param);
        log.info("xxl-job 触发：预热最近 3 天的秒杀场次，参数=[{}]", param);

        // 分布式锁：多台秒杀服务同时到点，只让一台去预热。
        // 原来 lock(10, SECONDS) 是「租期 10 秒」的锁，预热几十个 sku（每个还要远程调商品服务）
        // 很容易超过 10 秒，锁提前失效、另一台又进来重复写；
        // 而且不 finally 解锁，一旦逻辑中途抛异常只能等租期到。
        // 这里改成 tryLock + finally 手工解锁：没抢到就跳过本次（admin 上显示成功，避免堆积）。
        RLock lock = redissonClient.getLock(uppload_lock);
        boolean getLock = lock.tryLock();
        if (!getLock) {
            XxlJobHelper.log("其它实例正在预热，本次跳过");
            log.info("其它实例正在预热秒杀场次，本次跳过");
            return;
        }
        try {
            seckillService.uploadSeckillSkuLatest3Days();
            XxlJobHelper.log("秒杀场次预热完成");
            log.info("秒杀场次预热完成");
        } catch (Exception e) {
            // 失败要让调度中心知道，否则页面上显示成功、实际没预热
            XxlJobHelper.log(e);
            XxlJobHelper.handleFail("秒杀场次预热失败：" + e.getMessage());
        } finally {
            // 只解自己持有的锁，避免误删别人的
            if (lock.isLocked() && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

}
