package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * AIGC - 文本对话响应
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AigcChatResponse {

    /** 本次对话使用的会话 ID，前端下次请求带上它 */
    private String conversationId;

    /** 模型回答 */
    private String answer;

}
