package com.fangkuai.fk.aigc.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * AIGC 模块自定义配置
 *
 * <p>对应 Nacos 的 fkmall-aigc.yaml 里的 fkmall.aigc.*：
 * <pre>
 * fkmall:
 *   aigc:
 *     system-prompt: 你是方块商城的 C 端 AI 导购与客服助手...
 *     hot-questions:
 *       - 最近有什么值得买的？
 *       - 帮我找一款送长辈的礼物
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

    /**
     * C 端导购/客服的系统提示词。
     * 业务话术以 Nacos 的 fkmall.aigc.system-prompt 为准（Nacos 文件：fkmall-aigc.yaml）；
     * 这里只保留一个简短兜底，不要在代码里写死业务规则。
     */
    private String systemPrompt = "你是方块商城的 AI 导购与客服助手，请用简洁、友好的中文回答用户问题。";

    /** 单个会话保留的最大消息条数（登录用户存 Redis，重启不丢；游客存进程内存） */
    private int memoryMaxMessages = 20;

    /** AI 对话配额（按用户/游客 IP 固定窗口计数，Redis 实现） */
    private Quota quota = new Quota();

    @Data
    public static class Quota {

        private boolean enabled = true;

        /** 登录用户：每分钟最多提问几次 */
        private int memberPerMinute = 20;

        /** 登录用户：每天最多提问几次 */
        private int memberPerDay = 300;

        /** 游客（按 IP）：每分钟最多提问几次 */
        private int guestPerMinute = 10;

        /** 游客（按 IP）：每天最多提问几次 */
        private int guestPerDay = 100;

    }

    /** C 端聊天面板的推荐问题 */
    private List<String> hotQuestions = new ArrayList<>(List.of(
            "帮我推荐一款适合送长辈的礼物",
            "有什么性价比高的手机推荐？",
            "最近有什么优惠活动？",
            "怎么申请退换货？"
    ));

}
