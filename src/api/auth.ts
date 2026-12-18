import http from './http'
import type { LoginForm, Member, RegisterForm } from '@/types/auth'

/**
 * 认证接口
 *
 * 路径拼法：axios baseURL = /api，所以下面写 /auth/web/login
 *   -> 浏览器请求 /api/auth/web/login
 *   -> Vite 代理 '/api/auth' 命中，剥掉 /api
 *   -> fkmall-auth-server 收到 /auth/web/login（WebAuthController 的 @RequestMapping("/auth/web") + /login）
 *
 * 登录态是 Spring Session 的 FKMSESSION Cookie（Redis 存 session），
 * 只要 Cookie 在，product / cart 等服务的请求也读得到同一个会话。
 */

interface R {
  code?: number
  msg?: string
  member?: unknown
  data?: unknown
}

function ensureOk(payload: R, fallback: string): R {
  const code = payload?.code ?? 0
  if (code !== 0) {
    throw new Error(payload?.msg || fallback)
  }
  return payload
}

export async function login(form: LoginForm): Promise<Member | null> {
  const { data } = await http.post<R>('/auth/web/login', form)
  ensureOk(data, '登录失败')
  return (data.member ?? null) as Member | null
}

export async function register(form: RegisterForm): Promise<void> {
  const { data } = await http.post<R>('/auth/web/register', form)
  ensureOk(data, '注册失败')
}

/** 开发期后端是 mock 验证码，会直接把 code 返回在 data 里 */
export async function sendSmsCode(phone: string): Promise<string> {
  const { data } = await http.get<R>('/auth/web/sms/sendCode', { params: { phone } })
  ensureOk(data, '验证码发送失败')
  return String(data.data ?? '')
}

/** 未登录时 resolve(null)，不抛错 */
export async function fetchCurrentMember(): Promise<Member | null> {
  try {
    const { data } = await http.get<R>('/auth/web/me')
    if ((data?.code ?? 0) !== 0) return null
    return (data.member ?? null) as Member | null
  } catch {
    return null
  }
}

export async function logout(): Promise<void> {
  try {
    await http.post<R>('/auth/web/logout')
  } catch {
    // 退出失败不阻塞前端清理本地状态
  }
}
