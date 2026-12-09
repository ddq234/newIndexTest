package com.mokatest.platform.demos.domain.ui.dto.addDTO;

import lombok.Data;

/**
 * 个人团队升级为正式团队参数
 */
@Data
public class UpgradeTeamDTO {

    /**
     * 团队ID
     */
    private Integer teamId;

    /**
     * 升级后的团队名称（正式团队名称需唯一，长度 5-10，仅支持汉字/字母/数字/下划线）
     */
    private String teamName;

    /**
     * 团队描述
     */
    private String description;
}
