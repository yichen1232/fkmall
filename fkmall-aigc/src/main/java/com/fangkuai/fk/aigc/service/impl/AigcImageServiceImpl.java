package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.service.AigcImageService;
import com.fangkuai.fk.aigc.vo.AigcImageRequest;
import com.fangkuai.fk.aigc.vo.AigcImageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.image.ImageGeneration;
import org.springframework.ai.image.ImageModel;
import org.springframework.ai.image.ImagePrompt;
import org.springframework.ai.image.ImageResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * AIGC - 文生图服务实现（阿里云百炼通义万相）
 *
 * <p>ImageModel 由 spring-ai-alibaba-starter-dashscope 自动装配为 DashScopeImageModel，
 * 默认模型 / 尺寸 / 张数读 Nacos 的 spring.ai.dashscope.image.options.*。
 * call() 内部是「提交异步任务 + 轮询任务结果」直到出图或超时，所以耗时通常在十几秒到几十秒。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AigcImageServiceImpl implements AigcImageService {

    private final ImageModel imageModel;

    /** 只用于日志和响应里展示，实际生效值来自 Nacos 的 spring.ai.dashscope.image.options.model */
    @Value("${spring.ai.dashscope.image.options.model:wanx-v1}")
    private String modelName;

    @Override
    public AigcImageResponse generate(AigcImageRequest request) {
        long start = System.currentTimeMillis();
        String prompt = request.getPrompt().trim();

        // 不传 ImageOptions 时，DashScopeImageModel 会使用自动装配时从 Nacos 绑定的默认 options
        ImageResponse response = imageModel.call(new ImagePrompt(prompt));

        List<String> urls = response.getResults().stream()
                .map(ImageGeneration::getOutput)
                .filter(Objects::nonNull)
                .map(image -> image.getUrl())
                .filter(StringUtils::hasText)
                .toList();

        log.info("【AIGC】文生图完成，model={}, 张数={}, 耗时={}ms",
                modelName, urls.size(), System.currentTimeMillis() - start);

        if (urls.isEmpty()) {
            // 常见原因：百炼模型未开通/无额度、提示词审核不通过、异步任务超时
            throw new IllegalStateException("图片生成失败：未返回图片地址，请检查百炼模型配置或稍后重试");
        }
        return new AigcImageResponse(modelName, urls);
    }

}
