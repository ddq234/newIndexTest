package com.mokatest.platform.demos.api.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mokatest.platform.demos.ai.util.AesCryptoUtil;
import com.mokatest.platform.demos.api.domain.Environment;
import com.mokatest.platform.demos.api.domain.dto.AddEnvDTO;
import com.mokatest.platform.demos.api.domain.requestModel.DataBaseParameter;
import com.mokatest.platform.demos.api.domain.vo.DbTestResult;
import com.mokatest.platform.demos.api.mapper.EnvironmentMapper;
import com.mokatest.platform.demos.api.service.ConnectionPoolManager;
import com.mokatest.platform.demos.api.service.EnvironmentService;
import com.mokatest.platform.demos.config.saTokenConfig.TeamContextHolder;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author: JingLong
 * @description 针对表【environment(环境配置表)】的数据库操作Service实现
 * @createDate 2026-04-03 11:16:56
 */
@Service
public class EnvironmentServiceImpl extends ServiceImpl<EnvironmentMapper, Environment>
        implements EnvironmentService {

    /** 返回给前端的数据库密码占位符；原样回传表示未修改，保存时沿用旧密码 */
    private static final String PASSWORD_MASK = "******";

    @Resource
    private EnvironmentMapper environmentMapper;

    @Resource
    private ConnectionPoolManager connectionPoolManager;

    @Override
    public SaResult saveOrUpdate(AddEnvDTO addEnvDTO) {
        if (addEnvDTO == null) return SaResult.error("缺少参数");
        // 团队归属以服务端上下文为准，忽略前端传入的 teamId，防止越权写入其他团队
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");

        Environment existing = null;
        if (addEnvDTO.getId() != null) {
            existing = environmentMapper.selectById(addEnvDTO.getId());
            if (existing == null) return SaResult.error("环境不存在");
            if (!teamId.equals(existing.getTeamId())) return SaResult.error("无权修改该团队的环境");
            addEnvDTO.setUpdateTime(new Date());
            addEnvDTO.setUpdateUserId(StpUtil.getLoginIdAsInt());
        } else {
            addEnvDTO.setCreateTime(new Date());
            addEnvDTO.setCreateUserId(StpUtil.getLoginIdAsInt());
        }

        Environment environment = new Environment();
        BeanUtil.copyProperties(addEnvDTO, environment);
        environment.setTeamId(teamId);
        // 数据库密码统一加密存储；回传的掩码或空密码表示未修改，沿用库中旧值
        environment.setDbs(normalizeDbsForSave(addEnvDTO.getDbs(), existing));
        return environmentMapper.insertOrUpdate(environment) ? SaResult.ok().setData(environment.getId()) : SaResult.error();
    }

    @Override
    public SaResult getEnvList(Integer teamId) {
        // 只允许读取当前请求上下文的团队；参数与上下文不一致直接拒绝，避免跨团队越权
        Integer ctxTeamId = TeamContextHolder.getTeamId();
        if (ctxTeamId == null) return SaResult.error("缺少团队上下文");
        if (teamId != null && !teamId.equals(ctxTeamId)) return SaResult.error("无权访问该团队的环境");

        QueryWrapper<Environment> environmentQueryWrapper = new QueryWrapper<>();
        environmentQueryWrapper.eq("team_id", ctxTeamId);
        List<Environment> list = environmentMapper.selectList(environmentQueryWrapper);
        list.forEach(this::maskDbs);
        return SaResult.ok().setData(list);
    }

    @Override
    public SaResult copy(Integer targetId) {
        if (targetId == null) return SaResult.error("缺少目标id");
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");

        Environment environment = environmentMapper.selectById(targetId);
        if (environment == null) return SaResult.error("目标环境不存在");
        if (!teamId.equals(environment.getTeamId())) return SaResult.error("无权复制该团队的环境");

        environment.setTeamId(teamId);
        environment.setEnvName(environment.getEnvName() + "_副本");
        environment.setId(null);
        environment.setCreateUserId(StpUtil.getLoginIdAsInt());
        environment.setCreateTime(new Date());
        environment.setUpdateTime(null);
        environment.setUpdateUserId(null);
        // 复制时顺带把历史明文密码迁移为密文
        environment.setDbs(normalizeDbsForSave(environment.getDbs(), environment));
        int insert = environmentMapper.insert(environment);
        if (insert <= 0) {
            return SaResult.error("复制失败");
        }
        return SaResult.ok("复制成功").setData(environment.getId());
    }

    @Override
    @Transactional
    public SaResult deleteEnv(Integer id) {
        if (id == null) return SaResult.error("缺少参数");
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");

        Environment environment = environmentMapper.selectById(id);
        if (environment == null) return SaResult.error("环境不存在");
        if (!teamId.equals(environment.getTeamId())) return SaResult.error("无权删除该团队的环境");

        environment.setDeletedAt(new Date());
        boolean success = environmentMapper.deleteById(environment) > 0;
        return success ? SaResult.ok("删除成功") : SaResult.error("删除失败");
    }

    @Override
    public SaResult testDbConnection(DataBaseParameter param, Integer envId) {
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");
        if (param == null) return SaResult.error("缺少数据库连接参数");

        String password = param.getPassword();
        boolean masked = PASSWORD_MASK.equals(password);
        if (masked || isBlank(password)) {
            // 前端不回传真实密码：掩码/空密码时从已保存的环境配置里取（仅限当前团队的库）
            DataBaseParameter saved = resolveSavedDb(param, envId, teamId);
            if (saved != null && !isBlank(saved.getPassword())) {
                param.setPassword(saved.getPassword());
            } else if (masked) {
                return SaResult.error("无法获取已保存的密码，请重新输入");
            }
        }
        DbTestResult result = connectionPoolManager.testConnection(param);
        return SaResult.ok().setData(result);
    }

    /**
     * 从已保存的环境中查找与入参对应的数据库连接，仅允许访问当前团队的环境。
     * 优先按连接名匹配；连接被改名时回退按 地址+端口+库名+用户名 匹配。
     */
    private DataBaseParameter resolveSavedDb(DataBaseParameter param, Integer envId, Integer teamId) {
        if (envId == null) return null;
        Environment env = environmentMapper.selectById(envId);
        if (env == null || !teamId.equals(env.getTeamId())) return null;
        List<DataBaseParameter> dbs = env.getDbs();
        if (dbs == null || dbs.isEmpty()) return null;

        if (param.getName() != null) {
            for (DataBaseParameter db : dbs) {
                if (db != null && param.getName().equals(db.getName())) {
                    return db;
                }
            }
        }
        for (DataBaseParameter db : dbs) {
            if (db == null) continue;
            if (eq(db.getIp(), param.getIp())
                    && eq(db.getPort(), param.getPort())
                    && eq(db.getDbName(), param.getDbName())
                    && eq(db.getUserName(), param.getUserName())) {
                return db;
            }
        }
        return null;
    }

    /**
     * 保存前处理数据库密码：
     *   - 掩码/空密码沿用旧值（按连接名匹配，改名时回退按位置匹配）；
     *   - 明文密码加密后存储；
     *   - 已是密文的保持不变，避免重复加密；
     *   - 历史明文在此过程中被顺带迁移为密文。
     */
    private List<DataBaseParameter> normalizeDbsForSave(List<DataBaseParameter> incoming, Environment existing) {
        if (incoming == null) return null;
        List<DataBaseParameter> oldList = existing != null && existing.getDbs() != null
                ? existing.getDbs() : new ArrayList<>();
        Map<String, String> oldByName = new HashMap<>();
        for (DataBaseParameter db : oldList) {
            if (db != null && db.getName() != null) {
                oldByName.put(db.getName(), db.getPassword());
            }
        }

        List<DataBaseParameter> result = new ArrayList<>();
        for (int i = 0; i < incoming.size(); i++) {
            DataBaseParameter db = incoming.get(i);
            if (db == null) continue;
            String password = db.getPassword();
            if (isBlank(password) || PASSWORD_MASK.equals(password.trim())) {
                String old = oldByName.get(db.getName());
                if (old == null && i < oldList.size() && oldList.get(i) != null) {
                    old = oldList.get(i).getPassword();
                }
                db.setPassword(encryptIfNeeded(old));
            } else {
                db.setPassword(encryptIfNeeded(password));
            }
            result.add(db);
        }
        return result;
    }

    /**
     * 读取环境时对数据库密码打码，接口响应中不再出现真实密码。
     */
    private void maskDbs(Environment env) {
        if (env == null || env.getDbs() == null) return;
        for (DataBaseParameter db : env.getDbs()) {
            if (db != null && !isBlank(db.getPassword())) {
                db.setPassword(PASSWORD_MASK);
            }
        }
    }

    /**
     * 明文加密；已是密文（decrypt 能解出不同内容）或为空则原样返回。
     */
    private String encryptIfNeeded(String password) {
        if (password == null || password.isEmpty() || PASSWORD_MASK.equals(password)) {
            return password;
        }
        String decrypted = AesCryptoUtil.decrypt(password);
        if (!password.equals(decrypted)) {
            return password;
        }
        return AesCryptoUtil.encrypt(password);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }
}
