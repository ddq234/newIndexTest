package com.mokatest.platform.demos.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mokatest.platform.demos.domain.ui.Team;
import com.mokatest.platform.demos.domain.ui.TeamUpgradeRequest;
import com.mokatest.platform.demos.domain.ui.User;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeReviewDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.UpgradeTeamDTO;
import com.mokatest.platform.demos.domain.ui.vo.TeamUpgradeRequestVO;
import com.mokatest.platform.demos.exception.BusinessException;
import com.mokatest.platform.demos.mapper.TeamMapper;
import com.mokatest.platform.demos.mapper.TeamUpgradeRequestMapper;
import com.mokatest.platform.demos.mapper.UserMapper;
import com.mokatest.platform.demos.listener.teamLIstener.TeamUpgradeReviewedEvent;
import com.mokatest.platform.demos.service.ProjectPermissionChecker;
import com.mokatest.platform.demos.service.TeamService;
import com.mokatest.platform.demos.service.TeamUpgradeService;
import jakarta.annotation.Resource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 个人团队升级为正式团队：申请与超管审批
 */
@Service
public class TeamUpgradeServiceImpl implements TeamUpgradeService {

    /** 待审批 */
    private static final int STATUS_PENDING = 0;
    /** 已通过 */
    private static final int STATUS_APPROVED = 1;
    /** 已驳回 */
    private static final int STATUS_REJECTED = 2;

    @Resource
    private TeamUpgradeRequestMapper upgradeRequestMapper;

    @Resource
    private TeamMapper teamMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private TeamService teamService;

    @Resource
    private ProjectPermissionChecker permissionChecker;

    @Resource
    private ApplicationEventPublisher applicationEventPublisher;

    @Override
    public SaResult apply(UpgradeTeamDTO dto) {
        if (dto == null || dto.getTeamId() == null) {
            return SaResult.error("缺少团队id");
        }
        Team team = teamMapper.selectById(dto.getTeamId());
        if (team == null) {
            return SaResult.error("团队不存在");
        }
        if (!Integer.valueOf(1).equals(team.getIsPersonal())) {
            return SaResult.error("当前团队已是正式团队");
        }
        String loginId = StpUtil.getLoginIdAsString();
        if (team.getOwnerId() == null || !loginId.equals(String.valueOf(team.getOwnerId()))) {
            return SaResult.error("仅团队管理员可申请升级");
        }
        if (!Integer.valueOf(1).equals(team.getStatus())) {
            return SaResult.error("团队已被禁用，无法申请升级");
        }

        // 校验申请后的正式团队名称/描述（与升级落库时使用同一套规则）
        String teamName = dto.getTeamName() == null ? "" : dto.getTeamName().trim();
        String nameError = validateTeamName(teamName);
        if (nameError != null) {
            return SaResult.error(nameError);
        }
        QueryWrapper<Team> nameWrapper = new QueryWrapper<>();
        nameWrapper.eq("team_name", teamName).ne("id", team.getId());
        if (teamMapper.selectOne(nameWrapper) != null) {
            return SaResult.error("团队名称已存在");
        }
        String description = dto.getDescription() == null ? "" : dto.getDescription().trim();
        if (description.length() > 255) {
            return SaResult.error("团队描述不能超过255个字符");
        }

        Long applicantId = Long.valueOf(loginId);
        // 同一个团队只保留一条待审批申请：重复提交视为修改申请内容
        QueryWrapper<TeamUpgradeRequest> pendingWrapper = new QueryWrapper<>();
        pendingWrapper.eq("team_id", team.getId())
                .eq("status", STATUS_PENDING)
                .orderByDesc("id")
                .last("LIMIT 1");
        TeamUpgradeRequest pending = upgradeRequestMapper.selectOne(pendingWrapper);
        if (pending != null) {
            pending.setTeamName(teamName);
            pending.setDescription(description);
            pending.setApplicantId(applicantId);
            pending.setUpdatedAt(new Date());
            upgradeRequestMapper.updateById(pending);
            return SaResult.ok("升级申请已更新，等待超级管理员审批");
        }

        TeamUpgradeRequest request = new TeamUpgradeRequest();
        request.setTeamId(team.getId());
        request.setApplicantId(applicantId);
        request.setTeamName(teamName);
        request.setDescription(description);
        request.setStatus(STATUS_PENDING);
        if (upgradeRequestMapper.insert(request) <= 0) {
            return SaResult.error("提交升级申请失败");
        }
        return SaResult.ok("升级申请已提交，等待超级管理员审批");
    }

    @Override
    public SaResult getMine(Integer teamId) {
        if (teamId == null) {
            return SaResult.error("缺少团队id");
        }
        Team team = teamMapper.selectById(teamId);
        if (team == null) {
            return SaResult.error("团队不存在");
        }
        String loginId = StpUtil.getLoginIdAsString();
        if (team.getOwnerId() == null || !loginId.equals(String.valueOf(team.getOwnerId()))) {
            return SaResult.error("仅团队管理员可查看升级申请");
        }
        QueryWrapper<TeamUpgradeRequest> wrapper = new QueryWrapper<>();
        wrapper.eq("team_id", teamId)
                .eq("applicant_id", Long.valueOf(loginId))
                .orderByDesc("id")
                .last("LIMIT 1");
        TeamUpgradeRequest request = upgradeRequestMapper.selectOne(wrapper);
        if (request == null) {
            return SaResult.ok().setData(null);
        }
        return SaResult.ok().setData(toVOList(Collections.singletonList(request)).get(0));
    }

    @Override
    public SaResult list(Integer status) {
        if (!permissionChecker.isSuperAdmin(StpUtil.getLoginIdAsString())) {
            return SaResult.error("仅超级管理员可查看升级申请");
        }
        if (status != null && (status < STATUS_PENDING || status > STATUS_REJECTED)) {
            return SaResult.error("申请状态不合法");
        }
        QueryWrapper<TeamUpgradeRequest> wrapper = new QueryWrapper<>();
        if (status != null) {
            wrapper.eq("status", status);
        }
        wrapper.orderByDesc("created_at").orderByDesc("id");
        wrapper.last("LIMIT 200");
        List<TeamUpgradeRequest> requests = upgradeRequestMapper.selectList(wrapper);
        return SaResult.ok().setData(toVOList(requests));
    }

    @Override
    @Transactional
    public SaResult approve(UpgradeReviewDTO dto) {
        if (!permissionChecker.isSuperAdmin(StpUtil.getLoginIdAsString())) {
            return SaResult.error("仅超级管理员可审批升级申请");
        }
        if (dto == null || dto.getId() == null) {
            return SaResult.error("缺少申请id");
        }
        TeamUpgradeRequest request = upgradeRequestMapper.selectById(dto.getId());
        if (request == null) {
            return SaResult.error("升级申请不存在");
        }
        if (!Integer.valueOf(STATUS_PENDING).equals(request.getStatus())) {
            return SaResult.error("该申请已处理");
        }
        Team team = teamMapper.selectById(request.getTeamId());
        if (team == null) {
            return SaResult.error("申请对应的团队不存在");
        }
        if (!Integer.valueOf(1).equals(team.getIsPersonal())) {
            return SaResult.error("该团队已是正式团队，无需升级");
        }

        // 复用升级逻辑：真正落库（翻转 is_personal、改名、角色归一）
        String currentTeamName = team.getTeamName();
        UpgradeTeamDTO upgradeDTO = new UpgradeTeamDTO();
        upgradeDTO.setTeamId(request.getTeamId());
        upgradeDTO.setTeamName(request.getTeamName());
        upgradeDTO.setDescription(request.getDescription());
        SaResult upgradeResult = teamService.upgradeToFormalTeam(upgradeDTO);
        if (upgradeResult.getCode() != 200) {
            return upgradeResult;
        }

        String loginId = StpUtil.getLoginIdAsString();
        request.setStatus(STATUS_APPROVED);
        request.setReviewerId(Long.valueOf(loginId));
        request.setReviewedAt(new Date());
        request.setReviewRemark(dto.getRemark() == null ? "" : dto.getRemark().trim());
        if (upgradeRequestMapper.updateById(request) <= 0) {
            // 申请状态没更新成功则回滚团队升级，避免状态不一致
            throw new BusinessException("审批状态更新失败");
        }

        User reviewer = userMapper.selectById(Long.valueOf(loginId));
        applicationEventPublisher.publishEvent(new TeamUpgradeReviewedEvent(
                this, team.getId(), request.getApplicantId(), request.getReviewerId(),
                displayName(reviewer, request.getReviewerId()), true, currentTeamName,
                request.getTeamName(), request.getReviewRemark()));
        return SaResult.ok("已通过升级申请");
    }

    @Override
    @Transactional
    public SaResult reject(UpgradeReviewDTO dto) {
        if (!permissionChecker.isSuperAdmin(StpUtil.getLoginIdAsString())) {
            return SaResult.error("仅超级管理员可审批升级申请");
        }
        if (dto == null || dto.getId() == null) {
            return SaResult.error("缺少申请id");
        }
        String remark = dto.getRemark() == null ? "" : dto.getRemark().trim();
        if (remark.isEmpty()) {
            return SaResult.error("请填写驳回原因");
        }
        if (remark.length() > 255) {
            return SaResult.error("驳回原因不能超过255个字符");
        }
        TeamUpgradeRequest request = upgradeRequestMapper.selectById(dto.getId());
        if (request == null) {
            return SaResult.error("升级申请不存在");
        }
        if (!Integer.valueOf(STATUS_PENDING).equals(request.getStatus())) {
            return SaResult.error("该申请已处理");
        }

        String loginId = StpUtil.getLoginIdAsString();
        request.setStatus(STATUS_REJECTED);
        request.setReviewerId(Long.valueOf(loginId));
        request.setReviewedAt(new Date());
        request.setReviewRemark(remark);
        if (upgradeRequestMapper.updateById(request) <= 0) {
            return SaResult.error("驳回失败");
        }

        Team team = teamMapper.selectById(request.getTeamId());
        User reviewer = userMapper.selectById(Long.valueOf(loginId));
        applicationEventPublisher.publishEvent(new TeamUpgradeReviewedEvent(
                this, request.getTeamId(), request.getApplicantId(), request.getReviewerId(),
                displayName(reviewer, request.getReviewerId()), false,
                team != null ? team.getTeamName() : null,
                request.getTeamName(), remark));
        return SaResult.ok("已驳回升级申请");
    }

    /**
     * 与 TeamServiceImpl 的升级校验保持一致
     */
    private String validateTeamName(String teamName) {
        if (teamName == null || teamName.isEmpty()) {
            return "请填写团队名称";
        }
        if (teamName.length() < 5 || teamName.length() > 10) {
            return "团队名称长度必须在5-10个字符之间";
        }
        if (!teamName.matches("^[\\u4e00-\\u9fa5a-zA-Z0-9_]+$")) {
            return "团队名称只能包含汉字、字母、数字和下划线";
        }
        return null;
    }

    /**
     * 批量补齐申请人/审批人/团队当前名称，避免前端额外查表
     */
    private List<TeamUpgradeRequestVO> toVOList(List<TeamUpgradeRequest> requests) {
        List<TeamUpgradeRequestVO> result = new ArrayList<>();
        if (requests == null || requests.isEmpty()) {
            return result;
        }
        Set<Long> userIds = new HashSet<>();
        Set<Integer> teamIds = new HashSet<>();
        for (TeamUpgradeRequest request : requests) {
            if (request.getApplicantId() != null) {
                userIds.add(request.getApplicantId());
            }
            if (request.getReviewerId() != null) {
                userIds.add(request.getReviewerId());
            }
            if (request.getTeamId() != null) {
                teamIds.add(request.getTeamId());
            }
        }
        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                if (user != null) {
                    userMap.put(user.getId(), user);
                }
            }
        }
        Map<Integer, Team> teamMap = new HashMap<>();
        if (!teamIds.isEmpty()) {
            for (Team team : teamMapper.selectBatchIds(teamIds)) {
                if (team != null) {
                    teamMap.put(team.getId(), team);
                }
            }
        }

        for (TeamUpgradeRequest request : requests) {
            TeamUpgradeRequestVO vo = new TeamUpgradeRequestVO();
            vo.setId(request.getId());
            vo.setTeamId(request.getTeamId());
            vo.setTeamName(request.getTeamName());
            vo.setDescription(request.getDescription());
            vo.setApplicantId(request.getApplicantId());
            vo.setApplicantName(displayName(userMap.get(request.getApplicantId()), request.getApplicantId()));
            vo.setStatus(request.getStatus());
            vo.setReviewerId(request.getReviewerId());
            vo.setReviewerName(displayName(userMap.get(request.getReviewerId()), request.getReviewerId()));
            vo.setReviewRemark(request.getReviewRemark());
            vo.setReviewedAt(request.getReviewedAt());
            vo.setCreatedAt(request.getCreatedAt());
            Team team = request.getTeamId() == null ? null : teamMap.get(request.getTeamId());
            vo.setCurrentTeamName(team != null ? team.getTeamName() : null);
            result.add(vo);
        }
        return result;
    }

    private String displayName(User user, Long fallbackId) {
        if (user == null) {
            return fallbackId == null ? "-" : String.valueOf(fallbackId);
        }
        if (user.getNickname() != null && !user.getNickname().isEmpty()) {
            return user.getNickname();
        }
        return user.getUsername();
    }
}
