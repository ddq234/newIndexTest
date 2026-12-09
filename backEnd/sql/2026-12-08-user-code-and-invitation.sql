-- 个人码 + 团队邀请
-- 背景：邀请成员不再暴露全量用户列表，团队管理员凭被邀请人的唯一个人码发送邀请，
--      对方在「团队邀请」中接受后才加入团队，拒绝则不加入。

-- 1. 用户个人码（唯一，随机 8-10 位；历史用户先回填再建唯一索引）
alter table user
    add column user_code varchar(16) null comment '个人码（唯一，用于团队邀请）' after role;

update user
set user_code = concat('U', upper(substring(replace(uuid(), '-', ''), 1, 9)))
where user_code is null
   or user_code = '';

alter table user
    add unique index uk_user_code (user_code);

-- 2. 团队邀请表
create table if not exists team_invitation
(
    id                      bigint auto_increment comment '主键'
        primary key,
    team_id                 int                                  not null comment '团队ID',
    inviter_id              bigint                               not null comment '邀请人用户ID',
    invitee_id              bigint                               not null comment '被邀请人用户ID',
    project_id              int                                  null comment '接受邀请后同时加入的项目ID',
    project_role_id         bigint                               null comment '接受邀请后分配的项目角色ID',
    assign_as_project_admin tinyint    default 0                 not null comment '是否在对方接受后指定为项目管理员：0-否，1-是',
    expire_time             datetime                             null comment '项目角色到期时间，NULL 表示永久',
    status                  tinyint    default 0                 not null comment '状态：0-待接受，1-已接受，2-已拒绝',
    responded_at            datetime                             null comment '接受/拒绝时间',
    created_at              datetime   default CURRENT_TIMESTAMP null comment '邀请时间',
    updated_at              datetime   default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP comment '更新时间',
    key idx_invitation_invitee_status (invitee_id, status),
    key idx_invitation_team_status (team_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
    comment '团队邀请（个人码邀请 + 对方接受/拒绝）';
