package com.mokatest.platform.demos.qa.message.listener;

import com.mokatest.platform.demos.listener.teamLIstener.TeamUpgradeReviewedEvent;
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
 * 团队升级审批结果站内信
 *
 * platform-automation 不能直接依赖 platform-qa（qa 已依赖 automation），
 * 因此审批完成后发布事件，由本监听器构造站内信并交给消息中心异步落库。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TeamUpgradeNotifyListener {

    private final MessageService messageService;

    @EventListener
    public void handleTeamUpgradeReviewed(TeamUpgradeReviewedEvent event) {
        if (event == null || event.getApplicantId() == null || event.getTeamId() == null) {
            return;
        }
        try {
            Map<String, Object> params = new HashMap<>();
            params.put("teamName", event.getRequestedTeamName());
            params.put("currentTeamName", event.getCurrentTeamName());
            params.put("operatorName", event.getReviewerName());
            params.put("reviewRemark", event.getReviewRemark() == null ? "" : event.getReviewRemark());

            MessageEventType eventType = event.isApproved()
                    ? MessageEventType.TEAM_UPGRADE_APPROVED
                    : MessageEventType.TEAM_UPGRADE_REJECTED;

            MessageContext context = MessageContext.builder()
                    .eventType(eventType)
                    .senderId(event.getReviewerId() != null ? event.getReviewerId().intValue() : null)
                    .receiverId(event.getApplicantId().intValue())
                    .receiverRole("APPLICANT")
                    .teamId(event.getTeamId())
                    .bizType("teamUpgrade")
                    .bizId(event.getTeamId())
                    .params(params)
                    .build();
            messageService.send(context);
        } catch (Exception e) {
            // 通知失败不能影响审批结果
            log.error("团队升级审批站内信发送失败，teamId={}，applicantId={}",
                    event.getTeamId(), event.getApplicantId(), e);
        }
    }
}
