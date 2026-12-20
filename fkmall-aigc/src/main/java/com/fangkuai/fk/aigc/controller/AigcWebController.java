package com.fangkuai.fk.aigc.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.aigc.auth.AigcUserContext;
import com.fangkuai.fk.aigc.config.AigcProperties;
import com.fangkuai.fk.aigc.service.AigcChatStreamService;
import com.fangkuai.fk.aigc.service.AigcHistoryService;
import com.fangkuai.fk.aigc.service.AigcQuotaService;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcStreamEvent;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
 *   <li>POST   /api/aigc/web/chat/stream           SSE 流式对话（游客可用，按会员/IP 限配额）</li>
 *   <li>GET    /api/aigc/web/hot-questions          推荐问题</li>
 *   <li>GET    /api/aigc/web/sessions               历史会话列表（仅登录用户）</li>
 *   <li>GET    /api/aigc/web/sessions/{id}/messages 某个会话的历史消息（仅登录用户本人）</li>
 *   <li>DELETE /api/aigc/web/sessions/{id}          删除历史会话（仅登录用户本人）</li>
 * </ul>
 *
 * <p>登录态来自商城 Spring Session（Cookie FKMSESSION，Redis 存）；游客可以对话，
 * 但不会保存历史会话记录，也看不到别人的记录。
 *
 * @author fk
 */
@RestController
@RequestMapping("/aigc/web")
@RequiredArgsConstructor
public class AigcWebController {

    private final AigcChatStreamService aigcChatStreamService;

    private final AigcProperties aigcProperties;

    private final AigcQuotaService aigcQuotaService;

    private final AigcHistoryService aigcHistoryService;

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<AigcStreamEvent> chatStream(@Valid @RequestBody AigcChatRequest request,
                                            HttpServletRequest httpRequest,
                                            HttpServletResponse response) {
        Long memberId = AigcUserContext.currentMemberId(httpRequest);
        aigcQuotaService.checkAndConsume(memberId, AigcUserContext.clientIp(httpRequest));

        // 防止前置 nginx / 代理缓冲 SSE，并禁止缓存增量响应
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return aigcChatStreamService.chatStream(request, memberId);
    }

    @GetMapping("/hot-questions")
    public R hotQuestions() {
        return R.ok().put("data", aigcProperties.getHotQuestions());
    }

    @GetMapping("/sessions")
    public R sessions(HttpServletRequest httpRequest) {
        Long memberId = requireMemberId(httpRequest);
        if (memberId == null) {
            return R.error(401, "登录后才能查看会话记录");
        }
        return R.ok().put("data", aigcHistoryService.listSessions(memberId));
    }

    @GetMapping("/sessions/{conversationId}/messages")
    public R messages(@PathVariable String conversationId, HttpServletRequest httpRequest) {
        Long memberId = requireMemberId(httpRequest);
        if (memberId == null) {
            return R.error(401, "登录后才能查看会话记录");
        }
        if (!StringUtils.hasText(conversationId)) {
            return R.error(400, "会话 ID 不能为空");
        }
        return R.ok().put("data", aigcHistoryService.listMessages(memberId, conversationId.trim()));
    }

    @DeleteMapping("/sessions/{conversationId}")
    public R deleteSession(@PathVariable String conversationId, HttpServletRequest httpRequest) {
        Long memberId = requireMemberId(httpRequest);
        if (memberId == null) {
            return R.error(401, "登录后才能删除会话记录");
        }
        if (!StringUtils.hasText(conversationId)) {
            return R.error(400, "会话 ID 不能为空");
        }
        aigcHistoryService.deleteSession(memberId, conversationId.trim());
        return R.ok("会话记录已删除");
    }

    private Long requireMemberId(HttpServletRequest request) {
        return AigcUserContext.currentMemberId(request);
    }

}
