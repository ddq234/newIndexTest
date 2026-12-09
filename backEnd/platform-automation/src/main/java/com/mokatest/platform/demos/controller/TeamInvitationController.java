package com.mokatest.platform.demos.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInvitationActionDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInviteDTO;
import com.mokatest.platform.demos.operationlog.annotation.OperationLog;
import com.mokatest.platform.demos.operationlog.enums.OperateType;
import com.mokatest.platform.demos.service.TeamInvitationService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 团队邀请接口：按个人码邀请 + 被邀请人接受/拒绝
 *
 * 隐私设计：不再提供全量用户列表，团队管理员必须知道对方个人码才能发起邀请；
 * 对方接受后才加入团队。
 */
@RequestMapping("/team/invitation/")
@RestController
public class TeamInvitationController {

    @Resource
    private TeamInvitationService teamInvitationService;

    /**
     * 按个人码邀请成员（团队管理员/有 team:member:manage 权限）
     */
    @SaCheckPermission("team:member:manage")
    @OperationLog(module = "team", type = OperateType.CREATE, targetType = "teamInvitation",
            targetId = "#dto.teamId", targetName = "@logText.teamName(#dto.teamId)",
            description = "'按个人码邀请成员加入团队'")
    @RequestMapping("invite")
    public SaResult invite(@RequestBody TeamInviteDTO dto) {
        return teamInvitationService.invite(dto);
    }

    /**
     * 我收到的邀请
     */
    @RequestMapping("mine")
    public SaResult mine(@RequestParam(value = "status", required = false) Integer status) {
        return teamInvitationService.listMine(status);
    }

    /**
     * 我发出的邀请
     */
    @RequestMapping("sent")
    public SaResult sent(@RequestParam(value = "status", required = false) Integer status) {
        return teamInvitationService.listSent(status);
    }

    /**
     * 我收到的待接受邀请数量
     */
    @RequestMapping("pendingCount")
    public SaResult pendingCount() {
        return teamInvitationService.pendingCount();
    }

    /**
     * 接受邀请
     */
    @RequestMapping("accept")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamInvitation",
            targetId = "#dto.id", targetName = "@logText.teamName(#dto.teamId)",
            description = "'接受团队邀请'")
    public SaResult accept(@RequestBody TeamInvitationActionDTO dto) {
        return teamInvitationService.accept(dto);
    }

    /**
     * 拒绝邀请
     */
    @RequestMapping("reject")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamInvitation",
            targetId = "#dto.id", targetName = "@logText.teamName(#dto.teamId)",
            description = "'拒绝团队邀请'")
    public SaResult reject(@RequestBody TeamInvitationActionDTO dto) {
        return teamInvitationService.reject(dto);
    }

    /**
     * 撤回邀请
     */
    @RequestMapping("revoke")
    @OperationLog(module = "team", type = OperateType.UPDATE, targetType = "teamInvitation",
            targetId = "#dto.id", targetName = "@logText.teamName(#dto.teamId)",
            description = "'撤回团队邀请'")
    public SaResult revoke(@RequestBody TeamInvitationActionDTO dto) {
        return teamInvitationService.revoke(dto);
    }
}
