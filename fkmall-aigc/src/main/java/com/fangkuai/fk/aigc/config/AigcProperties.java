package com.fangkuai.fk.aigc.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AIGC 模块自定义配置
 *
 * <p>对应 Nacos 的 fkmall-aigc.yaml 里的 fkmall.aigc.*：
 * <pre>
 * fkmall:
 *   aigc:
 *     system-prompt: 你是方块商城的 AI 购物助手...
 *     memory-max-messages: 20
 * </pre>
 *
 * 模型 / API Key / base-url 等百炼连接配置走 Spring AI Alibaba 自带的
 * spring.ai.dashscope.*，同样放在 Nacos 的 fkmall-aigc.yaml 里。
 *
 * @author fk
 */
@Data
@Component
@ConfigurationProperties(prefix = "fkmall.aigc")
public class AigcProperties {

    /** 系统提示词：放在 Nacos 里，改人设/业务口径不用重新打包 */
    private String systemPrompt = "你是方块商城的 AI 购物助手，请用简洁、友好的中文回答用户问题。"
            + "不要编造不存在的商品、价格、订单或优惠信息。";

    /** 单个会话保留的最大消息条数（内存记忆，服务重启后清空） */
    private int memoryMaxMessages = 20;

}
