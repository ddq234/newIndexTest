package com.mokatest.platform.demos.service;

import cn.dev33.satoken.util.SaResult;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 图片验证码
 *
 * 4 位字符、2 分钟有效、一次性消费；保存在进程内存中（单实例部署）。
 * 每次生成会清理过期项，重启后旧验证码自动失效。
 */
@Service
public class CaptchaService {

    private static final char[] ALPHABET =
            "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final int CODE_LENGTH = 4;
    private static final int WIDTH = 120;
    private static final int HEIGHT = 40;
    private static final long TTL_MILLIS = 2 * 60 * 1000L;
    private static final int MAX_STORE_SIZE = 10000;

    static {
        // 容器内无图形环境，强制 headless 生成验证码图片
        System.setProperty("java.awt.headless", "true");
    }

    private final SecureRandom random = new SecureRandom();
    private final Map<String, CaptchaEntry> captchaStore = new ConcurrentHashMap<>();

    /**
     * 生成验证码：返回 captchaId + PNG base64
     */
    public SaResult generate() {
        cleanupExpired();
        if (captchaStore.size() >= MAX_STORE_SIZE) {
            return SaResult.error("验证码请求过于频繁，请稍后再试");
        }
        String code = randomCode();
        String captchaId = UUID.randomUUID().toString().replace("-", "");
        captchaStore.put(captchaId, new CaptchaEntry(code, System.currentTimeMillis() + TTL_MILLIS));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("captchaId", captchaId);
        data.put("image", "data:image/png;base64," + renderImage(code));
        return SaResult.ok().setData(data);
    }

    /**
     * 校验并消费验证码；验证码一次性，校验失败也会失效
     */
    public boolean validate(String captchaId, String input) {
        if (captchaId == null || captchaId.isBlank() || input == null || input.isBlank()) {
            return false;
        }
        CaptchaEntry entry = captchaStore.remove(captchaId);
        if (entry == null || entry.expireAt < System.currentTimeMillis()) {
            return false;
        }
        return entry.code.equalsIgnoreCase(input.trim());
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }

    private String renderImage(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(245, 247, 250));
            g.fillRect(0, 0, WIDTH, HEIGHT);

            // 干扰线
            g.setStroke(new BasicStroke(1.2f));
            for (int i = 0; i < 6; i++) {
                g.setColor(randomColor(120, 220));
                g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                        random.nextInt(WIDTH), random.nextInt(HEIGHT));
            }

            // 字符
            g.setFont(new Font("SansSerif", Font.BOLD, 27));
            for (int i = 0; i < code.length(); i++) {
                int x = 12 + i * 26;
                int y = 30 + random.nextInt(6) - 3;
                AffineTransform old = g.getTransform();
                double angle = Math.toRadians(random.nextInt(30) - 15);
                g.rotate(angle, x + 8, y - 8);
                g.setColor(randomColor(20, 105));
                g.drawString(String.valueOf(code.charAt(i)), x, y);
                g.setTransform(old);
            }

            // 噪点
            for (int i = 0; i < 50; i++) {
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
                g.setColor(randomColor(80, 200));
                g.fillOval(random.nextInt(WIDTH), random.nextInt(HEIGHT), 2, 2);
            }
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f));
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("验证码图片生成失败", e);
        }
    }

    private Color randomColor(int min, int max) {
        int range = max - min;
        return new Color(min + random.nextInt(range), min + random.nextInt(range), min + random.nextInt(range));
    }

    private void cleanupExpired() {
        long now = System.currentTimeMillis();
        captchaStore.entrySet().removeIf(entry -> entry.getValue().expireAt < now);
    }

    private static class CaptchaEntry {
        private final String code;
        private final long expireAt;

        private CaptchaEntry(String code, long expireAt) {
            this.code = code;
            this.expireAt = expireAt;
        }
    }
}
