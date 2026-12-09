import axios from "axios";
import {Team} from "@/types/domain/Team";

export function getTeamList() {
    return axios.get<Team[]>('/api/team/getTeamList');
}

/**
 * 当前用户实际加入的团队（超管也只看自己加入的，个人中心「我的团队」使用）
 */
export function getMyTeams() {
    return axios.get<Team[]>('/api/team/myTeams');
}


export function createTeam(team: Team) {
    return axios.post('/api/team/createTeam', team);
}

export function updateTeam(team: Team) {
    return axios.post('/api/team/updateTeam', team);
}

/**
 * 提交/修改个人团队升级申请（需超级管理员审批）
 */
export function applyTeamUpgrade(data: {
    teamId: string | number;
    teamName: string;
    description?: string;
}) {
    return axios.post('/api/team/upgrade/apply', data);
}

/**
 * 查询当前用户对指定团队的最新升级申请
 */
export function getMyUpgradeRequest(teamId: string | number) {
    return axios.get('/api/team/upgrade/my', {params: {teamId}});
}

/**
 * 超级管理员查看升级申请列表
 */
export function getUpgradeRequestList(status?: number) {
    return axios.get('/api/team/upgrade/list', {params: status == null ? {} : {status}});
}

/**
 * 超级管理员通过升级申请
 */
export function approveUpgradeRequest(data: {
    id: number;
    teamId?: number;
    remark?: string;
}) {
    return axios.post('/api/team/upgrade/approve', data);
}

/**
 * 超级管理员驳回升级申请
 */
export function rejectUpgradeRequest(data: {
    id: number;
    teamId?: number;
    remark: string;
}) {
    return axios.post('/api/team/upgrade/reject', data);
}

/**
 * 解散团队（逻辑删除）
 */
export function deleteTeam(teamId: string | number) {
    return axios.post(`/api/team/deleteTeam/${teamId}`);
}

/**
 * 按个人码邀请成员（对方接受后才加入团队）
 */
export function inviteTeamMember(data: {
    teamId: string | number;
    userCode: string;
    assignProjectRole?: boolean;
    projectId?: number;
    projectRoleId?: number;
    assignAsProjectAdmin?: boolean;
    expireTime?: string;
    expireAt?: string;
}) {
    return axios.post('/api/team/invitation/invite', data);
}

/**
 * 我收到的团队邀请
 */
export function getMyInvitations(status?: number) {
    return axios.get('/api/team/invitation/mine', {
        params: status == null ? {} : {status}
    });
}

/**
 * 我发出的团队邀请
 */
export function getSentInvitations(status?: number) {
    return axios.get('/api/team/invitation/sent', {
        params: status == null ? {} : {status}
    });
}

/**
 * 我收到的待接受邀请数量
 */
export function getMyInvitationCount() {
    return axios.get('/api/team/invitation/pendingCount');
}

/**
 * 接受团队邀请
 */
export function acceptInvitation(data: {id: number; teamId?: number}) {
    return axios.post('/api/team/invitation/accept', data);
}

/**
 * 拒绝团队邀请
 */
export function rejectInvitation(data: {id: number; teamId?: number}) {
    return axios.post('/api/team/invitation/reject', data);
}

/**
 * 撤回团队邀请
 */
export function revokeInvitation(data: {id: number; teamId?: number}) {
    return axios.post('/api/team/invitation/revoke', data);
}

/**
 * 获取团队成员列表
 */
export function getTeamMembers(teamId: string | number) {
    return axios.get(`/api/team/members/${teamId}`);
}

/**
 * 修改成员角色
 */
export function updateTeamMemberRole(data: { teamId: string | number; userId: string | number; roleId: number }) {
    return axios.post('/api/team/member/updateRole', data);
}

/**
 * 移除团队成员
 */
export function removeTeamMember(data: { teamId: string | number; userId: string | number }) {
    return axios.post('/api/team/member/remove', data);
}

/**
 * 启用/禁用团队成员
 */
export function updateTeamMemberStatus(data: { teamId: string | number; userId: string | number; status: number }) {
    return axios.post('/api/team/member/updateStatus', data);
}