-- ============================================
-- 注册短信验证码
-- 1) 新增 sms_code 表（验证码落库，项目未引入 Redis）
-- 2) user.phone 加唯一索引（注册时手机号唯一；NULL 不参与唯一约束）
-- 可重复执行
-- ============================================

create table if not exists sms_code
(
    id          bigint unsigned auto_increment comment '主键ID'
        primary key,
    phone       varchar(20)                         not null comment '手机号',
    code        varchar(10)                         not null comment '验证码',
    scene       varchar(32) default 'register'      not null comment '业务场景：register-注册',
    expire_at   datetime                            not null comment '过期时间',
    used        tinyint     default 0               not null comment '是否已使用：0-未使用，1-已使用',
    attempts    int         default 0               not null comment '已输错次数',
    ip          varchar(64)                         null comment '请求发送的客户端IP',
    create_time datetime    default CURRENT_TIMESTAMP not null comment '创建时间',
    key idx_phone_scene (phone, scene),
    key idx_create_time (create_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci comment '短信验证码';

set @idx_exists := (select count(*)
                    from information_schema.statistics
                    where table_schema = database()
                      and table_name = 'user'
                      and index_name = 'uniq_phone');
set @ddl := if(@idx_exists = 0, 'alter table user add unique key uniq_phone (phone)', 'select 1');
prepare stmt from @ddl;
execute stmt;
deallocate prepare stmt;
