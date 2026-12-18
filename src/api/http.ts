import axios from 'axios'

/**
 * 统一 http 客户端
 *
 * baseURL 走 /api：本地由 Vite 代理到网关(:88)，线上由 nginx 代理到网关，
 * 前端代码一行都不用改。
 *
 * withCredentials = true：登录态是 Spring Session 的 FKMSESSION Cookie，
 * 跨子域（fkmall.work / item.fkmall.work）时需要带上。
 */
const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE ?? '/api',
  timeout: 8000,
  withCredentials: true,
})

http.interceptors.response.use(
  (response) => response,
  (error) => {
    // 首页属于"能降级就不白屏"的场景，这里只记一条警告，交给调用方决定怎么兜底
    console.warn('[http]', error?.config?.url, error?.message)
    return Promise.reject(error)
  },
)

export default http
