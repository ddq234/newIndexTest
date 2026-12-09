package com.mokatest.platform.demos.util;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 客户端真实 IP 解析
 *
 * 部署在 nginx 后时，X-Real-IP 由 nginx 用 $remote_addr 覆盖，最可信；
 * X-Forwarded-For 取最后一跳（nginx 的 $proxy_add_x_forwarded_for 追加的真实地址）。
 */
public final class IpUtil {

    private IpUtil() {
    }

    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String realIp = request.getHeader("X-Real-IP");
        if (valid(realIp)) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (valid(forwarded)) {
            String[] parts = forwarded.split(",");
            for (int i = parts.length - 1; i >= 0; i--) {
                if (valid(parts[i])) {
                    return parts[i].trim();
                }
            }
        }
        String remote = request.getRemoteAddr();
        return valid(remote) ? remote.trim() : "unknown";
    }

    private static boolean valid(String ip) {
        return ip != null && !ip.isBlank() && ip.trim().length() <= 64;
    }
}
