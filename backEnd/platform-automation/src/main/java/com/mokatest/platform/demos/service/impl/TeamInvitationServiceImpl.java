package com.mokatest.platform.demos.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.mokatest.platform.demos.domain.ui.Project;
import com.mokatest.platform.demos.domain.ui.Role;
import com.mokatest.platform.demos.domain.ui.Team;
import com.mokatest.platform.demos.domain.ui.TeamInvitation;
import com.mokatest.platform.demos.domain.ui.TeamMember;
import com.mokatest.platform.demos.domain.ui.User;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInvitationActionDTO;
import com.mokatest.platform.demos.domain.ui.dto.addDTO.TeamInviteDTO;
import com.mokatest.platform.demos.domain.ui.vo.TeamInvitationVO;
import com.mokatest.platform.demos.exception.BusinessException;
import com.mokatest.platform.demos.listener.teamLIstener.Enum.TeamChangeType;
import com.mokatest.platform.demos.listener.teamLIstener.TeamInvitedEvent;
import com.mokatest.platform.demos.listener.teamLIstener.TeamUpdateEvent;
import com.mokatest.platform.demos.mapper.ProjectMapper;
import com.mokatest.platform.demos.mapper.RoleMapper;
import com.mokatest.platform.demos.mapper.TeamInvitationMapper;
import com.mokatest.platform.demos.mapper.TeamMapper;
import com.mokatest.platform.demos.mapper.TeamMemberMapper;
import com.mokatest.platform.demos.mapper.UserMapper;
import com.mokatest.platform.demos.service.ProjectMemberService;
import com.mokatest.platform.demos.service.ProjectPermissionChecker;
import com.mokatest.platform.demos.service.TeamInvitationService;
import com.mokatest.platform.demos.util.PersonalCodeUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 团队邀请服务实现
 *
 * 邀请流程：团队管理员输入对方个人码 → 生成待接受邀请 → 被邀请人收到站内信 →
 * 接受后加入团队（可选按邀请时配置分配项目角色）/ 拒绝则不加入。
 */
@Slf4j
@Service
public class TeamInvitationServiceImpl implements TeamInvitationService {

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_ACCEPTED = 1;
    private static final int STATUS_REJECTED = 2;
    private static final int STATUS_REVOKED = 3;
    private static final int STATUS_EXPIRED = 4;

    /** 默认邀请有效期：7 天 */
    private static final long INVITE_EXPIRE_MILLIS = 7L * 24 * 60 * 60 * 1000;

    @Resource
    private TeamInvitationMapper teamInvitationMapper;

    @Resource
    private TeamMapper teamMapper;

    @Resource
    private TeamMemberMapper teamMemberMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private ProjectMapper projectMapper;

    @Resource
    private RoleMapper roleMapper;

    @Resource
    private ProjectMemberService projectMemberService;

    @Resource
    private ProjectPermissionChecker permissionChecker;

    @Resource
    private ApplicationEventPublisher applicationEventPublisher;

    @Override
    @Transactional
    public SaResult invite(TeamInviteDTO dto) {
        if (dto == null || dto.getTeamId() == null) {
            return SaResult.error("缺少团队id");
        }
        Team team = teamMapper.selectById(dto.getTeamId());
        if (team == null) {
            return SaResult.error("团队不存在");
        }
        if (Integer.valueOf(1).equals(team.getIsPersonal())) {
            return SaResult.error("个人团队不支持邀请成员，请先升级为正式团队");
        }
        String loginId = StpUtil.getLoginIdAsString();
        if (!permissionChecker.hasPermission(team.getId(), loginId, "team:member:manage")) {
            return SaResult.error("无权限邀请成员");
        }

        String userCode = PersonalCodeUtil.normalize(dto.getUserCode());
        if (userCode.isEmpty()) {
            return SaResult.error("请输入对方的个人码");
        }
        QueryWrapper<User> userWrapper = new QueryWrapper<>();
        userWrapper.eq("user_code", userCode);
        User invitee = userMapper.selectOne(userWrapper);
        if (invitee == null) {
            return SaResult.error("个人码不存在，请核对后重试");
        }
        if (loginId.equals(String.valueOf(invitee.getId()))) {
            return SaResult.error("不能邀请自己");
        }
        if ("super_admin".equals(invitee.getRole())) {
            return SaResult.error("不能邀请超级管理员");
        }
        if (invitee.getStatus() != null && invitee.getStatus() != 1) {
            return SaResult.error("该用户账号已被禁用");
        }
        if (teamMemberExists(team.getId(), invitee.getId())) {
            return SaResult.error("该用户已是团队成员");
        }
        QueryWrapper<TeamInvitation> pendingQw = new QueryWrapper<>();
        pendingQw.eq("team_id", team.getId())
                .eq("invitee_id", invitee.getId())
                .eq("status", STATUS_PENDING)
                .orderByDesc("id")
                .last("LIMIT 1");
        TeamInvitation existingPending = teamInvitationMapper.selectOne(pendingQw);
        if (existingPending != null) {
            if (isExpired(existingPending)) {
                // 过期邀请不阻塞重新邀请，顺手落库为已过期
                markExpired(existingPending);
            } else {
                return SaResult.error("已向该用户发送过邀请，请等待对方处理");
            }
        }

        Integer projectId = null;
        Long projectRoleId = null;
        Integer assignAsProjectAdmin = 0;
        Date expireTime = null;
        if (Boolean.TRUE.equals(dto.getAssignProjectRole())) {
            if (dto.getProjectId() == null) {
                return SaResult.error("请选择要加入的项目");
            }
            Project project = projectMapper.selectById(dto.getProjectId());
            if (project == null) {
                return SaResult.error("项目不存在");
            }
            if (!team.getId().equals(project.getTeamId())) {
                return SaResult.error("只能选择当前团队的项目");
            }
            projectId = project.getId();
            if (Boolean.TRUE.equals(dto.getAssignAsProjectAdmin())) {
                assignAsProjectAdmin = 1;
            } else {
                Long roleId = dto.getProjectRoleId();
                if (roleId == null) {
                    roleId = defaultProjectMemberRoleId();
                    if (roleId == null) {
                        return SaResult.error("内置角色「项目成员」不存在，请先执行角色初始化脚本");
                    }
                } else {
                    Role role = roleMapper.selectById(roleId);
                    if (role == null) {
                        return SaResult.error("项目角色不存在");
                    }
                    if (!"TEMPLATE".equals(role.getScopeType())) {
                        return SaResult.error("只能分配自定义模板角色；项目管理员请选择「项目管理员」");
                    }
                    if (role.getScopeId() != null && !role.getScopeId().equals(project.getId().longValue())) {
                        return SaResult.error("不能分配其他项目的模板角色");
                    }
                }
                projectRoleId = roleId;
            }
            expireTime = parseExpireTime(dto.getExpireTime());
        }

        // 邀请有效期：未指定时默认 7 天，必须晚于当前时间
        Date inviteExpireAt = parseInviteExpireAt(dto.getExpireAt());

        TeamInvitation invitation = new TeamInvitation();
        invitation.setTeamId(team.getId());
        invitation.setInviterId(Long.valueOf(loginId));
        invitation.setInviteeId(invitee.getId());
        invitation.setProjectId(projectId);
        invitation.setProjectRoleId(projectRoleId);
        invitation.setAssignAsProjectAdmin(assignAsProjectAdmin);
        invitation.setExpireTime(expireTime);
        invitation.setExpireAt(inviteExpireAt);
        invitation.setStatus(STATUS_PENDING);
        if (teamInvitationMapper.insert(invitation) <= 0) {
            return SaResult.error("发送邀请失败");
        }

        User inviter = userMapper.selectById(Long.valueOf(loginId));
        applicationEventPublisher.publishEvent(new TeamInvitedEvent(
                this, team.getId(), invitation.getId(), Long.valueOf(loginId), invitee.getId(),
                team.getTeamName(), displayName(inviter, Long.valueOf(loginId))));

        Map<String, Object> data = new HashMap<>();
        data.put("invitationId", invitation.getId());
        data.put("inviteeName", displayName(invitee, invitee.getId()));
        return SaResult.ok("邀请已发送，等待对方接受").setData(data);
    }

    @Override
    public SaResult listMine(Integer status) {
        Long loginId = StpUtil.getLoginIdAsLong();
        if (status != null && (status < STATUS_PENDING || status > STATUS_EXPIRED)) {
            return SaResult.error("邀请状态不合法");
        }
        expireOverdueForInvitee(loginId);
        QueryWrapper<TeamInvitation> wrapper = new QueryWrapper<>();
        wrapper.eq("invitee_id", loginId);
        if (status != null) {
            wrapper.eq("status", status);
        }
        wrapper.orderByDesc("created_at").orderByDesc("id").last("LIMIT 100");
        List<TeamInvitation> invitations = teamInvitationMapper.selectList(wrapper);
        return SaResult.ok().setData(toVOList(invitations));
    }

    @Override
    public SaResult listSent(Integer status) {
        Long loginId = StpUtil.getLoginIdAsLong();
        if (status != null && (status < STATUS_PENDING || status > STATUS_EXPIRED)) {
            return SaResult.error("邀请状态不合法");
        }
        expireOverdueForInviter(loginId);
        QueryWrapper<TeamInvitation> wrapper = new QueryWrapper<>();
        wrapper.eq("inviter_id", loginId);
        if (status != null) {
            wrapper.eq("status", status);
        }
        wrapper.orderByDesc("created_at").orderByDesc("id").last("LIMIT 100");
        List<TeamInvitation> invitations = teamInvitationMapper.selectList(wrapper);
        return SaResult.ok().setData(toVOList(invitations));
    }

    @Override
    public SaResult pendingCount() {
        Long loginId = StpUtil.getLoginIdAsLong();
        // 先把已过期的待处理邀请标记为已过期，再统计
        UpdateWrapper<TeamInvitation> expireWrapper = new UpdateWrapper<>();
        expireWrapper.eq("invitee_id", loginId)
                .eq("status", STATUS_PENDING)
                .lt("expire_at", new Date())
                .set("status", STATUS_EXPIRED);
        teamInvitationMapper.update(null, expireWrapper);

        QueryWrapper<TeamInvitation> wrapper = new QueryWrapper<>();
        wrapper.eq("invitee_id", loginId).eq("status", STATUS_PENDING);
        return SaResult.ok().setData(teamInvitationMapper.selectCount(wrapper));
    }

    @Override
    @Transactional
    public SaResult accept(TeamInvitationActionDTO dto) {
        if (dto == null || dto.getId() == null) {
            return SaResult.error("缺少邀请id");
        }
        Long loginId = StpUtil.getLoginIdAsLong();
        TeamInvitation invitation = teamInvitationMapper.selectById(dto.getId());
        if (invitation == null) {
            return SaResult.error("邀请不存在");
        }
        if (!loginId.equals(invitation.getInviteeId())) {
            return SaResult.error("无权操作该邀请");
        }
        if (!Integer.valueOf(STATUS_PENDING).equals(invitation.getStatus())) {
            return SaResult.error("该邀请已处理");
        }
        if (isExpired(invitation)) {
            markExpired(invitation);
            return SaResult.error("邀请已过期，无法接受");
        }
        Team team = teamMapper.selectById(invitation.getTeamId());
        if (team == null) {
            return SaResult.error("团队不存在或已解散");
        }
        if (!Integer.valueOf(1).equals(team.getStatus())) {
            return SaResult.error("团队已被禁用，无法加入");
        }

        boolean alreadyMember = teamMemberExists(team.getId(), loginId);
        if (!alreadyMember) {
            TeamMember member = new TeamMember();
            member.setTeamId(team.getId().longValue());
            member.setUserId(loginId);
            member.setRoleId(defaultTeamMemberRoleId());
            member.setRole("team_member");
            member.setStatus(1);
            if (teamMemberMapper.insert(member) <= 0) {
                return SaResult.error("加入团队失败");
            }
            applicationEventPublisher.publishEvent(
                    new TeamUpdateEvent(this, 1, team.getId(), TeamChangeType.INSERT));
        }

        // 项目角色按邀请时配置落库；项目已被删除/移出团队时只加入团队，不阻塞接受
        boolean projectRoleApplied = true;
        if (invitation.getProjectId() != null) {
            projectRoleApplied = applyProjectRole(invitation, loginId);
        }

        invitation.setStatus(STATUS_ACCEPTED);
        invitation.setRespondedAt(new Date());
        if (teamInvitationMapper.updateById(invitation) <= 0) {
            throw new BusinessException("更新邀请状态失败");
        }

        Map<String, Object> data = new HashMap<>();
        data.put("teamId", team.getId());
        data.put("teamName", team.getTeamName());
        data.put("projectRoleApplied", projectRoleApplied);
        if (projectRoleApplied) {
            return SaResult.ok("已加入团队").setData(data);
        }
        return SaResult.ok("已加入团队，项目角色未自动分配，请联系团队管理员").setData(data);
    }

    @Override
    @Transactional
    public SaResult reject(TeamInvitationActionDTO dto) {
        if (dto == null || dto.getId() == null) {
            return SaResult.error("缺少邀请id");
        }
        Long loginId = StpUtil.getLoginIdAsLong();
        TeamInvitation invitation = teamInvitationMapper.selectById(dto.getId());
        if (invitation == null) {
            return SaResult.error("邀请不存在");
        }
        if (!loginId.equals(invitation.getInviteeId())) {
            return SaResult.error("无权操作该邀请");
        }
        if (!Integer.valueOf(STATUS_PENDING).equals(invitation.getStatus())) {
            return SaResult.error("该邀请已处理");
        }
        if (isExpired(invitation)) {
            markExpired(invitation);
            return SaResult.error("邀请已过期，无法拒绝");
        }
        invitation.setStatus(STATUS_REJECTED);
        invitation.setRespondedAt(new Date());
        if (teamInvitationMapper.updateById(invitation) <= 0) {
            return SaResult.error("拒绝邀请失败");
        }
        return SaResult.ok("已拒绝邀请");
    }

    @Override
    @Transactional
    public SaResult revoke(TeamInvitationActionDTO dto) {
        if (dto == null || dto.getId() == null) {
            return SaResult.error("缺少邀请id");
        }
        Long loginId = StpUtil.getLoginIdAsLong();
        TeamInvitation invitation = teamInvitationMapper.selectById(dto.getId());
        if (invitation == null) {
            return SaResult.error("邀请不存在");
        }
        // 邀请人本人可撤回；团队管理员也可以撤回本团队的邀请
        boolean isInviter = loginId.equals(invitation.getInviterId());
        boolean isTeamManager = permissionChecker.hasPermission(
                invitation.getTeamId(), String.valueOf(loginId), "team:member:manage");
        if (!isInviter && !isTeamManager) {
            return SaResult.error("无权撤回该邀请");
        }
        if (!Integer.valueOf(STATUS_PENDING).equals(invitation.getStatus())) {
            return SaResult.error("该邀请已处理，无法撤回");
        }
        if (isExpired(invitation)) {
            markExpired(invitation);
            return SaResult.error("邀请已过期，无需撤回");
        }
        invitation.setStatus(STATUS_REVOKED);
        invitation.setRespondedAt(new Date());
        if (teamInvitationMapper.updateById(invitation) <= 0) {
            return SaResult.error("撤回邀请失败");
        }
        return SaResult.ok("已撤回邀请");
    }

    /**
     * 待接受且已过期的邀请标记为已过期
     */
    private boolean isExpired(TeamInvitation invitation) {
        return Integer.valueOf(STATUS_PENDING).equals(invitation.getStatus())
                && invitation.getExpireAt() != null
                && !invitation.getExpireAt().after(new Date());
    }

    private void markExpired(TeamInvitation invitation) {
        invitation.setStatus(STATUS_EXPIRED);
        teamInvitationMapper.updateById(invitation);
    }

    /**
     * 列表查询前把当前用户已过期的待接受邀请落库为已过期，保证状态筛选准确
     */
    private void expireOverdueForInvitee(Long loginId) {
        UpdateWrapper<TeamInvitation> wrapper = new UpdateWrapper<>();
        wrapper.eq("invitee_id", loginId)
                .eq("status", STATUS_PENDING)
                .lt("expire_at", new Date())
                .set("status", STATUS_EXPIRED);
        teamInvitationMapper.update(null, wrapper);
    }

    private void expireOverdueForInviter(Long loginId) {
        UpdateWrapper<TeamInvitation> wrapper = new UpdateWrapper<>();
        wrapper.eq("inviter_id", loginId)
                .eq("status", STATUS_PENDING)
                .lt("expire_at", new Date())
                .set("status", STATUS_EXPIRED);
        teamInvitationMapper.update(null, wrapper);
    }

    private Date parseInviteExpireAt(String expireAt) {
        Date date;
        if (expireAt == null || expireAt.isBlank()) {
            date = new Date(System.currentTimeMillis() + INVITE_EXPIRE_MILLIS);
        } else {
            try {
                date = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(expireAt);
            } catch (ParseException e) {
                throw new BusinessException("邀请过期时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
            }
        }
        if (!date.after(new Date())) {
            throw new BusinessException("邀请过期时间必须晚于当前时间");
        }
        return date;
    }

    /**
     * 接受邀请时分配项目角色（邀请时已由团队管理员配置）
     */
    private boolean applyProjectRole(TeamInvitation invitation, Long inviteeId) {
        Project project = projectMapper.selectById(invitation.getProjectId());
        if (project == null || !invitation.getTeamId().equals(project.getTeamId())) {
            log.warn("邀请关联项目不存在或已不属于该团队，跳过项目角色分配，invitationId={}", invitation.getId());
            return false;
        }
        String operatorId = String.valueOf(invitation.getInviterId());
        if (Integer.valueOf(1).equals(invitation.getAssignAsProjectAdmin())) {
            SaResult result = projectMemberService.changeProjectOwner(project.getId(), inviteeId, operatorId);
            if (result.getCode() != 200) {
                log.warn("接受邀请时指定项目管理员失败，invitationId={}，msg={}", invitation.getId(), result.getMsg());
                return false;
            }
            return true;
        }
        Long roleId = invitation.getProjectRoleId() != null
                ? invitation.getProjectRoleId() : defaultProjectMemberRoleId();
        if (roleId == null) {
            log.warn("邀请关联的项目角色为空，跳过分配，invitationId={}", invitation.getId());
            return false;
        }
        SaResult result = projectMemberService.assignProjectRoleInternal(
                project.getId(), inviteeId, roleId, invitation.getExpireTime(), invitation.getInviterId());
        if (result.getCode() != 200) {
            log.warn("接受邀请时分配项目角色失败，invitationId={}，msg={}", invitation.getId(), result.getMsg());
            return false;
        }
        return true;
    }

    private boolean teamMemberExists(Integer teamId, Long userId) {
        QueryWrapper<TeamMember> wrapper = new QueryWrapper<>();
        wrapper.eq("team_id", teamId).eq("user_id", userId).eq("status", 1);
        return teamMemberMapper.selectCount(wrapper) > 0;
    }

    private Long defaultTeamMemberRoleId() {
        Role role = roleMapper.selectOne(new QueryWrapper<Role>()
                .eq("code", "team_member")
                .isNull("team_id")
                .last("LIMIT 1"));
        return role != null ? role.getId() : null;
    }

    private Long defaultProjectMemberRoleId() {
        Role role = roleMapper.selectOne(new QueryWrapper<Role>()
                .eq("code", "project_member")
                .eq("scope_type", "TEMPLATE")
                .isNull("team_id")
                .last("LIMIT 1"));
        return role != null ? role.getId() : null;
    }

    private Date parseExpireTime(String expireTime) {
        if (expireTime == null || expireTime.isBlank()) {
            return null;
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(expireTime);
        } catch (ParseException e) {
            throw new BusinessException("到期时间格式不正确，应为 yyyy-MM-dd HH:mm:ss");
        }
    }

    /**
     * 批量补齐团队/邀请人/项目/角色名称
     */
    private List<TeamInvitationVO> toVOList(List<TeamInvitation> invitations) {
        List<TeamInvitationVO> result = new ArrayList<>();
        if (invitations == null || invitations.isEmpty()) {
            return result;
        }
        Set<Integer> teamIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Integer> projectIds = new HashSet<>();
        Set<Long> roleIds = new HashSet<>();
        for (TeamInvitation invitation : invitations) {
            if (invitation.getTeamId() != null) {
                teamIds.add(invitation.getTeamId());
            }
            if (invitation.getInviterId() != null) {
                userIds.add(invitation.getInviterId());
            }
            if (invitation.getInviteeId() != null) {
                userIds.add(invitation.getInviteeId());
            }
            if (invitation.getProjectId() != null) {
                projectIds.add(invitation.getProjectId());
            }
            if (invitation.getProjectRoleId() != null) {
                roleIds.add(invitation.getProjectRoleId());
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
        Map<Long, User> userMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                if (user != null) {
                    userMap.put(user.getId(), user);
                }
            }
        }
        Map<Integer, Project> projectMap = new HashMap<>();
        if (!projectIds.isEmpty()) {
            for (Project project : projectMapper.selectBatchIds(projectIds)) {
                if (project != null) {
                    projectMap.put(project.getId(), project);
                }
            }
        }
        Map<Long, Role> roleMap = new HashMap<>();
        if (!roleIds.isEmpty()) {
            for (Role role : roleMapper.selectBatchIds(roleIds)) {
                if (role != null) {
                    roleMap.put(role.getId(), role);
                }
            }
        }

        for (TeamInvitation invitation : invitations) {
            TeamInvitationVO vo = new TeamInvitationVO();
            vo.setId(invitation.getId());
            vo.setTeamId(invitation.getTeamId());
            Team team = invitation.getTeamId() == null ? null : teamMap.get(invitation.getTeamId());
            vo.setTeamName(team != null ? team.getTeamName() : null);
            vo.setInviterId(invitation.getInviterId());
            vo.setInviterName(displayName(
                    invitation.getInviterId() == null ? null : userMap.get(invitation.getInviterId()),
                    invitation.getInviterId()));
            vo.setInviteeId(invitation.getInviteeId());
            vo.setInviteeName(displayName(
                    invitation.getInviteeId() == null ? null : userMap.get(invitation.getInviteeId()),
                    invitation.getInviteeId()));
            vo.setProjectId(invitation.getProjectId());
            Project project = invitation.getProjectId() == null ? null : projectMap.get(invitation.getProjectId());
            vo.setProjectName(project != null ? project.getProjectName() : null);
            vo.setProjectRoleId(invitation.getProjectRoleId());
            if (Integer.valueOf(1).equals(invitation.getAssignAsProjectAdmin())) {
                vo.setProjectRoleName("项目管理员");
            } else {
                Role role = invitation.getProjectRoleId() == null
                        ? null : roleMap.get(invitation.getProjectRoleId());
                vo.setProjectRoleName(role != null ? role.getName() : null);
            }
            vo.setAssignAsProjectAdmin(invitation.getAssignAsProjectAdmin());
            vo.setExpireTime(invitation.getExpireTime());
            vo.setExpireAt(invitation.getExpireAt());
            vo.setStatus(invitation.getStatus());
            vo.setCreatedAt(invitation.getCreatedAt());
            vo.setRespondedAt(invitation.getRespondedAt());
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
