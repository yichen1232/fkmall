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

    Flux<AigcStreamEvent> chatStream(AigcChatRequest request);

}
