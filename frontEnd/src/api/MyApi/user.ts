import axios from 'axios';
import type {RouteRecordNormalized} from 'vue-router';
import {UserState} from '@/store/modules/user/types';
import {UserVO} from "@/types/vo/UserVO";
import {UserQueryDTO} from "@/types/dto/queryDTO/UserQueryDTO";

export interface LoginData {
    username: string;
    password: string;
    captchaId?: string;
    captchaCode?: string;
}

/** 图片验证码 */
export interface CaptchaData {
    captchaId: string;
    image: string;
}

export interface LoginRes {
    token: string;
}

/** 注册需要手机号 + 短信验证码 */
export interface RegisterData {
    username: string;
    password: string;
    phone: string;
    code: string;
}

/** 注册开关（由后端下发，避免前端重新打包） */
export interface AuthPublicConfig {
    registerEnabled: boolean;
    smsEnabled: boolean;
    smsProvider: string;
}

export function login(data: LoginData) {
    return axios.post<LoginRes>('/api/user/login', data);
}

/** 获取图片验证码（登录、注册发送短信前使用） */
export function getCaptcha() {
    return axios.get<CaptchaData>('/api/auth/captcha');
}

export function logout() {
    return axios.post<LoginRes>('/api/user/logout');
}

export function register(registerData: RegisterData) {
    return axios.post<LoginRes>('/api/user/register', registerData);
}

/** 查询注册/短信开关：决定登录页是否显示注册入口 */
export function getAuthPublicConfig() {
    return axios.get<AuthPublicConfig>('/api/auth/public-config');
}

/** 发送注册验证码（需图片验证码，60 秒内同一手机号只能发一次） */
export function sendSmsCode(data: { phone: string; captchaId: string; captchaCode: string }) {
    return axios.post('/api/auth/sms/send', data);
}

export function getUserInfo() {
    return axios.post<UserState>('/api/user/getInfo');
}

export function getMenuList() {
    return axios.post<RouteRecordNormalized[]>('/api/user/menu');
}

export function updateUserInfo(user: UserState) {
    return axios.post<boolean>('/api/user/updateUserInfo', user);
}

export function updatePassword(data: { oldPassword: string, newPassword: string }) {
    return axios.post<boolean>('/api/user/updatePwd', null, {
        params: {
            oldPwd: data.oldPassword,
            newPwd: data.newPassword
        }
    });
}

export function getUserList() {
    return axios.post<UserVO[]>('/api/user/getUserList');
}

/**
 * 获取当前登录用户的个人码（用于团队邀请）
 */
export function getMyUserCode() {
    return axios.get<string>('/api/user/myCode');
}

/**
 * 分页获取用户列表
 */
export function getUserListByPage(queryDto:UserQueryDTO){
    return axios.post<UserVO[]>('/api/user/getUserListByPage',queryDto);
}

/**
 * 超管新建用户
 */
export function adminCreateUser(data: {
    username: string;
    password?: string;
    nickname?: string;
    email?: string;
    phone?: string;
}) {
    return axios.post('/api/user/adminCreateUser', data);
}

/**
 * 超管重置用户密码
 */
export function adminResetPwd(data: { userId: number; newPassword?: string }) {
    return axios.post('/api/user/adminResetPwd', data);
}

/**
 * 超管启用/禁用用户（禁用后无法登录，现有会话立即失效）
 */
export function updateUserStatus(userId: number, status: number) {
    return axios.post('/api/user/updateUserStatus', null, {
        params: { userId, status },
    });
}

/**
 * 上传头像
 */
export function uploadAvatar(file: File) {
    const formData = new FormData();
    formData.append('file', file);
    return axios.post<string>('/api/user/uploadAvatar', formData, {
        headers: {
            'Content-Type': 'multipart/form-data',
        },
    });
}

