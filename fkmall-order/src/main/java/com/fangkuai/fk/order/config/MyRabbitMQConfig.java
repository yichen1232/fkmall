package com.fangkuai.fk.order.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;


/**
 * @Description:
 * @Created: with IntelliJ IDEA.
 * @author: 夏沫止水
 * @createTime: 2020-07-06 18:39
 **/

@Configuration
public class MyRabbitMQConfig {

    /**
     * 未付款自动关单的延迟时间（毫秒），默认 30 分钟
     *
     * 【为什么做成可配置】原来写死 60000（1 分钟），意思是用户下单 1 分钟不付款就被取消，
     * 业务上明显不合理（电商一般是 30 分钟）。改成配置项后：
     *   生产：不写就是 1800000（30 分钟）
     *   联调想快点验证关单：启动参数加 --fkmall.order.close-delay-ms=60000 即可，不用改代码
     *
     * 注意：队列参数 x-message-ttl 是"队列级"的，改值后 **必须先把 order.delay.queue 删掉**，
     * 否则 RabbitMQ 会因为参数不一致报 PRECONDITION_FAILED（406），旧队列继续用 1 分钟的 TTL。
     * 删除方式：RabbitMQ 管理台 Queues -> order.delay.queue -> Delete，或
     *   docker exec fkmall-rabbitmq rabbitmqctl delete_queue order.delay.queue
     */
    @Value("${fkmall.order.close-delay-ms:1800000}")
    private long closeDelayMs;

    /* 容器中的Queue、Exchange、Binding 会自动创建（在RabbitMQ）不存在的情况下 */

    /**
     * 死信队列
     *
     * @return
     */@Bean
    public Queue orderDelayQueue() {
        /*
            Queue(String name,  队列名字
            boolean durable,  是否持久化
            boolean exclusive,  是否排他
            boolean autoDelete, 是否自动删除
            Map<String, Object> arguments) 属性
         */
        HashMap<String, Object> arguments = new HashMap<>();
        arguments.put("x-dead-letter-exchange", "order-event-exchange");
        arguments.put("x-dead-letter-routing-key", "order.release.order");
        arguments.put("x-message-ttl", closeDelayMs); // 未付款关单延迟（默认 30 分钟，可配）
        Queue queue = new Queue("order.delay.queue", true, false, false, arguments);

        return queue;
    }

    /**
     * 普通队列
     *
     * @return
     */
    @Bean
    public Queue orderReleaseQueue() {

        Queue queue = new Queue("order.release.order.queue", true, false, false);

        return queue;
    }

    /**
     * TopicExchange
     *
     * @return
     */
    @Bean
    public Exchange orderEventExchange() {
        /*
         *   String name,
         *   boolean durable,
         *   boolean autoDelete,
         *   Map<String, Object> arguments
         * */
        return new TopicExchange("order-event-exchange", true, false);

    }


    @Bean
    public Binding orderCreateBinding() {
        /*
         * String destination, 目的地（队列名或者交换机名字）
         * DestinationType destinationType, 目的地类型（Queue、Exhcange）
         * String exchange,
         * String routingKey,
         * Map<String, Object> arguments
         * */
        return new Binding("order.delay.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.create.order",
                null);
    }

    @Bean
    public Binding orderReleaseBinding() {

        return new Binding("order.release.order.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.release.order",
                null);
    }

    /**
     * 库存解锁队列
     *
     * 按消费方优先的原则，这个队列本应由 ware 服务声明，order 只声明下面那条 Binding。
     * 但 ware 的 MQ 配置还没写，队列不存在时 Binding 声明会 404，
     * 导致 RabbitAdmin 的整个声明过程失败 + 反复重试刷屏：
     *   NOT_FOUND - no queue 'stock.release.stock.queue' in vhost '/'
     * 所以这里先由 order 把队列声明出来。重复声明是幂等的，
     * 等 ware 以后加一份参数一致（durable=true, exclusive=false, autoDelete=false）的声明不会冲突。
     *
     * @return
     */
    @Bean
    public Queue stockReleaseStockQueue() {
        return new Queue("stock.release.stock.queue", true, false, false);
    }

    /**
     * 订单释放直接和库存释放进行绑定
     * @return
     */
    @Bean
    public Binding orderReleaseOtherBinding() {

        return new Binding("stock.release.stock.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.release.other.#",
                null);
    }


    /**
     * 商品秒杀队列
     * @return
     */
    @Bean
    public Queue orderSecKillOrrderQueue() {
        Queue queue = new Queue("order.seckill.order.queue", true, false, false);
        return queue;
    }

    @Bean
    public Binding orderSecKillOrrderQueueBinding() {
        //String destination, DestinationType destinationType, String exchange, String routingKey,
        // 			Map<String, Object> arguments
        Binding binding = new Binding(
                "order.seckill.order.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.seckill.order",
                null);

        return binding;
    }


}
