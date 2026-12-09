package com.mokatest.platform.demos.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mokatest.platform.demos.config.AuthSecurityProperties;
import com.mokatest.platform.demos.domain.ui.AuthRateLimit;
import com.mokatest.platform.demos.mapper.AuthRateLimitMapper;
import com.mokatest.platform.demos.service.AuthRateLimitService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 登录/注册失败次数限流实现：IP+用户名（注册为 IP+手机号）精确层 + IP 兜底层
 *
 * 精确层：防止单账号被同一 IP 爆破，成功登录/注册后清空
 * 兜底层：防止同一 IP 换用户名/手机号批量撞库，按滚动窗口计数，不因单次成功清空
 */
@Slf4j
@Service
public class AuthRateLimitServiceImpl implements AuthRateLimitService {

    public static final String SCOPE_LOGIN_PAIR = "LOGIN_PAIR";
    public static final String SCOPE_LOGIN_IP = "LOGIN_IP";
    public static final String SCOPE_REGISTER_PAIR = "REGISTER_PAIR";
    public static final String SCOPE_REGISTER_IP = "REGISTER_IP";

    private static final String LOGIN_PAIR_PREFIX = "该账号在当前网络登录失败次数过多，请";
    private static final String LOGIN_IP_PREFIX = "当前网络登录失败次数过多，请";
    private static final String REGISTER_PAIR_PREFIX = "该手机号在当前网络注册失败次数过多，请";
    private static final String REGISTER_IP_PREFIX = "当前网络注册失败次数过多，请";

    @Resource
    private AuthRateLimitMapper authRateLimitMapper;

    @Resource
    private AuthSecurityProperties properties;

    @Override
    public String checkLoginBlocked(String ip, String username) {
        String normalizedIp = normalizeIp(ip);
        String subject = normalizeSubject(username);
        String pairBlocked = checkBlocked(SCOPE_LOGIN_PAIR, normalizedIp, subject,
                properties.getLoginPairBlockMinutes(), LOGIN_PAIR_PREFIX);
        if (pairBlocked != null) {
            return pairBlocked;
        }
        return checkBlocked(SCOPE_LOGIN_IP, normalizedIp, "",
                properties.getLoginIpBlockMinutes(), LOGIN_IP_PREFIX);
    }

    @Override
    public String checkRegisterBlocked(String ip, String phone) {
        String normalizedIp = normalizeIp(ip);
        String subject = normalizeSubject(phone);
        String pairBlocked = checkBlocked(SCOPE_REGISTER_PAIR, normalizedIp, subject,
                properties.getRegisterPairBlockMinutes(), REGISTER_PAIR_PREFIX);
        if (pairBlocked != null) {
            return pairBlocked;
        }
        return checkBlocked(SCOPE_REGISTER_IP, normalizedIp, "",
                properties.getRegisterIpBlockMinutes(), REGISTER_IP_PREFIX);
    }

    @Override
    public void recordLoginFailure(String ip, String username) {
        String normalizedIp = normalizeIp(ip);
        String subject = normalizeSubject(username);
        recordFailure(SCOPE_LOGIN_PAIR, normalizedIp, subject,
                properties.getLoginPairMaxFailures(),
                properties.getLoginPairWindowMinutes(),
                properties.getLoginPairBlockMinutes());
        recordFailure(SCOPE_LOGIN_IP, normalizedIp, "",
                properties.getLoginIpMaxFailures(),
                properties.getLoginIpWindowMinutes(),
                properties.getLoginIpBlockMinutes());
    }

    @Override
    public void recordRegisterFailure(String ip, String phone) {
        String normalizedIp = normalizeIp(ip);
        String subject = normalizeSubject(phone);
        recordFailure(SCOPE_REGISTER_PAIR, normalizedIp, subject,
                properties.getRegisterPairMaxFailures(),
                properties.getRegisterPairWindowMinutes(),
                properties.getRegisterPairBlockMinutes());
        recordFailure(SCOPE_REGISTER_IP, normalizedIp, "",
                properties.getRegisterIpMaxFailures(),
                properties.getRegisterIpWindowMinutes(),
                properties.getRegisterIpBlockMinutes());
    }

    @Override
    public void clearLoginFailures(String ip, String username) {
        clear(SCOPE_LOGIN_PAIR, normalizeIp(ip), normalizeSubject(username));
    }

    @Override
    public void clearRegisterFailures(String ip, String phone) {
        clear(SCOPE_REGISTER_PAIR, normalizeIp(ip), normalizeSubject(phone));
    }

    private String checkBlocked(String scope, String ip, String subject,
                                int blockMinutes, String messagePrefix) {
        AuthRateLimit record = find(scope, ip, subject);
        if (record == null) {
            return null;
        }
        Date now = new Date();
        if (record.getBlockedUntil() != null && record.getBlockedUntil().after(now)) {
            return messagePrefix + " " + durationText(blockMinutes) + "后再试";
        }
        // 封禁已到期：清空计数，允许重新尝试
        if (record.getBlockedUntil() != null) {
            record.setFailCount(0);
            record.setWindowStart(null);
            record.setBlockedUntil(null);
            record.setUpdatedAt(now);
            authRateLimitMapper.updateById(record);
        }
        return null;
    }

    /**
     * 记录一次失败。单实例部署，用 synchronized 保证同一时间只有一个读改写。
     */
    private synchronized void recordFailure(String scope, String ip, String subject,
                                            int maxFailures, int windowMinutes, int blockMinutes) {
        if (maxFailures <= 0 || windowMinutes <= 0 || blockMinutes <= 0) {
            return;
        }
        Date now = new Date();
        AuthRateLimit record = find(scope, ip, subject);
        if (record == null) {
            record = new AuthRateLimit();
            record.setScope(scope);
            record.setIp(ip);
            record.setSubject(subject);
            record.setFailCount(1);
            record.setWindowStart(now);
            record.setUpdatedAt(now);
            authRateLimitMapper.insert(record);
            return;
        }
        if (record.getBlockedUntil() != null && record.getBlockedUntil().after(now)) {
            return;
        }
        long windowMillis = TimeUnit.MINUTES.toMillis(windowMinutes);
        // 封禁到期或窗口过期，重新计数
        if (record.getBlockedUntil() != null
                || record.getWindowStart() == null
                || record.getWindowStart().before(new Date(now.getTime() - windowMillis))) {
            record.setFailCount(0);
            record.setWindowStart(now);
            record.setBlockedUntil(null);
        }
        int count = (record.getFailCount() == null ? 0 : record.getFailCount()) + 1;
        record.setFailCount(count);
        if (count >= maxFailures) {
            record.setBlockedUntil(new Date(now.getTime() + TimeUnit.MINUTES.toMillis(blockMinutes)));
            log.warn("触发限流封禁 scope={} ip={} subject={} count={} blockMinutes={}",
                    scope, ip, subject, count, blockMinutes);
        }
        record.setUpdatedAt(now);
        authRateLimitMapper.updateById(record);
    }

    private void clear(String scope, String ip, String subject) {
        QueryWrapper<AuthRateLimit> wrapper = new QueryWrapper<>();
        wrapper.eq("scope", scope).eq("ip", ip).eq("subject", subject);
        authRateLimitMapper.delete(wrapper);
    }

    private AuthRateLimit find(String scope, String ip, String subject) {
        QueryWrapper<AuthRateLimit> wrapper = new QueryWrapper<>();
        wrapper.eq("scope", scope).eq("ip", ip).eq("subject", subject).last("LIMIT 1");
        return authRateLimitMapper.selectOne(wrapper);
    }

    private String normalizeIp(String ip) {
        if (ip == null || ip.isBlank()) {
            return "unknown";
        }
        String trimmed = ip.trim();
        return trimmed.length() > 64 ? trimmed.substring(0, 64) : trimmed;
    }

    private String normalizeSubject(String subject) {
        if (subject == null) {
            return "";
        }
        String normalized = subject.trim().toLowerCase(Locale.ROOT);
        return normalized.length() > 100 ? normalized.substring(0, 100) : normalized;
    }

    private String durationText(int minutes) {
        if (minutes % (24 * 60) == 0) {
            return (minutes / (24 * 60)) + " 天";
        }
        if (minutes % 60 == 0) {
            return (minutes / 60) + " 小时";
        }
        return minutes + " 分钟";
    }
}
