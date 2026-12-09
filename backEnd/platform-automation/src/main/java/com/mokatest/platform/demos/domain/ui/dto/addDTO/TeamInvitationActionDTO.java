package com.mokatest.platform.demos.domain.ui.dto.addDTO;

import lombok.Data;

/**
 * 团队邀请接受/拒绝参数
 */
@Data
public class TeamInvitationActionDTO {

    /**
     * 邀请ID
     */
    private Long id;

    /**
     * 团队ID（用于操作日志展示团队名称，可为空）
     */
    private Integer teamId;
}
