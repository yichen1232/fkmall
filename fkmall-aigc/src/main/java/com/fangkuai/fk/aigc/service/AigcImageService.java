package com.fangkuai.fk.aigc.service;

import com.fangkuai.fk.aigc.vo.AigcImageRequest;
import com.fangkuai.fk.aigc.vo.AigcImageResponse;

/**
 * AIGC - 文生图服务接口（阿里云百炼通义万相）
 *
 * @author fk
 */
public interface AigcImageService {


    AigcImageResponse generate(AigcImageRequest request);

}
