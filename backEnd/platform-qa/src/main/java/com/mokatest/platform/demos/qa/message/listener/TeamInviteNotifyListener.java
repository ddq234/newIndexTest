package com.mokatest.platform.demos.qa.message.listener;

import com.mokatest.platform.demos.listener.teamLIstener.TeamInvitedEvent;
import com.mokatest.platform.demos.qa.message.dto.MessageContext;
import com.mokatest.platform.demos.qa.message.enums.MessageEventType;
import com.mokatest.platform.demos.qa.message.service.MessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 团队邀请站内信：按个人码邀请成功后通知被邀请人
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TeamInviteNotifyListener {

    private final MessageService messageService;

    @EventListener
    public void handleTeamInvited(TeamInvitedEvent event) {
        if (event == null || event.getInviteeId() == null || event.getTeamId() == null) {
            return;
        }
        try {
            Map<String, Object> params = new HashMap<>();
            params.put("teamName", event.getTeamName());
            params.put("inviterName", event.getInviterName());

            MessageContext context = MessageContext.builder()
                    .eventType(MessageEventType.TEAM_INVITED)
                    .senderId(event.getInviterId() != null ? event.getInviterId().intValue() : null)
                    .receiverId(event.getInviteeId().intValue())
                    .receiverRole("INVITEE")
                    .teamId(event.getTeamId())
                    .bizType("teamInvite")
                    .bizId(event.getInvitationId() != null ? event.getInvitationId().intValue() : null)
                    .params(params)
                    .build();
            messageService.send(context);
        } catch (Exception e) {
            // 通知失败不能影响邀请本身
            log.error("团队邀请站内信发送失败，invitationId={}，inviteeId={}",
                    event.getInvitationId(), event.getInviteeId(), e);
        }
    }
}
