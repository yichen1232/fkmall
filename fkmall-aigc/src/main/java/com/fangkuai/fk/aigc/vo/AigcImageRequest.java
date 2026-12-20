package com.fangkuai.fk.aigc.vo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AIGC - 文生图请求
 *
 * <p>POST /aigc/image
 * 模型（如 wanx2.1-t2i-turbo）、尺寸、张数都由 Nacos 的 spring.ai.dashscope.image.options.* 决定，
 * 请求体只传提示词，避免前端随意切到更贵的模型。
 *
 * @author fk
 */
@Data
public class AigcImageRequest {

    /** 图片描述 / 提示词 */
    @NotBlank(message = "图片描述不能为空")
    @Size(max = 1000, message = "图片描述不能超过 1000 字")
    private String prompt;

}
