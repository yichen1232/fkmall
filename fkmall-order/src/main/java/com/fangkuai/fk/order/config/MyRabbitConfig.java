package com.fangkuai.fk.order.config;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * RabbitTemplate 定制：只负责"模板 + JSON 序列化器"，不掺业务。
 *
 * <p>生产端可靠性回调（ConfirmCallback / ReturnsCallback）放在
 * {@code mq/ReliableMessageSender} 里注册，原因很实际：
 * 如果这里注入 MqMessageService/ReliableMessageSender 去写库，就形成
 * <pre>
 *   MyRabbitConfig ──需要──▶ ReliableMessageSender ──需要──▶ RabbitTemplate ──需要──▶ MyRabbitConfig
 * </pre>
 * 的循环依赖，Spring 直接抛 BeanCurrentlyInCreationException 起不来。
 * 让 sender 在 @PostConstruct 里给已经创建好的 RabbitTemplate 挂回调，环就断了。
 *
 * 【与旧版的差异】旧版用 spring-rabbit 2.x，本项目 Boot 3.3.5 是 3.x：
 *   - setConfirmCallback(ConfirmCallback) 还在，签名没变；
 *   - setReturnCallback(...) 已经被删掉，换成了 setReturnsCallback(ReturnsCallback)，
 *     参数从「6 个参数的回调」变成「一个 ReturnedMessage 对象」。
 *   这两个回调都只有在 yml 里打开下面三项之后才会被触发：
 *     spring.rabbitmq.publisher-confirm-type: correlated
 *     spring.rabbitmq.publisher-returns: true
 *     spring.rabbitmq.template.mandatory: true
 *   没打开时它们只是"挂上去不生效"，不会报错，容易以为配好了。
 *
 * @author fk
 */
@Configuration
public class MyRabbitConfig {

    @Primary
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate rabbitTemplate = new RabbitTemplate(connectionFactory);
        rabbitTemplate.setMessageConverter(messageConverter());
        return rabbitTemplate;
    }

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
