package com.fangkuai.fk.aigc.controller;

import com.fangkuai.common.utils.R;
import com.fangkuai.fk.aigc.service.AigcChatService;
import com.fangkuai.fk.aigc.service.AigcImageService;
import com.fangkuai.fk.aigc.vo.AigcChatRequest;
import com.fangkuai.fk.aigc.vo.AigcChatResponse;
import com.fangkuai.fk.aigc.vo.AigcImageRequest;
import com.fangkuai.fk.aigc.vo.AigcImageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 方块商城 - AIGC 接口
 *
 * <p>统一走网关 /api/aigc/**（网关剥掉 /api 前缀）：
 * <ul>
 *   <li>GET  /api/aigc/ping            健康检查 / 查看当前模型配置</li>
 *   <li>POST /api/aigc/chat            文本对话（带会话记忆）</li>
 *   <li>POST /api/aigc/image           文生图</li>
 *   <li>DELETE /api/aigc/chat/{id}     清除某个会话的记忆</li>
 * </ul>
 *
 * <p>返回格式沿用商城的 R（code=0 成功），不要用若依的 AjaxResult。
 *
 * @author fk
 */
@RestController
@RequestMapping("/aigc")
@RequiredArgsConstructor
public class AigcController {

    private final AigcChatService aigcChatService;

    private final AigcImageService aigcImageService;

    @Value("${spring.ai.dashscope.chat.options.model:qwen-plus}")
    private String chatModelName;

    @Value("${spring.ai.dashscope.image.options.model:wanx-v1}")
    private String imageModelName;

    /** 冒烟测试：不调用百炼接口，只确认服务注册、配置加载正常 */
    @GetMapping("/ping")
    public R ping() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", "fkmall-aigc");
        data.put("chatModel", chatModelName);
        data.put("imageModel", imageModelName);
        return R.ok().put("data", data);
    }

    /** 文本对话：不传 conversationId 时自动新建会话，响应里会把会话 ID 带回 */
    @PostMapping("/chat")
    public R chat(@Valid @RequestBody AigcChatRequest request) {
        AigcChatResponse response = aigcChatService.chat(request);
        return R.ok().put("data", response);
    }

    /** 文生图：同步等待百炼异步任务出结果，耗时较长，必要时在网关/前端做更长超时 */
    @PostMapping("/image")
    public R image(@Valid @RequestBody AigcImageRequest request) {
        AigcImageResponse response = aigcImageService.generate(request);
        return R.ok().put("data", response);
    }

    /** 清除某个会话的记忆 */
    @DeleteMapping("/chat/{conversationId}")
    public R clearChat(@PathVariable String conversationId) {
        aigcChatService.clearConversation(conversationId);
        return R.ok("会话已清除");
    }

}
