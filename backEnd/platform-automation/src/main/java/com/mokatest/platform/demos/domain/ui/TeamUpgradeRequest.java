package com.mokatest.platform.demos.domain.ui;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 个人团队升级为正式团队的审批申请
 *
 * @TableName team_upgrade_request
 */
@TableName("team_upgrade_request")
@Data
public class TeamUpgradeRequest implements Serializable {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 个人团队ID
     */
    private Integer teamId;

    /**
     * 申请人用户ID
     */
    private Long applicantId;

    /**
     * 申请升级后的团队名称
     */
    private String teamName;

    /**
     * 申请升级后的团队描述
     */
    private String description;

    /**
     * 状态：0-待审批，1-已通过，2-已驳回
     */
    private Integer status;

    /**
     * 审批人用户ID
     */
    private Long reviewerId;

    /**
     * 审批意见/驳回原因
     */
    private String reviewRemark;

    /**
     * 审批时间
     */
    private Date reviewedAt;

    /**
     * 申请时间
     */
    private Date createdAt;

    /**
     * 更新时间
     */
    private Date updatedAt;

    private static final long serialVersionUID = 1L;
}
