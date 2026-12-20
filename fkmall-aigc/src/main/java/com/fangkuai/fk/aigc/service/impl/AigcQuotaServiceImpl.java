package com.fangkuai.fk.aigc.service.impl;

import com.fangkuai.fk.aigc.config.AigcProperties;
import com.fangkuai.fk.aigc.exception.AigcQuotaException;
import com.fangkuai.fk.aigc.service.AigcQuotaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;

/**
 * AIGC - AI 对话配额服务实现（Redis 固定窗口计数）
 *
 * <p>key 结构：
 * <ul>
 *   <li>aigc:quota:{member:1|ip:x.x.x.x}:m:{分钟桶} -> 分钟计数，TTL 70s</li>
 *   <li>aigc:quota:{member:1|ip:x.x.x.x}:d:{yyyy-MM-dd} -> 天计数，TTL 2 天</li>
 * </ul>
 * Redis 异常时记录告警并放行，避免配额组件故障影响正常问答；
 * 更严格的全局/接口级限流放到 Sentinel 控制台按 /aigc/** 配规则。
 *
 * @author fk
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AigcQuotaServiceImpl implements AigcQuotaService {

    private static final String QUOTA_PREFIX = "aigc:quota:";

    private final StringRedisTemplate redisTemplate;

    private final AigcProperties aigcProperties;

    @Override
    public void checkAndConsume(Long memberId, String clientIp) {
        AigcProperties.Quota quota = aigcProperties.getQuota();
        if (quota == null || !quota.isEnabled()) {
            return;
        }

        String subject = memberId != null
                ? "member:" + memberId
                : "ip:" + (StringUtils.hasText(clientIp) ? clientIp : "unknown");
        int perMinute = memberId != null ? quota.getMemberPerMinute() : quota.getGuestPerMinute();
        int perDay = memberId != null ? quota.getMemberPerDay() : quota.getGuestPerDay();

        long minuteBucket = System.currentTimeMillis() / 60_000L;
        checkWindow(QUOTA_PREFIX + subject + ":m:" + minuteBucket, perMinute, Duration.ofSeconds(70));
        checkWindow(QUOTA_PREFIX + subject + ":d:" + LocalDate.now(), perDay, Duration.ofDays(2));
    }

    private void checkWindow(String key, int limit, Duration ttl) {
        if (limit <= 0) {
            return;
        }
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, ttl);
            }
            if (count != null && count > limit) {
                throw new AigcQuotaException("AI 使用次数已达上限，请稍后再试");
            }
        } catch (AigcQuotaException e) {
            throw e;
        } catch (Exception e) {
            // Redis 不可用时放行，避免配额异常导致 AI 服务整体不可用
            log.warn("【AIGC】配额检查异常，本次放行 key={}: {}", key, e.getMessage());
        }
    }

}
