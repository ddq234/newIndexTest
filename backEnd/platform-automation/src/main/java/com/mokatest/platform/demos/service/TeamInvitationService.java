package com.mokatest.platform.demos.service;

import cn.dev33.satoken.util.SaResult;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInvitationActionDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInviteDTO;

/**
 * 团队邀请服务：团队管理员按个人码邀请，被邀请人接受/拒绝
 */
public interface TeamInvitationService {

    /**
     * 按个人码邀请成员（对方接受后才加入团队）
     */
    SaResult invite(TeamInviteDTO dto);

    /**
     * 查询我收到的邀请
     *
     * @param status 0-待接受，1-已接受，2-已拒绝；为空默认待接受
     */
    SaResult listMine(Integer status);

    /**
     * 我发出的邀请
     *
     * @param status 0-待接受，1-已接受，2-已拒绝，3-已撤回，4-已过期；为空表示全部
     */
    SaResult listSent(Integer status);

    /**
     * 我收到的待接受邀请数量（用于菜单角标）
     */
    SaResult pendingCount();

    /**
     * 接受邀请
     */
    SaResult accept(TeamInvitationActionDTO dto);

    /**
     * 拒绝邀请
     */
    SaResult reject(TeamInvitationActionDTO dto);

    /**
     * 撤回邀请（邀请人或团队管理员）
     */
    SaResult revoke(TeamInvitationActionDTO dto);
}
