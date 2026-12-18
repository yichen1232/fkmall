import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import {
  fetchCurrentMember,
  login as loginApi,
  logout as logoutApi,
  register as registerApi,
} from '@/api/auth'
import type { LoginForm, Member, RegisterForm } from '@/types/auth'

/**
 * 用户 store
 *
 * 登录态的真实来源是后端的 Spring Session（Redis 里的 FKMSESSION），
 * 这里只保存一份副本用于渲染（顶栏"Hi，昵称"、购物车角标等）。
 * 所以：
 *   - 刷新页面后靠 fetchMe() 重新问后端要，不把登录态存 localStorage（避免前后端不一致）
 *   - 任何写操作（购物车/下单）都应该以后端 session 为准，前端这份只是展示用
 */
export const useUserStore = defineStore('user', () => {
  const member = ref<Member | null>(null)
  const loading = ref(false)

  const isLogin = computed(() => member.value !== null)
  const displayName = computed(() => member.value?.nickname || member.value?.username || '')
  const avatar = computed(() => member.value?.header ?? '/img/home/avatar.png')

  /** 启动时问一次后端：当前有没有登录态 */
  async function fetchMe() {
    loading.value = true
    try {
      member.value = await fetchCurrentMember()
    } finally {
      loading.value = false
    }
  }

  async function login(form: LoginForm) {
    const result = await loginApi(form)
    member.value = result
    return result
  }

  async function register(form: RegisterForm) {
    await registerApi(form)
  }

  async function logout() {
    await logoutApi()
    member.value = null
  }

  return {
    member,
    loading,
    isLogin,
    displayName,
    avatar,
    fetchMe,
    login,
    register,
    logout,
  }
})
