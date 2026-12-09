-- 个人团队升级为正式团队：审批申请表
-- 背景：升级不再由用户直接生效，改为提交申请 + 超级管理员审批；
--      同时个人团队解散保护依赖该表（团队解散时自动驳回待审批申请）。
create table if not exists team_upgrade_request
(
    id            bigint auto_increment comment '主键'
        primary key,
    team_id       int                                  not null comment '个人团队ID',
    applicant_id  bigint                               not null comment '申请人用户ID',
    team_name     varchar(255)                         not null comment '申请升级后的团队名称',
    description   varchar(255)                         null comment '申请升级后的团队描述',
    status        tinyint    default 0                 not null comment '状态：0-待审批，1-已通过，2-已驳回',
    reviewer_id   bigint                               null comment '审批人用户ID',
    review_remark varchar(255)                         null comment '审批意见/驳回原因',
    reviewed_at   datetime                             null comment '审批时间',
    created_at    datetime   default CURRENT_TIMESTAMP null comment '申请时间',
    updated_at    datetime   default CURRENT_TIMESTAMP null on update CURRENT_TIMESTAMP comment '更新时间',
    key idx_upgrade_team_status (team_id, status),
    key idx_upgrade_status_created (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
    comment '个人团队升级为正式团队的审批申请';
