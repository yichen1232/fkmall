package com.fangkuai.fk.aigc.service;

import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcStreamEvent;
import reactor.core.publisher.Flux;

/**
 * AIGC - C 端智能导购/客服 流式对话服务接口
 *
 * @author fk
 */
public interface AigcChatStreamService {

    /**
     * C 端 SSE 流式对话，返回 delta / cards / done / error 事件流
     *
     * @param memberId 当前登录会员 id；游客为 null（游客不保存历史会话记录）
     */
    Flux<AigcStreamEvent> chatStream(AigcChatRequest request, Long memberId);

}
