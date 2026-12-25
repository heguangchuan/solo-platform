import axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type InternalAxiosRequestConfig,
  type AxiosResponse,
} from 'axios'
import type { PlayDiagnosis, Result, TokenPair } from '@/types/api'
import { useAuthStore } from '@/stores/auth'
import { useTabsStore } from '@/stores/tabs'
import { useToastStore } from '@/stores/toast'

/** 携带结构化诊断的客户端错误（点播失败等场景供 UI 展示精确原因） */
export class DiagnosedError extends Error {
  diagnosis?: PlayDiagnosis
  constructor(message: string, diagnosis?: PlayDiagnosis) {
    super(message)
    this.name = 'DiagnosedError'
    this.diagnosis = diagnosis
  }
}

/** 失败响应的 data 承载结构化诊断时识别出来（普通业务失败 data 为 null） */
function asDiagnosis(data: unknown): PlayDiagnosis | undefined {
  if (!data || typeof data !== 'object') return undefined
  const d = data as Partial<PlayDiagnosis>
  return typeof d.category === 'string' && typeof d.title === 'string' && typeof d.advice === 'string'
    ? (d as PlayDiagnosis)
    : undefined
}

const WHITE_LIST = ['/api/auth/login', '/api/auth/refresh']

let isRefreshing = false
let pending: Array<(token: string) => void> = []
let redirecting = false

const service: AxiosInstance = axios.create({
  timeout: 15000,
  headers: { 'Content-Type': 'application/json;charset=UTF-8' },
})

async function sessionExpired() {
  const auth = useAuthStore()
  auth.logout()
  useTabsStore().reset()
  if (redirecting) return
  redirecting = true
  try {
    useToastStore().warning('登录已过期，请重新登录')
    const { default: router } = await import('@/router')
    const current = router.currentRoute.value
    if (current.name !== 'login') {
      await router.replace({ name: 'login', query: { redirect: current.fullPath } })
    }
  } finally {
    redirecting = false
  }
}

service.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const auth = useAuthStore()
  if (auth.token && !WHITE_LIST.some((path) => config.url?.startsWith(path))) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  config.headers['X-Client-Source'] = 'web'
  return config
})

service.interceptors.response.use(
  (response: AxiosResponse<Result>) => {
    if (response.config.responseType === 'blob') return response.data as unknown as AxiosResponse
    // XSS 测试要读响应头，这里按 config 标记透传完整响应
    if ((response.config as InternalAxiosRequestConfig & { rawResponse?: boolean }).rawResponse) {
      return response
    }
    const result = response.data
    if (result.code === 200) return result as unknown as AxiosResponse
    if (response.config.url !== '/api/gb28181/play/start') useToastStore().error(result.message || '请求失败')
    return Promise.reject(new DiagnosedError(result.message || '请求失败', asDiagnosis(result.data)))
  },
  async (error: unknown) => {
    const response = (error as { response?: AxiosResponse<Result> }).response
    const config = (error as { config?: InternalAxiosRequestConfig }).config
    if (!response || !config) {
      if (config?.url !== '/api/gb28181/play/start') useToastStore().error('网络连接异常')
      return Promise.reject(error)
    }

    if (response.status === 401 && !config.url?.includes('/api/auth/refresh')) {
      const auth = useAuthStore()
      if (!auth.refreshToken) {
        await sessionExpired()
        return Promise.reject(error)
      }
      if (isRefreshing) {
        return new Promise((resolve) => {
          pending.push((token) => {
            config.headers.Authorization = `Bearer ${token}`
            resolve(service(config))
          })
        })
      }
      isRefreshing = true
      try {
        const refreshed = await service.post<unknown, Result<TokenPair>>('/api/auth/refresh', {
          refreshToken: auth.refreshToken,
        })
        auth.setTokens(refreshed.data)
        pending.forEach((callback) => callback(refreshed.data.token))
        pending = []
        config.headers.Authorization = `Bearer ${refreshed.data.token}`
        return service(config)
      } catch {
        pending = []
        await sessionExpired()
        return Promise.reject(error)
      } finally {
        isRefreshing = false
      }
    }

    if (config.url !== '/api/gb28181/play/start') useToastStore().error(response.data?.message || '请求失败')
    // HTTP 4xx/5xx 时 Result.data 可能承载结构化诊断，附到错误上供点播弹窗展示精确原因
    const diagnosis = asDiagnosis(response.data?.data)
    if (diagnosis) {
      const diagnosed = new DiagnosedError(
        response.data?.message || '请求失败',
        diagnosis,
      ) as DiagnosedError & { config?: InternalAxiosRequestConfig; response?: AxiosResponse<Result> }
      diagnosed.config = config
      diagnosed.response = response
      return Promise.reject(diagnosed)
    }
    return Promise.reject(error)
  },
)

export function get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<Result<T>> {
  return service.get(url, config) as unknown as Promise<Result<T>>
}

export function post<T = unknown>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<Result<T>> {
  return service.post(url, data, config) as unknown as Promise<Result<T>>
}

/** 需要读取响应头时用（比如 XSS 测试看安全头） */
export function getRaw<T = unknown>(url: string, config?: InternalAxiosRequestConfig): Promise<AxiosResponse<Result<T>>> {
  return service.get(url, { ...config, rawResponse: true } as InternalAxiosRequestConfig) as unknown as Promise<AxiosResponse<Result<T>>>
}

export function postRaw<T = unknown>(
  url: string,
  data?: unknown,
  config?: InternalAxiosRequestConfig,
): Promise<AxiosResponse<Result<T>>> {
  return service.post(url, data, { ...config, rawResponse: true } as InternalAxiosRequestConfig) as unknown as Promise<AxiosResponse<Result<T>>>
}

export function put<T = unknown>(
  url: string,
  data?: unknown,
  config?: AxiosRequestConfig,
): Promise<Result<T>> {
  return service.put(url, data, config) as unknown as Promise<Result<T>>
}

export function del<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<Result<T>> {
  return service.delete(url, config) as unknown as Promise<Result<T>>
}

export function postBlob(
  url: string,
  data?: unknown,
  config?: InternalAxiosRequestConfig,
): Promise<Blob> {
  return service.post(url, data, { ...config, responseType: 'blob' }) as unknown as Promise<Blob>
}
