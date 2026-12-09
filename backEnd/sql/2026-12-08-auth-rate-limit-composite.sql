-- 登录/注册限流升级：IP+用户名（注册为 IP+手机号）精确层 + IP 兜底层
-- 旧数据的 scope 只有 LOGIN/REGISTER（纯 IP），迁移为 LOGIN_IP/REGISTER_IP，保留正在生效的封禁。

alter table auth_rate_limit
    add column subject varchar(100) not null default '' comment '精确层对象：登录=用户名，注册=手机号；IP兜底层为空' after ip;

update auth_rate_limit
set scope = concat(scope, '_IP')
where scope in ('LOGIN', 'REGISTER');

alter table auth_rate_limit
    drop index uk_auth_scope_ip;

alter table auth_rate_limit
    add unique index uk_auth_scope_ip_subject (scope, ip, subject);
