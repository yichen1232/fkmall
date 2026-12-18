/**
 * 认证相关类型
 *
 * 对齐 Java 侧：
 * - MemberResponseVo（com.fangkuai.common.vo.MemberResponseVo）—— 登录成功后写进 session 的对象
 * - UserLoginVo / UserRegisterVo（auth 模块）
 *
 * 注意：password 字段后端也会带回来，前端一律忽略、不要存进 pinia（避免出现在 devtools/日志里）。
 */
export interface Member {
  id: number
  levelId: number
  username: string
  nickname: string | null
  mobile: string
  email: string | null
  header: string | null
  gender: number | null
  integration: number
  growth: number
  status: number
  createTime: string
}

export interface LoginForm {
  loginacct: string
  password: string
}

export interface RegisterForm {
  userName: string
  password: string
  phone: string
  code: string
}
