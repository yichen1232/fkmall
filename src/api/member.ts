import http from './http'

/**
 * 会员账号相关接口（注册查重用）
 *
 * 路径拼法：axios baseURL = /api
 *   /auth/... 走 auth 服务，/member/... 走 member 服务
 *   开发期由 Vite 代理转发，线上由网关 /api/member/** 路由
 */

interface CheckR {
  code?: number
  msg?: string
  available?: boolean
  phone?: string
}

/**
 * 手机号还能不能用来注册
 *
 * 后端：GET /api/member/web/account/check-phone?phone=138xxxxxxxx
 *   -> WebMemberAccountController（只 count 一下 ums_member.mobile，不改业务逻辑）
 *
 * 说明：真正的唯一性约束在 member 服务注册时（checkPhoneUnique）和数据库唯一索引上，
 * 这个接口只是让注册页在「获取验证码」之前就能提示，不用白等 60 秒。
 */
export async function checkPhoneAvailable(phone: string): Promise<boolean> {
  const { data } = await http.get<CheckR>('/member/web/account/check-phone', {
    params: { phone: phone.trim() },
  })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '手机号校验失败')
  // 字段缺失时按"可用"处理，别把用户拦在门外（后端提交时还会再校验一次）
  return data?.available !== false
}
