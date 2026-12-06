package com.solo.openapi.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.solo.gb28181.config.Gb28181Properties;
import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbParentPlatform;
import com.solo.gb28181.entity.GbPlatform;
import com.solo.gb28181.entity.GbPlatformGroup;
import com.solo.gb28181.mapper.GbPlatformGroupMapper;
import com.solo.gb28181.request.GbPlatformGroupSaveRequest;
import com.solo.gb28181.response.GbLocalPlatformInfo;
import com.solo.gb28181.service.CatalogShareService;
import com.solo.gb28181.service.GbDeviceChannelService;
import com.solo.gb28181.service.GbParentPlatformService;
import com.solo.gb28181.service.GbPlatformService;
import com.solo.gb28181.service.PlatformGroupService;
import com.solo.openapi.auth.RequireScope;
import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.constant.OpenApiErrorCode;
import com.solo.openapi.exception.OpenApiException;
import com.solo.openapi.request.OpenCascadeGroupRequest;
import com.solo.openapi.request.OpenCascadeIdRequest;
import com.solo.openapi.request.OpenCascadeShareRemoveRequest;
import com.solo.openapi.request.OpenCascadeShareSaveRequest;
import com.solo.openapi.response.OpenCascadeShareResult;
import com.solo.openapi.support.OpenApiContextHolder;
import com.solo.openapi.web.OpenApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 级联平台开放 API。
 *
 * <p>分页查询、分组树查询由 Matrix 自己的数据库提供，这里只保留底座专属能力：
 * SIP 身份、上下级注册配置、推送分组变更、共享关系变更和目录主动推送。
 * 跨系统定位一律用国标编码，双方数据库主键各自独立、不要求一致。</p>
 */
@Tag(name = "开放API-级联平台", description = "上下级平台配置、推送分组与共享通道管理")
@RestController
@RequestMapping("/open-api/v1/cascade")
@RequiredArgsConstructor
public class OpenCascadeController {

    private final GbParentPlatformService parentPlatformService;
    private final GbPlatformService platformService;
    private final PlatformGroupService platformGroupService;
    private final CatalogShareService catalogShareService;
    private final GbDeviceChannelService channelService;
    private final GbPlatformGroupMapper groupMapper;
    private final Gb28181Properties gb28181Properties;

    @Operation(summary = "本平台国标身份")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_READ, name = OpenApiConstants.SCOPE_NAME_CASCADE_READ)
    @PostMapping("/local-info")
    public OpenApiResult<GbLocalPlatformInfo> localInfo(HttpServletRequest request) {
        GbLocalPlatformInfo info = new GbLocalPlatformInfo();
        info.setId(gb28181Properties.getId());
        info.setDomain(gb28181Properties.getDomain());
        info.setIp(gb28181Properties.getIp());
        info.setPort(gb28181Properties.getPort());
        info.setPassword(gb28181Properties.getPassword());
        info.setRegisterExpires(gb28181Properties.getRegisterExpires());
        return OpenApiResult.success(info, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "新增上级平台")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/parent/save")
    public OpenApiResult<Void> parentSave(
            @Valid @RequestBody GbParentPlatform platform, HttpServletRequest request) {
        parentPlatformService.create(platform);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "修改上级平台")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/parent/update")
    public OpenApiResult<Void> parentUpdate(
            @Valid @RequestBody GbParentPlatform platform, HttpServletRequest request) {
        platform.setId(requireParent(platform.getServerGbId()).getId());
        parentPlatformService.updatePlatform(platform);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除上级平台")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/parent/delete")
    public OpenApiResult<Void> parentDelete(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        parentPlatformService.deleteBatch(List.of(requireParent(req.getPlatformCode()).getId()));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "新增下级接入登记")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/child/save")
    public OpenApiResult<Void> childSave(
            @Valid @RequestBody GbPlatform platform, HttpServletRequest request) {
        platformService.createByManual(platform);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "修改下级接入登记")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/child/update")
    public OpenApiResult<Void> childUpdate(
            @Valid @RequestBody GbPlatform platform, HttpServletRequest request) {
        platform.setId(requireChild(platform.getPlatformId()).getId());
        platformService.updateByManual(platform);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除下级接入登记")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_WRITE, name = OpenApiConstants.SCOPE_NAME_CASCADE_WRITE)
    @PostMapping("/child/delete")
    public OpenApiResult<Void> childDelete(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        platformService.deleteBatch(List.of(requireChild(req.getPlatformCode()).getId()));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "新建推送分组")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/group/save")
    public OpenApiResult<Void> groupSave(
            @Valid @RequestBody OpenCascadeGroupRequest req, HttpServletRequest request) {
        GbParentPlatform parent = requireParent(req.getPlatformCode());
        platformGroupService.createGroup(parent.getId(), groupRequest(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "修改推送分组")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/group/update")
    public OpenApiResult<Void> groupUpdate(
            @Valid @RequestBody OpenCascadeGroupRequest req, HttpServletRequest request) {
        GbParentPlatform parent = requireParent(req.getPlatformCode());
        GbPlatformGroup target = requireGroup(parent.getId(), req.getGroupCode());
        platformGroupService.updateGroup(parent.getId(), target.getId(), groupRequest(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除推送分组")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/group/delete")
    public OpenApiResult<Void> groupDelete(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        GbParentPlatform parent = requireParent(req.getPlatformCode());
        platformGroupService.deleteGroup(parent.getId(), requireGroup(parent.getId(), req.getGroupCode()).getId());
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "批量挂载通道")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/share/add")
    public OpenApiResult<OpenCascadeShareResult> shareAdd(
            @Valid @RequestBody OpenCascadeShareSaveRequest req, HttpServletRequest request) {
        ShareTarget target = requireShareTarget(req.getPlatformCode(), req.getGroupCode());
        int added = catalogShareService.addShares(target.parentId, target.groupId,
                resolveChannelIds(req.getResourceCodes()));
        return OpenApiResult.success(OpenCascadeShareResult.added(added), OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "卸载单个通道")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/share/remove")
    public OpenApiResult<OpenCascadeShareResult> shareRemove(
            @Valid @RequestBody OpenCascadeShareRemoveRequest req, HttpServletRequest request) {
        ShareTarget target = requireShareTarget(req.getPlatformCode(), req.getGroupCode());
        boolean removed = catalogShareService.removeShare(target.parentId, target.groupId,
                resolveChannelId(req.getResourceCode()));
        return OpenApiResult.success(OpenCascadeShareResult.removed(removed ? 1 : 0),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "清空分组挂载")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/share/clear")
    public OpenApiResult<OpenCascadeShareResult> shareClear(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        ShareTarget target = requireShareTarget(req.getPlatformCode(), req.getGroupCode());
        return OpenApiResult.success(OpenCascadeShareResult.cleared(
                        catalogShareService.clearShares(target.parentId, target.groupId)),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "清空平台全部挂载")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/share/clear-all")
    public OpenApiResult<OpenCascadeShareResult> shareClearAll(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        int cleared = catalogShareService.clearAllSharesByPlatform(requireParent(req.getPlatformCode()).getId());
        return OpenApiResult.success(OpenCascadeShareResult.cleared(cleared), OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "挂载全部未挂载通道")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/share/add-all")
    public OpenApiResult<OpenCascadeShareResult> shareAddAll(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        ShareTarget target = requireShareTarget(req.getPlatformCode(), req.getGroupCode());
        return OpenApiResult.success(OpenCascadeShareResult.added(
                        catalogShareService.addAllUnmounted(target.parentId, target.groupId)),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "主动推送目录")
    @RequireScope(value = OpenApiConstants.SCOPE_CASCADE_SHARE, name = OpenApiConstants.SCOPE_NAME_CASCADE_SHARE)
    @PostMapping("/catalog/push")
    public OpenApiResult<Void> pushCatalog(
            @Valid @RequestBody OpenCascadeIdRequest req, HttpServletRequest request) {
        catalogShareService.pushCatalog(requireParent(req.getPlatformCode()).getId());
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    /* ---------------- 编码解析 ---------------- */

    private GbPlatformGroupSaveRequest groupRequest(OpenCascadeGroupRequest req) {
        GbPlatformGroupSaveRequest save = new GbPlatformGroupSaveRequest();
        save.setName(req.getName());
        save.setCode(req.getCode());
        String parentCode = req.getParentCode();
        if (parentCode == null || parentCode.isBlank() || "0".equals(parentCode)) {
            save.setParentId(0L);
        } else {
            save.setParentId(requireGroup(requireParent(req.getPlatformCode()).getId(), parentCode).getId());
        }
        return save;
    }

    private GbParentPlatform requireParent(String code) {
        GbParentPlatform entity = parentPlatformService.lambdaQuery()
                .eq(GbParentPlatform::getServerGbId, code).one();
        if (entity == null) throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "上级平台不存在：" + code);
        return entity;
    }

    private GbPlatform requireChild(String code) {
        GbPlatform entity = platformService.lambdaQuery().eq(GbPlatform::getPlatformId, code).one();
        if (entity == null) throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "下级平台不存在：" + code);
        return entity;
    }

    private GbPlatformGroup requireGroup(Long parentId, String code) {
        GbPlatformGroup entity = groupMapper.selectOne(new LambdaQueryWrapper<GbPlatformGroup>()
                .eq(GbPlatformGroup::getPlatformId, parentId)
                .eq(GbPlatformGroup::getCode, code));
        if (entity == null) throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "推送分组不存在：" + code);
        return entity;
    }

    private ShareTarget requireShareTarget(String platformCode, String groupCode) {
        GbParentPlatform parent = requireParent(platformCode);
        return new ShareTarget(parent.getId(), requireGroup(parent.getId(), groupCode).getId());
    }

    private record ShareTarget(Long parentId, Long groupId) {
    }

    /** 用国标编码换底座通道主键；跨库时编码才是稳定标识 */
    private List<Long> resolveChannelIds(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "通道编码不能为空");
        }
        List<GbDeviceChannel> channels = channelService.lambdaQuery()
                .in(GbDeviceChannel::getChannelId, codes)
                .eq(GbDeviceChannel::getParental, 0)
                .list();
        Map<String, Long> idByCode = channels.stream()
                .collect(Collectors.toMap(GbDeviceChannel::getChannelId, GbDeviceChannel::getId, (a, b) -> a,
                        java.util.LinkedHashMap::new));
        return codes.stream().map(code -> {
            Long id = idByCode.get(code);
            if (id == null) {
                throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "底座不存在通道：" + code);
            }
            return id;
        }).toList();
    }

    private Long resolveChannelId(String code) {
        return resolveChannelIds(List.of(code)).get(0);
    }
}
