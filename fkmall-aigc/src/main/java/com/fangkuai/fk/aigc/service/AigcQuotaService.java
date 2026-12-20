package com.fangkuai.fk.aigc.service;

/**
 * AIGC - AI 对话配额服务接口
 *
 * <p>按登录用户 / 游客 IP 做每分钟 + 每天两次固定窗口计数；
 * 超过配额抛 AigcQuotaException（统一返回 code=429）。
 *
 * @author fk
 */
public interface AigcQuotaService {

    /**
     * 检查并消耗一次配额
     *
     * @param memberId 登录会员 id；游客为 null
     * @param clientIp 客户端 IP（游客按 IP 限流）
     */
    void checkAndConsume(Long memberId, String clientIp);

}
