-- 团队邀请：过期时间 + 撤回状态
-- 1) 新增邀请过期时间（注意区分 expire_time：项目角色到期时间）
alter table team_invitation
    add column expire_at datetime null comment '邀请过期时间，超过后不可接受/拒绝' after expire_time;

-- 历史待处理邀请默认 7 天有效期（当前没有历史数据时无影响）
update team_invitation
set expire_at = date_add(created_at, interval 7 day)
where expire_at is null;

-- 2) 状态扩展：3-已撤回，4-已过期
alter table team_invitation
    modify column status tinyint default 0 not null comment '状态：0-待接受，1-已接受，2-已拒绝，3-已撤回，4-已过期';
