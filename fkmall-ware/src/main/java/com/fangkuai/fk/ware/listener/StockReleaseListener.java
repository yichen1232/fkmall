package com.fangkuai.fk.ware.listener;

import com.fangkuai.common.to.OrderTo;
import com.fangkuai.common.to.mq.StockLockedTo;
import com.fangkuai.fk.ware.service.WareSkuService;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;

/**
 * @Description:
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-07-07 00:20
 **/

@Slf4j
@RabbitListener(queues = "stock.release.stock.queue")
@Service
public class StockReleaseListener {

    @Autowired
    private WareSkuService wareSkuService;

    /**
     * 1、库存自动解锁
     *  下订单成功，库存锁定成功，接下来的业务调用失败，导致订单回滚。之前锁定的库存就要自动解锁
     *
     *  2、订单失败
     *      库存锁定失败
     *
     *   只要解锁库存的消息失败，一定要告诉服务解锁失败
     */
    @RabbitHandler
    public void handleStockLockedRelease(StockLockedTo to, Message message, Channel channel) throws IOException {
        log.info("******收到解锁库存的信息******");

        /*
         * 【防止死循环刷日志】
         * 下面的 catch 是 basicReject(requeue=true) —— 消息立刻回队、立刻再投给同一个消费者。
         * 一旦失败原因是"持续性的"（比如订单服务宕了、订单行被手工删了导致远程查询一直报错），
         * 这条消息就会无限重投：日志被刷爆、CPU 空转，而且库存永远解不开。
         * 这里用 RabbitMQ 自带的 redelivered 标记做上限：第一次失败仍然重试一次（容忍瞬时抖动），
         * 重投过来还失败就 ack 掉并告警，把"卡住的消息"变成"一条运维告警"。
         * 真实项目里更稳的做法是配死信队列 + 重试次数、以及人工补偿任务。
         */
        if (message.getMessageProperties().getRedelivered()) {
            log.error("解锁库存消息重投后仍失败，放弃本次并 ack 避免死循环。消息体={}", to);
            channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
            return;
        }

        try {
            //解锁库存
            wareSkuService.unlockStock(to);
            // 手动删除消息
            channel.basicAck(message.getMessageProperties().getDeliveryTag(),false);
        } catch (Exception e) {
            log.warn("解锁库存失败，将重投一次：{}", e.getMessage());
            // 解锁失败 将消息重新放回队列，让别人消费
            channel.basicReject(message.getMessageProperties().getDeliveryTag(),true);
        }
    }

    @RabbitHandler
    public void handleOrderCloseRelease(OrderTo orderTo, Message message, Channel channel) throws IOException {

        log.info("******收到订单关闭，准备解锁库存的信息******");

        // 同上：重投过一次就不再无限重试
        if (message.getMessageProperties().getRedelivered()) {
            log.error("订单关闭解锁消息重投后仍失败，放弃本次并 ack 避免死循环。订单={}", orderTo);
            channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
            return;
        }

        try {
            wareSkuService.unlockStock(orderTo);
            // 手动删除消息
            channel.basicAck(message.getMessageProperties().getDeliveryTag(),false);
        } catch (Exception e) {
            log.warn("订单关闭解锁库存失败，将重投一次：{}", e.getMessage());
            // 解锁失败 将消息重新放回队列，让别人消费
            channel.basicReject(message.getMessageProperties().getDeliveryTag(),true);
        }
    }


}
