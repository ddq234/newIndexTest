package com.mokatest.platform.demos.service.impl;

import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.mokatest.platform.demos.domain.ui.SmsCode;
import com.mokatest.platform.demos.exception.BusinessException;
import com.mokatest.platform.demos.mapper.SmsCodeMapper;
import com.mokatest.platform.demos.register.RegisterProperties;
import com.mokatest.platform.demos.register.sms.SmsSender;
import com.mokatest.platform.demos.service.SmsCodeService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 短信验证码实现（验证码落 MySQL，项目里没有引入 Redis，暂不额外加组件）
 */
@Slf4j
@Service
public class SmsCodeServiceImpl implements SmsCodeService {

    /** 中国大陆手机号 */
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");

    /** 注册场景 */
    public static final String SCENE_REGISTER = "register";

    private static final SecureRandom RANDOM = new SecureRandom();

    @Resource
    private SmsCodeMapper smsCodeMapper;

    @Resource
    private RegisterProperties registerProperties;

    @Resource
    private List<SmsSender> smsSenders;

    @Override
    public SaResult sendRegisterCode(String phone, String ip) {
        if (!registerProperties.isSmsEnabled()) {
            return SaResult.error("短信验证码功能未开启");
        }
        String normalized = phone == null ? "" : phone.trim();
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            return SaResult.error("手机号格式不正确");
        }

        Date now = new Date();

        // 同一手机号发送间隔
        SmsCode last = latestCode(normalized, SCENE_REGISTER);
        if (last != null && last.getCreateTime() != null) {
            long elapsed = now.getTime() - last.getCreateTime().getTime();
            long intervalMs = TimeUnit.SECONDS.toMillis(registerProperties.getSendIntervalSeconds());
            if (elapsed < intervalMs) {
                long waitSeconds = Math.max(1, (intervalMs - elapsed) / 1000);
                return SaResult.error("发送过于频繁，请 " + waitSeconds + " 秒后再试");
            }
        }

        // 同一手机号每日上限
        Date dayStart = new Date(now.getTime() - TimeUnit.DAYS.toMillis(1));
        Long phoneCount = smsCodeMapper.selectCount(new QueryWrapper<SmsCode>()
                .eq("phone", normalized)
                .eq("scene", SCENE_REGISTER)
                .ge("create_time", dayStart));
        if (phoneCount != null && phoneCount >= registerProperties.getDailyLimit()) {
            return SaResult.error("该手机号今日验证码次数已达上限");
        }

        // 同一 IP 每小时上限
        if (ip != null && !ip.isBlank()) {
            Date hourStart = new Date(now.getTime() - TimeUnit.HOURS.toMillis(1));
            Long ipCount = smsCodeMapper.selectCount(new QueryWrapper<SmsCode>()
                    .eq("ip", ip)
                    .ge("create_time", hourStart));
            if (ipCount != null && ipCount >= registerProperties.getIpHourlyLimit()) {
                return SaResult.error("当前网络请求过于频繁，请稍后再试");
            }
        }

        // 让该手机号之前的验证码全部失效，避免同时存在多个可用码
        smsCodeMapper.update(null, new UpdateWrapper<SmsCode>()
                .eq("phone", normalized)
                .eq("scene", SCENE_REGISTER)
                .eq("used", 0)
                .set("used", 1));

        SmsCode smsCode = new SmsCode();
        smsCode.setPhone(normalized);
        smsCode.setCode(String.format("%06d", RANDOM.nextInt(1_000_000)));
        smsCode.setScene(SCENE_REGISTER);
        smsCode.setExpireAt(new Date(now.getTime() + TimeUnit.SECONDS.toMillis(registerProperties.getCodeTtlSeconds())));
        smsCode.setUsed(0);
        smsCode.setAttempts(0);
        smsCode.setIp(ip);
        smsCode.setCreateTime(now);
        smsCodeMapper.insert(smsCode);

        try {
            resolveSender().send(normalized, smsCode.getCode(), registerProperties.getCodeTtlSeconds());
        } catch (Exception e) {
            log.error("验证码发送失败 phone={}", normalized, e);
            // 发送失败则作废，避免留下无人知晓的可用验证码
            smsCodeMapper.update(null, new UpdateWrapper<SmsCode>()
                    .eq("id", smsCode.getId())
                    .set("used", 1));
            return SaResult.error("验证码发送失败，请稍后重试");
        }

        // 顺手清理 2 天前的历史验证码，避免表无限增长
        smsCodeMapper.delete(new QueryWrapper<SmsCode>()
                .lt("create_time", new Date(now.getTime() - TimeUnit.DAYS.toMillis(2))));

        String tip = "log".equalsIgnoreCase(registerProperties.getSmsProvider())
                ? "验证码已生成（当前为日志模式，验证码见服务端日志）"
                : "验证码已发送";
        return SaResult.ok(tip);
    }

    @Override
    public String verifyAndConsume(String phone, String code, String scene) {
        if (!registerProperties.isSmsEnabled()) {
            return "注册暂未开放";
        }
        String normalized = phone == null ? "" : phone.trim();
        String input = code == null ? "" : code.trim();
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            return "手机号格式不正确";
        }
        if (!input.matches("^\\d{6}$")) {
            return "请输入 6 位数字验证码";
        }

        SmsCode record = smsCodeMapper.selectOne(new QueryWrapper<SmsCode>()
                .eq("phone", normalized)
                .eq("scene", scene)
                .eq("used", 0)
                .orderByDesc("id")
                .last("limit 1"));
        if (record == null) {
            return "验证码不存在或已失效，请重新获取";
        }
        if (record.getExpireAt() != null && record.getExpireAt().before(new Date())) {
            smsCodeMapper.update(null, new UpdateWrapper<SmsCode>()
                    .eq("id", record.getId())
                    .set("used", 1));
            return "验证码已过期，请重新获取";
        }

        int attempts = record.getAttempts() == null ? 0 : record.getAttempts();
        if (attempts >= registerProperties.getMaxAttempts()) {
            smsCodeMapper.update(null, new UpdateWrapper<SmsCode>()
                    .eq("id", record.getId())
                    .set("used", 1));
            return "验证码错误次数过多，请重新获取";
        }

        if (!record.getCode().equals(input)) {
            int next = attempts + 1;
            UpdateWrapper<SmsCode> update = new UpdateWrapper<SmsCode>()
                    .eq("id", record.getId())
                    .set("attempts", next);
            if (next >= registerProperties.getMaxAttempts()) {
                update.set("used", 1);
            }
            smsCodeMapper.update(null, update);
            return "验证码不正确";
        }

        // 条件更新保证并发下同一个码只能被消费一次
        int consumed = smsCodeMapper.update(null, new UpdateWrapper<SmsCode>()
                .eq("id", record.getId())
                .eq("used", 0)
                .set("used", 1));
        if (consumed <= 0) {
            return "验证码已失效，请重新获取";
        }
        return null;
    }

    private SmsCode latestCode(String phone, String scene) {
        return smsCodeMapper.selectOne(new QueryWrapper<SmsCode>()
                .eq("phone", phone)
                .eq("scene", scene)
                .orderByDesc("id")
                .last("limit 1"));
    }

    private SmsSender resolveSender() {
        String provider = registerProperties.getSmsProvider();
        for (SmsSender sender : smsSenders) {
            if (sender.provider().equalsIgnoreCase(provider)) {
                return sender;
            }
        }
        throw new BusinessException("未找到短信发送通道：" + provider);
    }
}
