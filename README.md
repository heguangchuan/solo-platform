<div align="center">

# Solo 视频监控平台

**基于 GB/T 28181-2016 国标的轻量级视频监控接入与流媒体管理平台**

自研 SIP 协议栈接入国标设备 · ZLMediaKit 流媒体分发 · 国标级联 · 现代化管理控制台

<br/>

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![JDK](https://img.shields.io/badge/JDK-21+-orange.svg)](https://adoptium.net/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-42b883.svg)](https://vuejs.org/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.7-3178c6.svg)](https://www.typescriptlang.org/)
[![ZLMediaKit](https://img.shields.io/badge/ZLMediaKit-integrated-7d5aFF.svg)](https://github.com/ZLMediaKit/ZLMediaKit)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-ff69b4.svg)]()

**仓库地址**：[Gitee（主仓库）](https://gitee.com/heguangchuan/solo-platform) · [GitHub（镜像，同步更新）](https://github.com/heguangchuan/solo-platform)

</div>

---

### 写在前面

最近很忙啊  没时间更新了  手里的相机有限  有人一起参与吗  后面的计划大概是多实例之类的........    语音对讲还没调通啊,5555555555555...............

Solo 是一套**开箱即用**的国标视频监控平台：从设备注册鉴权、目录同步、实时点播、录像回放下载、云台控制，到多级平台级联、多流媒体节点负载均衡，覆盖 GB/T 28181 全链路。后端采用 Java 21 + Spring Boot 4 全新自研，代码结构清晰、注释完整、无历史包袱；前端提供现代化的 shadcn 风格管理控制台。

```
设备/平台(GB28181)
      │  SIP(UDP/TCP) :5060
      ▼
┌─────────────────────────────┐
│   Solo Platform（后端）      │
│  注册鉴权 · 目录 · 点播信令   │
│  回放下载 · 云台 · 报警 · 级联 │
└───────────┬─────────────────┘
            │ REST + Hook
            ▼
┌─────────────────────────────┐
│   ZLMediaKit（流媒体节点）    │  ──► HTTP-FLV / WS-FLV / HLS / WebRTC
│  收流 · 转封装 · 分发 · 录像  │
└───────────┬─────────────────┘
            ▼
   MySQL / PostgreSQL · Redis
```

## 界面截图

以下截图均来自真实环境（一楼测试真机 + EasyGBD 模拟设备），更多页面可本地启动后浏览。

### 工作台首页

设备 / 通道 / 流媒体节点运行总览，实时会话状态一目了然。

![工作台首页](img/dashboard.jpg)

### 国标设备管理

设备注册状态、在线 / 离线、网络地址、最近心跳一目了然，点击任意设备在右侧检视器中查看详情。

![国标设备列表](img/gb-device-list.jpg)

### 通道管理

按设备分组管理所有国标通道，支持通道名称、编码、云台类型、数据来源等多维度筛选。

![国标通道列表](img/gb-channel-list.jpg)

### 云端录像中心

ZLM 本地落盘，平台登记文件位置并签发限时访问链接，按设备 / 通道 / 时间 / 状态多维检索，在线播放与下载。

![云端录像中心](img/gb-cloud-record.jpg)

### 国标级联

支持上级平台与下级平台双向级联：作为下级向上级注册共享目录，作为上级接入下级平台并订阅目录变化。

![国标级联平台](img/gb-cascade-platform.jpg)

### 报警中心

统一接收设备报警事件（移动侦测、视频遮挡、硬盘满等），按时间 / 设备 / 报警类型过滤查询。

![报警中心](img/gb-alarm-center.jpg)

### 流媒体节点管理

多 ZLMediaKit 节点统一管理，支持在线状态、心跳检测、负载均衡调度。

![流媒体节点管理](img/media-server.jpg)

### 拉流代理

一键拉取外部 RTSP / RTMP / FLV / HLS 流到平台分发，自动转封装输出多协议播放地址。

![拉流代理](img/media-stream-proxy.jpg)

### 推流管理

第三方推流接入与授权管理，支持 RTMP 推流实时监控与鉴权。

![推流管理](img/media-stream-push.jpg)

### ONVIF 设备接入

自动发现与手动添加 ONVIF 协议设备，自动探测 RTSP 流地址并转封装分发，支持鉴权配置。

![ONVIF 设备管理](img/onvif-device.jpg)

> 此外还提供 **移动轨迹（GPS）**、**云台控制（含预置位 / 巡航）**、**录像回放与倍速下载** 等功能模块，可本地启动后逐一体验。

## 定位与边界

Solo 定位为**视频能力底座（中台）**：专注把 GB/T 28181 设备接入与流媒体分发封装成稳定、标准化的 **REST API + 标准播放地址（HTTP-FLV / WS-FLV / HLS / WebRTC）**，供上层业务系统集成。它是一个"能力提供方"，而不是一个开箱即用的行业业务成品。

**平台提供（底座职责内）**

- 设备注册鉴权、目录同步、实时点播、录像回放 / 下载、云台控制、报警事件、GPS 移动位置、语音广播、国标级联
- 多流媒体节点负载均衡、拉流代理、推流鉴权
- 用户与登录认证等基础支撑能力

**平台不做（由业务系统自行实现）**

- **监控大屏、电子地图打点 / 轨迹可视化**等呈现层
- **多画面分屏、电视墙、分组轮巡**等播放编排
- **录像计划编排与保留策略**：由业务系统实现，平台仅提供开始录制 / 停止录制 / 查询录制态的 OpenAPI
- 人脸识别、客流统计、智能分析等行业业务逻辑
- 面向具体客户的业务流程与页面定制

> 业务系统无需关心 SIP 信令与设备差异，直接调用平台接口获取播放地址、订阅报警 / 状态事件即可完成自身业务闭环。

## 功能特性

### 视频监控（GB/T 28181 国标）

- **设备接入**：SIP 注册 Digest 鉴权（配置密码时校验用户名、realm、请求 URI、平台签发的 nonce 与响应摘要，鉴权失败不修改设备状态；nonce 有效期 5 分钟，密码留空为仅限隔离测试环境的开放模式）、心跳保活、在线状态实时维护（Redis TTL + 定时对账）
- **通道目录**：注册后自动拉取 Catalog，分片合并入库，支持超大目录；设备信息（厂商/型号/固件）自动同步
- **实时点播**：主/子码流切换，UDP / TCP 被动 / TCP 主动三档收流；HTTP-FLV / WS-FLV / HLS / WebRTC 多协议播放；播放地址携带绑定节点、流和协议的限时签名令牌；按需拉流（无观看自动断流节能）
- **历史回放**：录像检索、时间轴回放、暂停 / 续播 / 拖动 / 倍速（SIP INFO + MANSRTSP）
- **录像下载**：DOWNLOAD INVITE 倍速下载，MP4 由 ZLM 本地落盘，平台签发限时链接下载
- **云端录像**：通过控制台或 OpenAPI 开始 / 停止录制，MP4 切片由 ZLM 本地落盘并经 hook 登记；云端录像中心支持按设备 / 通道 / 时间 / 状态检索、在线回放、限时链接下载、保留期自动清理；录像归属独立于 INVITE 会话，停止后的尾片回调仍能正常登记
- **云台控制**：八方向 + 变倍 + 聚焦 + 光圈 + 雨刷；预置位管理；巡航路线（巡航点编排、速度/停留时间、启停）；拉框放大/缩小（画面上直接框选）、看守位（预置位面板内设置）
- **设备控制**：布防 / 撤防、报警复位、设备本地录像开关、强制关键帧、远程重启（重启单独授权）
- **报警中心**：报警落库、历史查询与前端处置闭环
- **移动位置**：GPS 位置上报解析、事件总线、轨迹点异步落库、历史轨迹查询与保留期清理
- **语音广播**：浏览器麦克风经 WebRTC 实时喊话，平台发广播通知后接收设备反向 INVITE，音频按设备协商的 PCMA/PS 载荷裸 RTP 推送给设备放音；兼容反向 INVITE 不带 Subject 的设备（如海康），UDP / TCP 主动 / TCP 被动三种传输自适应
- **主动检测**：设备存活 fire-and-forget 探测，三态回调校准在线状态

### 国标级联

- **作为上级**：下级平台禁用名单管理（设备与下级平台默认自由注册，仅在名单登记且禁用的国标 ID 会在 SIP 入口拦截），下级注册后视为设备接入，通道目录自动入库、按周期发起目录订阅并自动续期，可直接点播 / 回放下级通道
- **作为下级**：注册保活到上级平台（401 Digest 应答、掉线自动重注册），资源共享目录树勾选推送，响应上级 Catalog / DeviceInfo / DeviceStatus 查询（分片）；接收上级目录 / 移动位置 / 报警订阅（SUBSCRIBE）并维护订阅状态，目录变化、GPS 位置、报警均主动 NOTIFY 推送、支持手动主动推送；被上级点播时经 ZLM sendRtp 主动推流；上级 DeviceControl 控制指令（PTZ 云台 / 布防 / 报警复位 / 录像 / 强制关键帧 / 远程启动 / 拉框放大缩小 / 看守位）经共享校验后透传给真实设备

### 流媒体（ZLMediaKit 集成）

- **多节点负载均衡**：Redis ZSet 按活跃流数智能选点，SSRC 池 Redis 化，多实例部署安全
- **拉流代理**：外部 RTSP/RTMP 流拉入 ZLM 转推，启停管理、播放地址自动生成
- **推流管理**：推流只读视角 + 推流方 token 鉴权，僵尸流自动对账清理
- **自动点播**：持有有效播放令牌的地址被访问但流不存在时自动补发 INVITE；无令牌、错误令牌、过期令牌和跨目标令牌均拒绝播放且不会触发 INVITE
- **播放访问控制**：`wt` 绑定媒体节点、app、stream、schema、传输 protocol（FLV）和有效期，所有环境默认拒绝无有效凭证的播放；HLS m3u8 与直播分片均通过 hook 校验，级联和平台内部 reader 按精确活动会话授权

### 用户与登录认证

- 用户列表、新建、编辑、启停、删除和导出，不区分角色权限；新建用户必须设置初始密码
- 密码使用 BCrypt（随机 salt 内嵌于哈希），旧 MD5 用户成功登录后自动升级；修改密码后旧双 Token 立即失效
- JWT 双 Token 登录、当前用户资料与修改密码；首次登录强制改密由后端限制，不依赖前端弹窗
- 登录按用户名 + 可信客户端 IP 限流，禁用 / 删除账号时撤销令牌，并防止禁用或删除当前账号及最后一个可用账号；请求参数统一校验并进行 XSS 消毒

### ONVIF 模块

ONVIF 摄像头维护与实时点播，手写 SOAP（dom4j + Java 21 HttpClient），无 JAX-WS 历史包袱。

## 前端说明

前端代码位于本仓库 `solo-console/` 目录：Vue 3.5 + TypeScript + Vite 6 + Tailwind CSS 4 + shadcn-vue (reka-ui) + Pinia，现代极简风格，覆盖国标设备/通道/级联、点播回放、云端录像、流媒体节点、拉流代理、推流、ONVIF、开放 API 应用与调用日志、用户管理、个人中心等能力，开发端口 `5173`。

## 技术栈

| 端 | 技术 |
|---|---|
| 后端 | Spring Boot 4.1 · Java 21 · MyBatis-Plus 3.5 · JAIN-SIP · jjwt · dom4j · JSch |
| 前端 | Vue 3.5 · TypeScript 5.7 · Vite 6 · Tailwind CSS 4 · shadcn-vue / reka-ui · Pinia · xterm.js · Jessibuca / mpegts.js |
| 基础设施 | MySQL 8 / PostgreSQL · Redis 6+ · ZLMediaKit |

## 快速开始

### 获取代码

```bash
git clone https://gitee.com/heguangchuan/solo-platform.git
cd solo-platform
```

> GitHub 镜像仓库：<https://github.com/heguangchuan/solo-platform>，与 Gitee 同步更新，国内环境建议优先使用 Gitee。

### 环境要求

- JDK 21+、Maven 3.8+、Node.js 18+、Redis 6+
- MySQL 8+ 或 PostgreSQL（二选一，初始化脚本与后端 profile 须保持一致）
- ZLMediaKit（视频功能必需，可用 Docker 部署）

### 1. 初始化数据库

全新部署一个脚本装完（用户 + 国标 + ONVIF + 开放 API + 语音播报）。**两个脚本都会重建全部表，仅用于全新部署，已有数据请先备份。**

**PostgreSQL**：脚本不会自动创建数据库，先建库再执行：

```bash
psql -U postgres -c "CREATE DATABASE solo_db"
psql -U postgres -d solo_db -f sql/PostgreSQL_solo_db.sql
```

**MySQL**：脚本自动创建 `solo_db` 并设置 `utf8mb4`：

```bash
mysql -uroot -p < sql/MySQL_solo_db.sql
```

### 2. 配置并启动后端

`solo/src/main/resources/application.yaml` 当前设置 `spring.profiles.active: local`，实际连接信息位于对应 profile 文件：

- MySQL 本地调试（默认）：编辑 `application-local.yaml`。
- PostgreSQL 本地调试：将 active profile 改为 `pg`，再编辑 `application-pg.yaml`。
- 其他环境：复制所需 profile 文件，按实际部署环境修改连接信息和国标参数，并将 active profile 改为对应名称。

在对应 profile 文件中检查以下配置：

- `project.*`：平台、数据库、Redis 和 ZLM 的部署地址。
- `spring.datasource` / `spring.data.redis`：数据库与 Redis 连接，须与所选数据库匹配。
- `gb28181.*`：SIP 端口（默认 5060）、平台国标编码、域、注册密码。**生产环境必须设置 `gb28181.password`，留空会进入不校验身份的开放模式。**
- `media.*`：ZLM 节点地址 / 密钥 / 点播超时 / SSRC 段，以及下述强制播放鉴权配置。

播放访问控制在 `pg`、`local`、`mock` 和自定义 profile 中都强制开启，没有环境关闭开关：

```yaml
media:
  play-auth:
    # 建议生产显式配置至少 32 字节的独立随机密钥；留空时兼容回退到 jwt.secret
    secret: ${MEDIA_PLAY_AUTH_SECRET:}
    # 只限制每次播放发起时令牌是否有效，已建立的连接不会到期即断
    token-ttl-seconds: 7200
  view-record:
    # 只控制观看审计落库，不影响播放鉴权
    enabled: true
```

多实例必须共用相同的播放密钥。旧版仅绑定 stream 的令牌和裸播放地址不能用于新起播放；地址过期或重连失败后，重新调用原点播/播放地址 API 获取完整新 URL，不要手工复制或修改 `wt`。

profile 中的 `JWT_SECRET` 默认值仅供本机调试。**生产环境必须显式设置独立随机密钥**（至少 32 字节，并在重启、多实例间保持不变）：

```bash
export JWT_SECRET='请替换为至少 32 字节的随机密钥'
cd solo && mvn spring-boot:run
```

`pg` / `local` 默认服务端口为 `8080`，SIP 同时监听 UDP/TCP `5060`；其他自定义 profile 以各自文件为准。启动后等待 ZLM hook 回调。

### 3. 配置并启动 ZLMediaKit

仓库提供一份开箱参考配置 [zlm/config.ini](zlm/config.ini)，复制到 ZLM 的配置目录（与 `MediaServer` 可执行文件同级的 `conf/`）后按需修改三处：

- **Hook 回调地址**：以 `on_stream_changed` 为例，完整写法为 `http://solo.com:8080/api/hook/on_stream_changed?secret=solo`；请将 `solo.com` 改为后端实际可达地址（本地联调可在 hosts 中把 `solo.com` 指向后端 IP），其余 `on_*` 事件同理。**secret 必须作为 URL 查询参数（`?secret=`）带上**，且与本文件 `[api].secret`、后端 `media.hook-secret`（统一 `solo`）三者一致，否则后端 `checkSecret` 会拒绝回调。`on_play`、`on_stream_not_found`、`on_http_access` 是强制播放鉴权链路，部署时不得置空；`on_rtsp_realm` 保持为空，避免 RTSP 专属鉴权绕过 `on_play`。HTTP/WS-FLV 的强制区分优先使用 `on_play` 上报的 `protocol` 字段；旧版 ZLM 缺少该字段时，只在签名有效的 HTTP/WS-FLV 候选目标间匹配，节点、app、流、schema 和有效期等其他绑定维度不放宽。
- **API 密钥**：`[api].secret` 须与后端媒体节点的 `secret` 一致（示例值 `solo`，生产环境请更换）。
- **节点标识**：`[general].mediaServerId`（示例 `zlmediakit-local`）须与后端媒体节点的 `server-id` 完全一致。

关键端口（需与后端媒体节点配置、防火墙放行对应）：

| 端口 | 用途 |
|---|---|
| `8088` | HTTP API / HTTP-FLV / WS-FLV / HLS |
| `554` | RTSP |
| `1935` | RTMP |
| `8000` | WebRTC（TCP/UDP） |
| `10000` | RTP 代理端口（国标 PS 流转发） |
| `9000` | SRT |

> 另需保证 ZLM 所在机器安装了 ffmpeg（示例中 `[ffmpeg].bin=/usr/bin/ffmpeg`，Linux 路径；Windows 请改为实际路径）。

### 4. 启动前端（两种方式，并存）

**方式一：一体化打包（单 jar，推荐部署用）**

前端构建已通过 `frontend-maven-plugin` 集成进 Maven 打包流程，产物打进 jar 的 `classpath:/static`，部署只需要一个 jar：

```bash
cd solo && mvn package -DskipTests
```

启动后直接访问后端端口即为控制台（以 local 为例 `http://localhost:8080`），无需单独部署前端。首次打包会自动下载 Node 22（走 npmmirror 镜像）并执行 `npm install + npm run build`；只想打后端时追加 `-Dfrontend.skip=true`。

Windows cmd 下建议先切 UTF-8 再启动，避免日志中文乱码：

```cmd
chcp 65001 && java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar solo\target\solo-0.0.1-SNAPSHOT.jar
```

后端托管前端时外部目录优先：工作目录附近存在 `solo-console/dist`（含 `index.html`）则直接伺服它，IDE 里跑后端时前端改完 `npm run build` 后刷新页面即可，无需重启；不存在时回落 jar 内产物。也可用 `solo.console-dir` 显式指定构建目录路径。

**方式二：前后端分离开发（热更新）**

```bash
cd solo-console && npm install && npm run dev
```

访问 `http://127.0.0.1:5173`。`/api` 代理目标位于 `solo-console/vite.config.ts`，当前已指向本机后端 `http://localhost:8080`，本地联调无需额外修改。

两种方式并存：日常使用看 `8080`（后端单进程），前端开发调试看 `5173`。本地体验账号 `admin / admin123`，首次登录必须修改初始密码；生产环境请使用独立随机密码。

### 5. 接入摄像头

将国标设备（海康/大华/宇视等）的 SIP 服务器指向部署机 `IP:5060`，协议 ID 填当前生效 profile 中的 `gb28181.id`，域填 `gb28181.domain`。设备注册成功后平台自动拉取通道目录，即可点播。

**注册鉴权：**

- 生产环境在 `gb28181.password` 设置平台级统一注册密码，设备／下级平台的注册密码必须与其一致。当前不支持按设备分别设置 SIP 密码。
- 配置密码后，首次 REGISTER 返回 401 属于正常 Digest 挑战流程；设备随后携带摘要重新注册，平台会校验设备 ID、realm、请求 URI、nonce 和响应摘要，注册与注销都需通过鉴权。
- 平台签发的 nonce 保存在 Redis，有效期 5 分钟。设备持续收到 401 时，优先检查设备 ID、SIP 域、注册密码及设备 Digest 兼容性；鉴权失败不会改写设备地址或在线状态，也不会注销现有会话。
- `gb28181.password` 留空表示不挑战、不校验的开放模式，**仅限网络隔离的测试环境使用，不能作为生产配置**。

> **重启后端不会中断正在播放的流**：ZLM 和设备之间的 RTP 推流跟后端进程无关。启动时会把 Redis 里残留的会话逐个探活：ZLM 上流还在的原样接管，停止/回放控制照常可用；流已经没了、承载节点不在了，或者下载任务这类进程内状态续不上的，才会清掉。

## 项目结构

```
solo-platform/
├── solo/                  # Spring Boot 后端（端口 8080）
│   └── src/main/java/com/solo/
│       ├── system/        # 用户 / 登录认证
│       ├── gb28181/       # 国标 SIP 协议栈与设备/级联/回放/云台业务
│       ├── media/         # ZLM 客户端 / Hook / SSRC 池 / 拉流代理 / 推流
│       ├── onvif/         # ONVIF 摄像头
│       ├── openapi/       # 开放 API（HMAC 签名鉴权 / 应用管理 / 实时点播 / 调用审计）
│       ├── aop/           # 登录限流
│       └── config/        # JWT / Redis / MyBatis-Plus / 安全头
├── openapi/               # 第三方对接资料（对接指南 README.md / Bruno 前置签名脚本）
├── solo-console/          # Vue 3 控制台（Vite + Tailwind + shadcn-vue，端口 5173）
├── zlm/                   # ZLMediaKit config.ini 示例（hook / 端口 / 录像参考配置）
└── sql/                   # MySQL / PostgreSQL 首次部署合并脚本（会重建全部表）
```


## 国标不计划实现清单

> 记录 GB/T 28181 标准中有定义、但本项目不计划实现的能力，并说明原因。
> 后续有新的决策可继续补充到本表。

| 功能 | 说明 | 未实现原因 |
|---|---|---|
| 配置查询与下发(DeviceConfig) | 远程查询或修改设备视频参数、OSD、网络、云台等配置 | 各厂商差异大、兼容性差；远程改网络/端口风险高 |
| ConfigDownload 配置下载 | 下载设备完整配置文件，用于备份/恢复/克隆 | 各厂商 schema 不兼容、跨品牌无法复用 |
| Query/Alarm 报警查询 | 平台主动向设备查询历史报警记录 | 报警靠 Notify 推送、平台已有报警库 |
| 报警主动订阅 | 平台主动向设备发起报警订阅，约定有效期和上报方式 | 明确不做。主流设备默认 Notify 即能收到 |

## 路线图

### 已完成

- [x] 设备注册鉴权 / 目录同步 / 实时点播 / 录像回放下载 / 云台（预置位 + 巡航）
- [x] 报警落库、历史查询与处置
- [x] GPS 移动位置落库、历史轨迹查询与保留期清理（轨迹可视化由业务系统实现）
- [x] 国标级联（作为上级 / 作为下级，目录共享、订阅推送、被点播推流、上级 DeviceControl 透传）
- [x] 云台拉框缩放 / 看守位（后端接口 + 前端入口）
- [x] 多 ZLM 节点负载均衡 / SSRC Redis 化 / 拉流代理 / 推流鉴权
- [x] ONVIF 摄像头接入与点播
- [x] 用户管理、登录认证与当前用户管理
- [x] **云端录像中心**：MP4 切片由 ZLM 本地落盘，hook 登记元数据，设备 / 通道 / 时间 / 状态检索、在线回放、限时链接下载、保留期自动清理、停止后尾片登记
- [x] **语音广播**：网页麦克风 WebRTC 喊话，广播通知 + 设备反向 INVITE，裸 PCMA/PS 推流放音，UDP/TCP 自适应
- [x] **开放 API**：第三方 HMAC-SHA256 签名鉴权接入，应用授权 / IP 白名单 / 限流 / 换钥过渡期 / 调用审计日志，已开放实时点播接口
- [x] 全新 shadcn 风格控制台（`solo-console/`，Vue 3 + Tailwind + shadcn-vue）

### 规划中

- [ ] **语音对讲**：广播基础上的双向语音（设备音频回传网页侧播放）
- [ ] **云端录像截图抓拍**：录像封面图 / 时间点抓拍
- [ ] **数据库迁移**：引入 Flyway/Liquibase，提供生产平滑升级路径
- [ ] **集群高可用**：下载任务 / 订阅状态分布式化，支持多副本部署

## 开放 API 对接指南（第三方）

平台将 GB/T 28181 能力封装为标准 REST 接口（HMAC-SHA256 请求签名，无登录态），第三方业务系统无需关心 SIP 信令与设备差异即可完成集成。

| 项目 | 说明 |
|---|---|
| 当前开放能力 | 设备/通道详情、设备状态检测、实时点播、历史回放、录像查询、云端录制控制、云台控制 |
| 鉴权方式 | HMAC-SHA256 请求签名，无登录态 |
| 响应格式 | 统一信封 `code` / `message` / `data` / `requestId` |
| 配套工具 | [`openapi/pre-script.js`](openapi/pre-script.js)（Bruno 自动签名） |

**完整对接文档**：[`openapi/README.md`](openapi/README.md)

包含申请凭证、请求约定、签名算法、响应与错误码、逐接口说明与调用示例、Bruno / curl 快速调通、对接注意事项。

> 接口清单按 scope 归组，创建应用时授予对应 scope 后即可调用；各接口的请求参数、响应示例与调用示例统一在 [`openapi/README.md`](openapi/README.md) 第 5 节维护。

## 致谢与署名声明

本项目的 GB/T 28181 协议实现在架构设计与领域命名上参考了开源项目 [WVP-GB28181-pro](https://github.com/648540858/wvp-GB28181-pro)（MIT License，Copyright © 2020 swwhaha）：

- 参考范围仅限于协议处理分层、类 / 方法命名等设计思路，以便与国标文档及社区实践对照；
- 本项目**未包含** WVP-GB28181-pro 的任何源代码，全部代码均为基于 Spring Boot 4 / Java 21 的独立实现。

流媒体能力基于 [ZLMediaKit](https://github.com/ZLMediaKit/ZLMediaKit)（C++ 流媒体服务器，通过 REST / Hook 方式集成，未包含其源码）；前端基于 shadcn-vue 设计体系。

## License

[MIT License](LICENSE)
