/* ========== 开放平台第三方应用 ========== */

export interface OpenApp {
  id: string
  /** 应用标识，对接方签名时用的 appKey */
  appKey: string
  /** 接口签名密钥明文，管理端常驻展示 */
  appSecret?: string
  /** Webhook 回调签名密钥明文，管理端常驻展示 */
  callbackSecret?: string
  appName: string
  /** 授权范围，逗号分隔，如 device:detail,channel:detail */
  scopes?: string
  /** IP 白名单，逗号分隔，支持 CIDR；空代表不限 */
  ipWhitelist?: string
  callbackUrl?: string
  /** 是否已配置 Webhook 回调签名密钥 */
  callbackSecretSet?: boolean
  /** 订阅事件类型，逗号分隔 */
  eventSubscriptions?: string
  /** QPS 上限，0 不限 */
  qpsLimit?: number
  /** 日调用量上限，0 不限 */
  dailyLimit?: number
  /** 0 停用 1 启用 */
  status: number
  expireTime?: string
  /** 旧密钥失效时间（换钥过渡期） */
  oldSecretExpireTime?: string
  remark?: string
  createTime?: string
}

export interface OpenAppPageRequest {
  page?: number
  pageSize?: number
  appName?: string
  status?: number
}

/** 创建/编辑共用表单 */
export interface OpenAppSaveRequest {
  id?: string
  appName: string
  scopes?: string
  ipWhitelist?: string
  callbackUrl?: string
  eventSubscriptions?: string
  qpsLimit?: number
  dailyLimit?: number
  expireTime?: string
  remark?: string
}

/** 明文密钥，创建/换钥响应里也返回，方便立即复制；列表/详情同样可查 */
export interface OpenAppCreatedSecret {
  id: string
  appKey: string
  appSecret: string
  callbackSecret?: string
}

/** 开放接口授权范围，由后端启动时扫描 @RequireScope 生成 */
export interface OpenApiScope {
  code: string
  /** 权限项名称，4 字见名知意，如设备详情/设备检测/通道详情/通道点播 */
  name: string
  /** 权限分组，如设备权限/通道权限 */
  group: string
  endpoints: OpenApiScopeEndpoint[]
}

export interface OpenApiScopeEndpoint {
  method: string
  path: string
  summary: string
}

/** 可订阅的开放事件类型，管理端勾选订阅用 */
export interface OpenApiEvent {
  code: string
  name: string
  description: string
}

/* ========== 开放平台调用日志 ========== */

export interface OpenApiLog {
  id: string
  /** 鉴权失败（如缺少 appKey）时可能为空 */
  appKey?: string
  requestId?: string
  method: string
  path: string
  queryString?: string
  clientIp?: string
  httpStatus: number
  /** 业务码，200 成功，其余见开放 API 错误码分段 */
  bizCode?: number
  costMs: number
  errorMsg?: string
  createTime?: string
}

export interface OpenApiLogPageRequest {
  page?: number
  pageSize?: number
  /** appKey 模糊匹配 */
  appKey?: string
  /** 请求路径模糊匹配 */
  path?: string
  /** true 成功（业务码200）/ false 失败 */
  success?: boolean
  startTime?: string
  endTime?: string
}
