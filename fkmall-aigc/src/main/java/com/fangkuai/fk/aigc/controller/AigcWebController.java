package com.fangkuai.fk.aigc.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.aigc.config.AigcProperties;
import com.fangkuai.fk.aigc.service.AigcChatStreamService;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcStreamEvent;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * 方块商城 - C 端 AI 导购/客服接口（fk-vue 调用）
 *
 * <p>网关路径 /api/aigc/web/**（网关剥掉 /api 后转发到本服务的 /aigc/web/**）：
 * <ul>
 *   <li>POST /api/aigc/web/chat/stream   SSE 流式对话（带会话记忆与商品搜索工具）</li>
 *   <li>GET  /api/aigc/web/hot-questions 聊天面板的推荐问题（Nacos fkmall.aigc.hot-questions）</li>
 * </ul>
 *
 * <p>SSE 返回的是增量事件（delta/cards/done/error），不走统一的 R 包装；
 * 参数校验失败仍由 AigcExceptionControllerAdvice 转成普通 JSON（前端按 content-type 兼容）。
 *
 * @author fk
 */
@RestController
@RequestMapping("/aigc/web")
@RequiredArgsConstructor
public class AigcWebController {

    private final AigcChatStreamService aigcChatStreamService;

    private final AigcProperties aigcProperties;

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AigcStreamEvent> chatStream(@Valid @RequestBody AigcChatRequest request,
                                            HttpServletResponse response) {
        // 防止前置 nginx / 代理缓冲 SSE，并禁止缓存增量响应
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return aigcChatStreamService.chatStream(request);
    }

    @GetMapping("/hot-questions")
    public R hotQuestions() {
        return R.ok().put("data", aigcProperties.getHotQuestions());
    }

}
