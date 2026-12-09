-- 登录/注册安全加固：失败次数限流表
-- 规则：同一 IP 登录失败 10 次封禁 3 小时；注册短信验证码输错 10 次封禁注册 3 小时。
-- 图片验证码保存在进程内存（2 分钟、一次性），重启后自动失效，无需落库。
create table if not exists auth_rate_limit
(
    id            bigint auto_increment comment '主键'
        primary key,
    scope         varchar(20)                              not null comment '场景：LOGIN-登录，REGISTER-注册',
    ip            varchar(64)                              not null comment '客户端IP',
    fail_count    int          default 0                   not null comment '窗口内失败次数',
    window_start  datetime                                 null comment '失败计数窗口开始时间',
    blocked_until datetime                                 null comment '封禁截止时间',
    updated_at    datetime     default CURRENT_TIMESTAMP   null on update CURRENT_TIMESTAMP comment '更新时间',
    constraint uk_auth_scope_ip
        unique (scope, ip)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci
    comment '登录/注册失败次数限流';
