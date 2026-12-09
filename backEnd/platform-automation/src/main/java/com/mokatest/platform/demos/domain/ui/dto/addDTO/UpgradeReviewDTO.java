package com.mokatest.platform.demos.domain.ui.dto.addDTO;

import lombok.Data;

/**
 * 团队升级申请审批参数
 */
@Data
public class UpgradeReviewDTO {

    /**
     * 申请ID
     */
    private Long id;

    /**
     * 团队ID（用于操作日志展示团队名称）
     */
    private Integer teamId;

    /**
     * 审批意见/驳回原因
     */
    private String remark;
}
