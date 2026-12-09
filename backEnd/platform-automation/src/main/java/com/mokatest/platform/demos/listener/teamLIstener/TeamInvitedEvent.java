package com.mokatest.platform.demos.listener.teamLIstener;

import org.springframework.context.ApplicationEvent;

/**
 * 团队邀请事件
 *
 * 团队管理员按个人码邀请成员后发布，platform-qa 的消息监听器据此给被邀请人发站内信。
 */
public class TeamInvitedEvent extends ApplicationEvent {

    private final Integer teamId;

    private final Long invitationId;

    private final Long inviterId;

    private final Long inviteeId;

    private final String teamName;

    private final String inviterName;

    public TeamInvitedEvent(Object source, Integer teamId, Long invitationId,
                            Long inviterId, Long inviteeId, String teamName, String inviterName) {
        super(source);
        this.teamId = teamId;
        this.invitationId = invitationId;
        this.inviterId = inviterId;
        this.inviteeId = inviteeId;
        this.teamName = teamName;
        this.inviterName = inviterName;
    }

    public Integer getTeamId() {
        return teamId;
    }

    public Long getInvitationId() {
        return invitationId;
    }

    public Long getInviterId() {
        return inviterId;
    }

    public Long getInviteeId() {
        return inviteeId;
    }

    public String getTeamName() {
        return teamName;
    }

    public String getInviterName() {
        return inviterName;
    }
}
