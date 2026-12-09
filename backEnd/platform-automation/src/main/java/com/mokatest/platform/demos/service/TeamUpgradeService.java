package com.mokatest.platform.demos.service;

import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeReviewDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeTeamDTO;

/**
 * 个人团队升级为正式团队的申请/审批服务
 */
public interface TeamUpgradeService {

    /**
     * 提交（或更新）升级申请，需等待超级管理员审批
     */
    SaResult apply(UpgradeTeamDTO dto);

    /**
     * 查询当前用户对指定团队的最新一条升级申请
     */
    SaResult getMine(Integer teamId);

    /**
     * 超级管理员查看升级申请列表
     *
     * @param status 0-待审批，1-已通过，2-已驳回；为空表示全部
     */
    SaResult list(Integer status);

    /**
     * 超级管理员通过申请：通过后才会真正把团队升级为正式团队
     */
    SaResult approve(UpgradeReviewDTO dto);

    /**
     * 超级管理员驳回申请
     */
    SaResult reject(UpgradeReviewDTO dto);
}
