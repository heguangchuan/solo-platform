/**
 * legacy 兼容垫片：旧业务代码通过 '@/utils/request' 引入请求方法，
 * 统一转发到模板的 request 层（'@/api/request'）。
 */
import * as api from '@/api/request'

export { get, post, put, del, postBlob } from '@/api/request'

/** 兼容旧代码的默认导入（import request from '@/utils/request'） */
export default api

