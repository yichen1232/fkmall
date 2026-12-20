package com.fangkuai.fk.aigc.service;

import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcChatResponse;

/**
 * AIGC - 文本对话服务接口
 *
 * @author fk
 */
public interface AigcChatService {


    AigcChatResponse chat(AigcChatRequest request);


    void clearConversation(String conversationId);

}
