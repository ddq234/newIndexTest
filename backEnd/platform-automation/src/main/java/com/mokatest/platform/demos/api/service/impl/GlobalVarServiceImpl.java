package com.mokatest.platform.demos.api.service.impl;

import cn.dev33.satoken.util.SaResult;
import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mokatest.platform.demos.api.domain.GlobalVar;
import com.mokatest.platform.demos.api.domain.dto.AddGlobalVarDTO;
import com.mokatest.platform.demos.api.mapper.GlobalVarMapper;
import com.mokatest.platform.demos.api.service.GlobalVarService;
import com.mokatest.platform.demos.config.saTokenConfig.TeamContextHolder;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * @author: JingLong
 * @description 针对表【global_var(全局参数表)】的数据库操作Service实现
 * @createDate 2026-04-03 11:16:56
 */
@Service
public class GlobalVarServiceImpl extends ServiceImpl<GlobalVarMapper, GlobalVar>
        implements GlobalVarService {

    @Resource
    private GlobalVarMapper globalVarMapper;

    @Override
    public SaResult saveOrUpdate(AddGlobalVarDTO addGlobalVarDTO) {
        if (addGlobalVarDTO == null) return SaResult.error("缺少参数");
        // 团队归属以服务端上下文为准，忽略前端传入的 teamId，防止越权写入其他团队
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");
        if (addGlobalVarDTO.getId() != null) {
            GlobalVar existing = globalVarMapper.selectById(addGlobalVarDTO.getId());
            if (existing == null) return SaResult.error("全局参数不存在");
            if (!teamId.equals(existing.getTeamId())) return SaResult.error("无权修改该团队的全局参数");
        }
        GlobalVar globalVar = new GlobalVar();
        BeanUtil.copyProperties(addGlobalVarDTO, globalVar);
        globalVar.setTeamId(teamId);
        return globalVarMapper.insertOrUpdate(globalVar) ? SaResult.ok("成功").setData(globalVar.getId()) : SaResult.error("失败");
    }

    @Override
    public SaResult getGlobalArgList(Integer teamId) {
        // 只允许读取当前请求上下文的团队；参数与上下文不一致直接拒绝，避免跨团队越权
        Integer ctxTeamId = TeamContextHolder.getTeamId();
        if (ctxTeamId == null) return SaResult.error("缺少团队上下文");
        if (teamId != null && !teamId.equals(ctxTeamId)) return SaResult.error("无权访问该团队的全局参数");
        QueryWrapper<GlobalVar> globalVarQueryWrapper = new QueryWrapper<>();
        globalVarQueryWrapper.eq("team_id", ctxTeamId);
        return SaResult.ok("成功").setData(globalVarMapper.selectList(globalVarQueryWrapper));
    }

    @Override
    @Transactional
    public SaResult deleteGlobalVar(Integer id) {
        if (id == null) return SaResult.error("缺少参数");
        Integer teamId = TeamContextHolder.getTeamId();
        if (teamId == null) return SaResult.error("缺少团队上下文");
        GlobalVar globalVar = globalVarMapper.selectById(id);
        if (globalVar == null) return SaResult.error("全局变量不存在");
        if (!teamId.equals(globalVar.getTeamId())) return SaResult.error("无权删除该团队的全局参数");
        globalVar.setDeletedAt(new Date());
        boolean success = globalVarMapper.deleteById(globalVar) > 0;
        return success ? SaResult.ok("删除成功") : SaResult.error("删除失败");
    }
}
