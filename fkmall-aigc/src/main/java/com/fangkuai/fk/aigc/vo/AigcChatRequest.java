package com.fangkuai.fk.aigc.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AIGC - 文本对话请求
 *
 * <p>POST /aigc/chat
 *
 * @author fk
 */
@Data
public class AigcChatRequest {

    /** 用户本次提问 */
    @NotBlank(message = "问题不能为空")
    @Size(max = 4000, message = "问题长度不能超过 4000 字")
    private String message;

    /**
     * 会话 ID（可选）：
     * 不传则服务端新建一个会话，生成 UUID 并通过返回体带回；
     * 前端保存这个 ID，后续同一轮对话继续传它，就能带上历史上下文。
     */
    private String conversationId;

}
