package com.fangkuai.fk.order.mq;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fangkuai.fk.order.entity.MqMessageEntity;
import com.fangkuai.fk.order.enume.MqMessageStatusEnum;
import com.fangkuai.fk.order.service.MqMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

/**
 * 可靠消息的"兜底补发"定时任务（消息可靠性方案的最后一块）
 *
 * <p>负责扫描两类消息并重发：
 * <ul>
 *   <li>{@code status = 0 新建}：落库了但一直没等到 ConfirmCallback（连接断了 / 发送时抛异常）；</li>
 *   <li>{@code status = 2 错误抵达}：到了交换机但没路由到队列。</li>
 * </ul>
 * 重发 3 次还不行就置为 {@code status = 4 已放弃}，打 error 日志等人工处理 ——
 * 无限重发会把日志和 RabbitMQ 一起拖死，反而更难查。
 *
 * <p>【为什么要有"60 秒没动过"这个条件】
 * 正常消息落库后 几十毫秒内 Confirm 回调就会把它改成"已发送"，
 * 立刻扫是扫不到的；只有真的卡住的才会被这里捞出来。
 *
 * <p>前置：启动类上必须有 {@code @EnableScheduling}，否则这个 @Scheduled 不会触发
 * （而且是静默的，日志里什么都看不到，很容易以为"任务没生效"）。
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageResendScheduler {

    /** 同一笔消息最多重发几次 */
    private static final int MAX_TRY = 3;

    /** 落库后多久还没确认才认为需要补发（毫秒） */
    private static final long STALE_MS = 60_000L;

    /** 每轮最多处理多少条，避免一次扫出太多把数据库/RabbitMQ 打满 */
    private static final int BATCH_SIZE = 100;

    private final MqMessageService mqMessageService;
    private final ReliableMessageSender reliableMessageSender;

    /**
     * 固定间隔 60 秒跑一轮（fixedDelay：上一轮跑完再等 60 秒，不会叠加）
     *
     * <p>initialDelay 给 30 秒：让服务先把 Nacos/RabbitMQ 连接建好，
     * 否则刚启动就补发很容易连不上、白白消耗重发次数。
     */
    @Scheduled(initialDelay = 30_000L, fixedDelay = 60_000L)
    public void resendUnconfirmedMessages() {
        Date staleBefore = new Date(System.currentTimeMillis() - STALE_MS);

        List<MqMessageEntity> messages;
        try {
            messages = mqMessageService.list(new LambdaQueryWrapper<MqMessageEntity>()
                    .in(MqMessageEntity::getMessageStatus,
                            MqMessageStatusEnum.NEW.getCode(),
                            MqMessageStatusEnum.ERROR_ARRIVED.getCode())
                    .lt(MqMessageEntity::getUpdateTime, staleBefore)
                    .orderByAsc(MqMessageEntity::getCreateTime)
                    .last("limit " + BATCH_SIZE));
        } catch (Exception e) {
            // 比如 mq_message 表还没加 try_count 列，会在这一步报 Unknown column
            log.error("扫描待补发消息失败，请检查 mq_message 表结构（try_count 列是否存在）", e);
            return;
        }

        if (messages == null || messages.isEmpty()) {
            return;
        }
        log.info("可靠消息补发：本轮扫到 {} 条待确认/投递失败的消息", messages.size());

        for (MqMessageEntity message : messages) {
            int tryCount = message.getTryCount() == null ? 0 : message.getTryCount();

            if (tryCount >= MAX_TRY) {
                // 已经重发够了还是不行：停止重试，留痕给人看
                mqMessageService.update(new LambdaUpdateWrapper<MqMessageEntity>()
                        .eq(MqMessageEntity::getMessageId, message.getMessageId())
                        .set(MqMessageEntity::getMessageStatus, MqMessageStatusEnum.DISCARDED.getCode())
                        .set(MqMessageEntity::getUpdateTime, new Date()));
                log.error("消息重发 {} 次仍未成功，已放弃（需要人工补发）：messageId={}, exchange={}, routingKey={}",
                        tryCount, message.getMessageId(), message.getToExchane(), message.getRoutingKey());
                continue;
            }

            log.warn("发现未确认消息，准备第 {} 次重发：messageId={}, status={}, routingKey={}",
                    tryCount + 1, message.getMessageId(), message.getMessageStatus(), message.getRoutingKey());
            reliableMessageSender.resend(message);
        }
    }
}
