package com.mokatest.platform.demos.controller;

import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeReviewDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeTeamDTO;
import com.mokatest.platform.demos.operationlog.annotation.OperationLog;
import com.mokatest.platform.demos.operationlog.enums.OperateType;
import com.mokatest.platform.demos.service.TeamUpgradeService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 个人团队升级为正式团队：申请与审批接口
 *
 * 流程：
 *   1. 个人团队管理员提交升级申请（/apply），此时团队仍为个人团队；
 *   2. 超级管理员在「升级审批」中通过或驳回（/approve、/reject）；
 *   3. 通过后才会把团队真正升级为正式团队。
 */
@RequestMapping("/team/upgrade/")
@RestController
public class TeamUpgradeController {

    @Resource
    private TeamUpgradeService teamUpgradeService;

    /**
     * 提交/修改升级申请
     */
    @RequestMapping("apply")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamUpgrade",
            targetId = "#dto.teamId", targetName = "@logText.teamName(#dto.teamId)",
            description = "'提交个人团队升级申请「' + #dto.teamName + '」'")
    public SaResult apply(@RequestBody UpgradeTeamDTO dto) {
        return teamUpgradeService.apply(dto);
    }

    /**
     * 查询当前用户对指定团队的最新一条升级申请
     */
    @RequestMapping("my")
    public SaResult my(@RequestParam("teamId") Integer teamId) {
        return teamUpgradeService.getMine(teamId);
    }

    /**
     * 超级管理员查看申请列表
     */
    @RequestMapping("list")
    public SaResult list(@RequestParam(value = "status", required = false) Integer status) {
        return teamUpgradeService.list(status);
    }

    /**
     * 超级管理员通过申请
     */
    @RequestMapping("approve")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamUpgrade",
            targetId = "#dto.id", targetName = "@logText.teamName(#dto.teamId)",
            description = "'通过个人团队升级申请'")
    public SaResult approve(@RequestBody UpgradeReviewDTO dto) {
        return teamUpgradeService.approve(dto);
    }

    /**
     * 超级管理员驳回申请
     */
    @RequestMapping("reject")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamUpgrade",
            targetId = "#dto.id", targetName = "@logText.teamName(#dto.teamId)",
            description = "'驳回个人团队升级申请：' + #dto.remark")
    public SaResult reject(@RequestBody UpgradeReviewDTO dto) {
        return teamUpgradeService.reject(dto);
    }
}
