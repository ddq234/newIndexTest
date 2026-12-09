package com.mokatest.platform.demos.util;

import java.security.SecureRandom;

/**
 * 个人码工具
 *
 * 个人码用于团队邀请：每个用户拥有唯一、随机、不可猜测的个人码，
 * 团队管理员凭码邀请，邀请对象接受后才加入团队，避免直接暴露全量用户列表。
 * 字符集去掉易混淆的 0/O、1/I/L，长度 8 位（约 39 bit 随机空间）。
 */
public final class PersonalCodeUtil {

    private static final char[] ALPHABET =
            "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();

    private static final int CODE_LENGTH = 8;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PersonalCodeUtil() {
    }

    public static String generate() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            sb.append(ALPHABET[RANDOM.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }

    /**
     * 统一大小写/空白，允许用户输入小写和首尾空格
     */
    public static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase();
    }
}
