package com.solo.gb28181.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.solo.common.ServiceException;
import com.solo.gb28181.config.Gb28181Properties;
import com.solo.gb28181.entity.GbParentPlatform;
import com.solo.gb28181.entity.GbPlatformGroup;
import com.solo.gb28181.mapper.GbPlatformGroupMapper;
import com.solo.gb28181.sip.SipLayer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.support.TransactionTemplate;
import com.solo.gb28181.mapper.GbParentPlatformMapper;
import com.solo.gb28181.request.GbParentPlatformPageRequest;
import com.solo.gb28181.service.GbParentPlatformService;
import com.solo.gb28181.service.PlatformRegisterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class GbParentPlatformServiceImpl extends ServiceImpl<GbParentPlatformMapper, GbParentPlatform> implements GbParentPlatformService {

    private final PlatformRegisterService platformRegisterService;

    private final Gb28181Properties sip;
    private final ObjectProvider<SipLayer> sipLayer;
    private final GbPlatformGroupMapper groupMapper;
    private final TransactionTemplate transactions;

    private void ensureDefaultGroup(Long platformId) {
        String id = sip.getId();
        if (id == null || !id.matches("[0-9]{20}")) {
            throw new ServiceException("本平台国标编码必须为20位数字");
        }
        String code = id.substring(0, 10) + "216" + id.substring(13);
        if (groupMapper.exists(new LambdaQueryWrapper<GbPlatformGroup>()
                .eq(GbPlatformGroup::getPlatformId, platformId)
                .eq(GbPlatformGroup::getCode, code))) {
            return;
        }
        String ip = sip.getIp();
        if (ip == null || ip.isBlank() || ip.contains(",") || "0.0.0.0".equals(ip)) {
            ip = sipLayer.getObject().getLocalIp(null);
        }
        if (ip == null || ip.isBlank()) {
            throw new ServiceException("请配置本平台 SIP 服务器 IP");
        }
        GbPlatformGroup root = new GbPlatformGroup();
        root.setPlatformId(platformId);
        root.setParentId(0L);
        root.setCode(code);
        root.setName(ip.trim() + ":" + sip.getPort());
        groupMapper.insert(root);
    }

    @Override
    public Page<GbParentPlatform> pageQuery(GbParentPlatformPageRequest request) {
        LambdaQueryWrapper<GbParentPlatform> wrapper = new LambdaQueryWrapper<>();
        if (request.getName() != null && !request.getName().isBlank()) {
            wrapper.like(GbParentPlatform::getName, request.getName());
        }
        if (request.getServerGbId() != null && !request.getServerGbId().isBlank()) {
            wrapper.like(GbParentPlatform::getServerGbId, request.getServerGbId());
        }
        if (request.getEnabled() != null) {
            wrapper.eq(GbParentPlatform::getEnabled, request.getEnabled());
        }
        wrapper.orderByDesc(GbParentPlatform::getCreateTime);

        return page(new Page<>(request.getPage(), request.getPageSize()), wrapper);
    }

    @Override
    public void create(GbParentPlatform entity) {
        if (entity.getServerGbId() == null || entity.getServerGbId().isBlank()) {
            throw new ServiceException("上级平台国标编码不能为空");
        }
        if (entity.getServerGbId().length() != 20) {
            throw new ServiceException("上级平台国标编码必须为20位");
        }
        boolean dup = lambdaQuery().eq(GbParentPlatform::getServerGbId, entity.getServerGbId()).exists();
        if (dup) {
            throw new ServiceException("上级平台国标编码已存在：" + entity.getServerGbId());
        }
        entity.setId(null);
        if (entity.getEnabled() == null) {
            entity.setEnabled(1);
        }
        // 新增时状态默认离线
        entity.setStatus(0);
        transactions.executeWithoutResult(tx -> {
            save(entity);
            ensureDefaultGroup(entity.getId());
        });
        log.info("[上级平台] 新增配置: serverGbId={} name={}", entity.getServerGbId(), entity.getName());
        platformRegisterService.register(entity);
    }

    @Override
    public void updatePlatform(GbParentPlatform entity) {
        GbParentPlatform exist = getById(entity.getId());
        if (exist == null) {
            throw new ServiceException("上级平台不存在");
        }
        // serverGbId 不可改（关联注册身份基准）
        entity.setServerGbId(exist.getServerGbId());
        transactions.executeWithoutResult(tx -> {
            if (!updateById(entity)) throw new ServiceException("上级平台更新失败");
            ensureDefaultGroup(entity.getId());
        });
        log.info("[上级平台] 编辑配置: serverGbId={}", exist.getServerGbId());
        platformRegisterService.register(entity);
    }

    @Override
    public void deleteBatch(List<Long> ids) {
        removeByIds(ids);
        log.info("[上级平台] 批量删除: ids={}", ids);
    }
}
