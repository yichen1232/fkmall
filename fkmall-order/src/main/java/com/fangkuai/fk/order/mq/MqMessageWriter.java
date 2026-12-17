package com.fangkuai.fk.order.mq;

import com.fangkuai.fk.order.entity.MqMessageEntity;
import com.fangkuai.fk.order.service.MqMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * mq_message 的写库动作，单独起事务（REQUIRES_NEW）
 *
 * <p>【为什么不直接在 ReliableMessageSender 里 mqMessageService.save()】
 * 因为 {@code send()} 几乎都是在业务大事务里被调用的：
 * <pre>
 *   OrderServiceImpl.submitOrder  @Transactional
 *       ├── 保存订单 / 订单项 / 锁库存 ...
 *       └── reliableMessageSender.send(...)
 *               └── mqMessageService.save(message)   ← 和业务同一个事务
 * </pre>
 * 这样这行 INSERT 要等整个下单提交之后才对别的连接可见。
 * 而 ConfirmCallback 是 AMQP 线程上的另一个连接，往往在几十毫秒内就回来了
 * （那时下单事务还没提交）→ markSent 的 UPDATE 找不到这条记录、匹配 0 行
 * → 状态永远停在"新建(0)" → 60 秒后被定时任务当成"没发出去"再发一遍。
 *
 * <p>所以落库这一步必须用独立事务，发消息之前就把记录提交掉，
 * Confirm 回调才能正常把它改成"已发送"。
 *
 * <p>【代价】如果下单事务最后回滚了，这条消息记录会留下来（状态=已发送，不再重发），
 * 成为一条"孤儿消息"。这是可接受的：
 * <ul>
 *   <li>order.create.order → OrderCloseListener → closeOrder() 里 getById 查不到订单，
 *       只打一条 warn 就返回；</li>
 *   <li>order.release.other → StockReleaseListener → unlockStock(OrderTo) 里
 *       getTaskByOrderSn 查不到库存工作单，同样直接返回（见 WareSkuServiceImpl 的判空）。</li>
 * </ul>
 * 两个消费端都已经是空安全的，所以不会因为孤儿消息报错。
 *
 * @author fk
 */
@Component
@RequiredArgsConstructor
public class MqMessageWriter {

    private final MqMessageService mqMessageService;

    /**
     * 用独立事务写入"新建"的消息记录
     *
     * @param message 已经填好 messageId/content/classType 等字段的实体
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void saveNewMessage(MqMessageEntity message) {
        mqMessageService.save(message);
    }
}
