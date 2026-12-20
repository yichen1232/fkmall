package com.fangkuai.fk.aigc.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * AIGC - 文生图响应
 *
 * @author fk
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AigcImageResponse {

    /** 实际使用的百炼模型 */
    private String model;

    /**
     * 生成图片的临时 URL（百炼任务结果地址有有效期）。
     * 商城业务要长期使用时，下一步应转存到阿里云 OSS 再入库。
     */
    private List<String> urls;

}
