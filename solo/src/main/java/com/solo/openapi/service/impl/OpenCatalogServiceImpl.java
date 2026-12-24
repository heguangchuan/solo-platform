package com.solo.openapi.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.solo.gb28181.entity.GbDevice;
import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbPlatformShare;
import com.solo.gb28181.mapper.GbDeviceChannelMapper;
import com.solo.gb28181.mapper.GbDeviceMapper;
import com.solo.gb28181.mapper.GbPlatformShareMapper;
import com.solo.openapi.constant.OpenApiErrorCode;
import com.solo.openapi.exception.OpenApiException;
import com.solo.openapi.response.OpenDeviceChannelsResponse;
import com.solo.openapi.service.OpenCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OpenCatalogServiceImpl implements OpenCatalogService {

    private final GbDeviceMapper deviceMapper;
    private final GbDeviceChannelMapper channelMapper;
    private final GbPlatformShareMapper shareMapper;

    @Override
    public GbDevice deviceDetail(String deviceId) {
        GbDevice device = deviceMapper.selectOne(new LambdaQueryWrapper<GbDevice>()
                .eq(GbDevice::getDeviceId, deviceId));
        if (device == null) {
            throw new OpenApiException(OpenApiErrorCode.DEVICE_NOT_FOUND, "设备不存在: " + deviceId);
        }
        return device;
    }

    @Override
    public List<Long> resolveDeviceIds(Collection<String> deviceCodes) {
        if (deviceCodes == null || deviceCodes.isEmpty()) {
            return List.of();
        }
        List<String> codes = deviceCodes.stream()
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return List.of();
        }
        List<GbDevice> devices = deviceMapper.selectList(new LambdaQueryWrapper<GbDevice>()
                .in(GbDevice::getDeviceId, codes));
        Map<String, Long> idByCode = devices.stream()
                .collect(Collectors.toMap(GbDevice::getDeviceId, GbDevice::getId, (first, ignored) -> first));
        List<Long> ids = new ArrayList<>(codes.size());
        for (String code : codes) {
            Long id = idByCode.get(code);
            if (id == null) {
                throw new OpenApiException(OpenApiErrorCode.DEVICE_NOT_FOUND, "设备不存在: " + code);
            }
            ids.add(id);
        }
        return ids;
    }

    @Override
    public GbDeviceChannel channelDetail(String channelId, String deviceId) {
        GbDeviceChannel channel = resolveChannel(deviceId, channelId);
        // SIP 密码属于内部凭证，不对外返回
        channel.setPassword(null);
        return channel;
    }

    @Override
    public OpenDeviceChannelsResponse deviceChannels(String deviceId) {
        if (!StringUtils.hasText(deviceId)) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "设备编码不能为空");
        }
        if (deviceMapper.selectOne(new LambdaQueryWrapper<GbDevice>()
                .eq(GbDevice::getDeviceId, deviceId)) == null) {
            throw new OpenApiException(OpenApiErrorCode.DEVICE_NOT_FOUND, "设备不存在: " + deviceId);
        }
        OpenDeviceChannelsResponse response = new OpenDeviceChannelsResponse();
        response.setDeviceId(deviceId);
        // 只取编码与状态两个轻量字段；级联设备下通道量可能上万，不返回整实体
        List<GbDeviceChannel> channels = channelMapper.selectList(new LambdaQueryWrapper<GbDeviceChannel>()
                .select(GbDeviceChannel::getChannelId, GbDeviceChannel::getStatus)
                .eq(GbDeviceChannel::getDeviceId, deviceId));
        for (GbDeviceChannel channel : channels) {
            if (StringUtils.hasText(channel.getChannelId())) {
                response.getChannels().add(new OpenDeviceChannelsResponse.Item(
                        channel.getChannelId(), channel.getStatus()));
            }
        }
        return response;
    }

    @Override
    public GbDeviceChannel resolveChannel(String deviceId, String channelId) {
        GbDeviceChannel channel = findRealChannel(deviceId, channelId);
        if (channel == null) {
            channel = findSharedChannel(channelId);
        }
        if (channel == null) {
            throw new OpenApiException(OpenApiErrorCode.RESOURCE_NOT_FOUND, "通道不存在: " + channelId);
        }
        return channel;
    }

    private GbDeviceChannel findRealChannel(String deviceId, String channelId) {
        if (StringUtils.hasText(deviceId)) {
            return channelMapper.selectOne(new LambdaQueryWrapper<GbDeviceChannel>()
                    .eq(GbDeviceChannel::getChannelId, channelId)
                    .eq(GbDeviceChannel::getDeviceId, deviceId));
        }
        List<GbDeviceChannel> channels = channelMapper.selectList(new LambdaQueryWrapper<GbDeviceChannel>()
                .eq(GbDeviceChannel::getChannelId, channelId));
        if (channels.size() > 1) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID,
                    "通道编码在多个设备下存在，请携带 deviceId 参数: " + channelId);
        }
        return channels.isEmpty() ? null : channels.getFirst();
    }

    /**
     * 推送码只在共享撞码时分配，且不收回，同一通道跨多个上级复用同一码，因此要按 resourceId 去重。
     * 设备按推送码定位时，以推送码为准，忽略请求里的 deviceId。
     */
    private GbDeviceChannel findSharedChannel(String channelId) {
        List<Long> resourceIds = shareMapper.selectList(new LambdaQueryWrapper<GbPlatformShare>()
                        .eq(GbPlatformShare::getExposedCode, channelId)
                        .select(GbPlatformShare::getResourceId))
                .stream()
                .map(GbPlatformShare::getResourceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (resourceIds.size() > 1) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID,
                    "推送码对应多个通道，无法定位: " + channelId);
        }
        if (resourceIds.isEmpty()) {
            return null;
        }
        GbDeviceChannel channel = channelMapper.selectById(resourceIds.getFirst());
        if (channel != null) {
            channel.setExposedCode(channelId);
        }
        return channel;
    }
}
