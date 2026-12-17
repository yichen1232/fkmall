package com.fangkuai.fk.order.mq;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fangkuai.fk.order.entity.MqMessageEntity;
import com.fangkuai.fk.order.enume.MqMessageStatusEnum;
import com.fangkuai.fk.order.service.MqMessageService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.UUID;

/**
 * 可靠消息发送器（消息可靠性 - 可靠抵达）
 *
 * <p>为什么不能直接 rabbitTemplate.convertAndSend(...) 就完事：
 * RabbitMQ 生产端有两处会静默丢消息，代码完全感知不到 ——
 * <ol>
 *   <li>连接/通道异常、broker 拒收：消息压根没到交换机；</li>
 *   <li>到了交换机，但 routingKey 没有匹配任何队列（topic 交换机直接丢）。</li>
 * </ol>
 * 方案是"消息落库 + 回调改状态 + 定时任务补发"：
 * <pre>
 *   save(status=0) ──▶ convertAndSend(带 CorrelationData) ──▶ ConfirmCallback ack  → status=1
 *                                                        └──▶ ReturnsCallback        → status=2
 *   定时任务：扫 status in (0,2) 且 60 秒没动的，重发；重发 3 次仍不行 → status=4 放弃
 * </pre>
 *
 * <p>注意：只有 order 模块做这件事。seckill 模块也发 MQ，但它没有业务库
 * （pom 里连 mybatis-plus 的 datasource 都没有），所以那边不做消息落库。
 *
 * @author fk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReliableMessageSender {

    /** 消息 id 的 header 名：ReturnsCallback 里靠它反查是哪条消息（回调里拿不到 CorrelationData） */
    public static final String HEADER_MESSAGE_ID = "messageId";

    /** 订单事件交换机（和 MyRabbitMQConfig 里声明的一致） */
    public static final String ORDER_EVENT_EXCHANGE = "order-event-exchange";

    /** 关单延迟消息的 routingKey → order.delay.queue（TTL 到期后死信到 order.release.order） */
    public static final String ORDER_CREATE_ORDER = "order.create.order";

    /** 订单释放 → 库存解锁：order.release.other.# 绑定到 stock.release.stock.queue */
    public static final String ORDER_RELEASE_OTHER = "order.release.other";

    private final RabbitTemplate rabbitTemplate;
    private final MqMessageService mqMessageService;
    /**
     * 落库走独立事务（原因见 MqMessageWriter 的注释）：
     * 如果和下单大事务共用一个事务，Confirm 回调会读不到这条还没提交的记录，
     * 状态永远停在"新建"，60 秒后必然重复发一次。
     */
    private final MqMessageWriter mqMessageWriter;

    /**
     * 给 RabbitTemplate 挂上生产端可靠性回调。
     *
     * <p>【为什么放在这里而不是 MyRabbitConfig】
     * 回调要写 mq_message 表，就得注入 MqMessageService；
     * 而 RabbitTemplate 这个 Bean 又是由 MyRabbitConfig 创建的。
     * 如果写在 MyRabbitConfig 里，依赖环就是
     *   MyRabbitConfig → MqMessageService → ... → RabbitTemplate → MyRabbitConfig
     * 启动直接 BeanCurrentlyInCreationException。
     * 放在本类的 @PostConstruct 里：此时 RabbitTemplate 已经创建好了，环自然不存在。
     */
    @PostConstruct
    public void registerReliabilityCallbacks() {

        /*
         * 1、ConfirmCallback：只要消息抵达 broker，ack 就是 true
         *    correlationData：发送时带上的 CorrelationData，id 就是 mq_message.message_id
         */
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (correlationData == null || correlationData.getId() == null) {
                // 没带 CorrelationData 的消息（别的工具手动发的）不归这里管
                return;
            }
            String messageId = correlationData.getId();
            if (ack) {
                markSent(messageId);
                log.debug("消息已抵达 broker：messageId={}", messageId);
            } else {
                markErrorArrived(messageId);
                log.error("消息未被 broker 接收，等定时任务补发：messageId={}, cause={}", messageId, cause);
            }
        });

        /*
         * 2、ReturnsCallback：消息到了交换机，但没有队列匹配 routingKey（mandatory=true 才回退）
         *    这个回调里拿不到 CorrelationData，所以发送时往消息头塞了 messageId（见 doSend）。
         */
        rabbitTemplate.setReturnsCallback(returned -> {
            Object headerValue = returned.getMessage().getMessageProperties()
                    .getHeader(ReliableMessageSender.HEADER_MESSAGE_ID);
            String messageId = headerValue == null ? null : headerValue.toString();

            log.error("消息投递失败（没有队列接收）：messageId={}, replyCode={}, replyText={}, exchange={}, routingKey={}",
                    messageId, returned.getReplyCode(), returned.getReplyText(),
                    returned.getExchange(), returned.getRoutingKey());

            if (messageId != null) {
                markErrorArrived(messageId);
            }
        });

        log.info("RabbitMQ 生产端可靠性回调已注册（ConfirmCallback + ReturnsCallback）");
    }

    /**
     * 【先落库，再发消息】
     *
     * @param exchange   交换机
     * @param routingKey 路由键
     * @param payload    消息体（会被 Jackson2JsonMessageConverter 序列化，并写入 __TypeId__）
     */
    public void send(String exchange, String routingKey, Object payload) {
        MqMessageEntity message = new MqMessageEntity();
        message.setMessageId(UUID.randomUUID().toString().replace("-", ""));
        message.setContent(JSON.toJSONString(payload));
        message.setToExchane(exchange);
        message.setRoutingKey(routingKey);
        // 记下全类名：定时任务重发时要按它把 JSON 还原成同一个对象，
        // 否则发出去的是 String，消费端按 OrderEntity/OrderTo 反序列化会失败
        message.setClassType(payload.getClass().getName());
        message.setMessageStatus(MqMessageStatusEnum.NEW.getCode());
        message.setTryCount(0);
        message.setCreateTime(new Date());
        message.setUpdateTime(new Date());
        // 【必须独立事务提交】见 MqMessageWriter 的注释：
        // 和业务同事务的话，Confirm 回调回来时这条记录还没提交、UPDATE 匹配 0 行，
        // 状态会永远停在"新建"并被定时任务重复补发。
        mqMessageWriter.saveNewMessage(message);

        doSend(exchange, routingKey, payload, message.getMessageId());
    }

    /**
     * 定时任务补发用：把存下来的 JSON 还原成对象再发一次
     *
     * @param message 待重发的消息记录
     * @return true 表示本次发送没有抛异常（是否真正抵达仍由 ConfirmCallback 决定）
     */
    public boolean resend(MqMessageEntity message) {
        /*
         * 【第 1 步：先累加重发次数 + 把状态复位成"新建"，再发消息】
         *
         * 两个原因，都是踩过才知道的：
         * 1) markSent() 只在 status=0（新建）时才推进到"已发送"。
         *    不把"错误抵达(2)"复位，这次重发就算成功、Confirm 也 ack 了，
         *    markSent 也会被条件挡住 -> 状态永远停在 2 -> 每 60 秒重发一次，
         *    直到 tryCount 用完被标成"已放弃"，一条投递成功的消息反而丢了。
         * 2) 计数和 update_time 必须先写。如果放到发送之后写，
         *    那么"每次都在解析这一步失败"的消息（比如 classType 写错、ClassNotFound）
         *    update_time 永远不变，定时任务每 60 秒都会把它扫出来，
         *    既不前进也不放弃 —— 静默死循环。
         * 顺手也避开了"Confirm 回调比写库还快"的窗口。
         */
        try {
            MqMessageEntity update = new MqMessageEntity();
            update.setMessageId(message.getMessageId());
            update.setMessageStatus(MqMessageStatusEnum.NEW.getCode());
            update.setTryCount((message.getTryCount() == null ? 0 : message.getTryCount()) + 1);
            update.setUpdateTime(new Date());
            mqMessageService.updateById(update);
        } catch (Exception e) {
            log.error("消息重发前更新状态失败，本轮跳过：messageId={}", message.getMessageId(), e);
            return false;
        }

        // 【第 2 步：把落库的 JSON 还原成原对象再发】
        // 不能直接发 content 字符串：消费端按 OrderEntity/OrderTo 反序列化，
        // 发 String 会得到 __TypeId__=java.lang.String，消费端直接抛类型转换异常。
        try {
            Class<?> clazz = Class.forName(message.getClassType());
            Object payload = JSON.parseObject(message.getContent(), clazz);
            doSend(message.getToExchane(), message.getRoutingKey(), payload, message.getMessageId());
            return true;
        } catch (Exception e) {
            log.error("消息重发失败：messageId={}, exchange={}, routingKey={}, classType={}",
                    message.getMessageId(), message.getToExchane(), message.getRoutingKey(),
                    message.getClassType(), e);
            return false;
        }
    }

    /** 真正调 RabbitTemplate：带上 CorrelationData（供 Confirm）和 messageId 头（供 Returns） */
    private void doSend(String exchange, String routingKey, Object payload, String messageId) {
        rabbitTemplate.convertAndSend(exchange, routingKey, payload,
                msg -> {
                    msg.getMessageProperties().setHeader(HEADER_MESSAGE_ID, messageId);
                    return msg;
                },
                new CorrelationData(messageId));
        log.info("消息已发出：messageId={}, exchange={}, routingKey={}, 落库内容={}",
                messageId, exchange, routingKey, payload.getClass().getSimpleName());
    }

    /**
     * 把消息状态推进到"已发送"。
     *
     * <p>【为什么要带 messageStatus = 0 这个条件】
     * 消息路由不到队列时，RabbitMQ 会<b>先</b>触发 ReturnsCallback（status→2），
     * <b>再</b>触发 ConfirmCallback（ack=true，因为 broker 确实收到了）。
     * 如果这里无脑 UPDATE status=1，就会把刚才标记好的"错误抵达"覆盖成"已发送"，
     * 定时任务再也不会重发这条消息 —— 旧实现就有这个坑。
     * 加条件后：只有还停留在"新建"的才推进，已经被标成"错误抵达"的不动。
     */
    public void markSent(String messageId) {
        mqMessageService.update(new LambdaUpdateWrapper<MqMessageEntity>()
                .eq(MqMessageEntity::getMessageId, messageId)
                .eq(MqMessageEntity::getMessageStatus, MqMessageStatusEnum.NEW.getCode())
                .set(MqMessageEntity::getMessageStatus, MqMessageStatusEnum.SENT.getCode())
                .set(MqMessageEntity::getUpdateTime, new Date()));
    }

    /** 投递失败（broker 拒收 / 没路由到队列）：标记成"错误抵达"，交给定时任务重发 */
    public void markErrorArrived(String messageId) {
        mqMessageService.update(new LambdaUpdateWrapper<MqMessageEntity>()
                .eq(MqMessageEntity::getMessageId, messageId)
                .set(MqMessageEntity::getMessageStatus, MqMessageStatusEnum.ERROR_ARRIVED.getCode())
                .set(MqMessageEntity::getUpdateTime, new Date()));
    }
}
