<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

/**
 * 登录页
 *
 * 走 /api/auth/web/login（WebAuthController），成功后后端把 MemberResponseVo 写进
 * Redis session，并回写 FKMSESSION Cookie —— 前端这份 member 只是展示用的副本。
 * 登录成功后跳回来源页（?redirect=/cart 这类），默认回首页。
 */
const route = useRoute()
const router = useRouter()
const user = useUserStore()
const cartStore = useCartStore()

const loginacct = ref('')
const password = ref('')
const error = ref('')
const submitting = ref(false)

async function submit() {
  error.value = ''
  if (!loginacct.value.trim() || !password.value) {
    error.value = '账号和密码都要填写'
    return
  }

  submitting.value = true
  try {
    await user.login({ loginacct: loginacct.value.trim(), password: password.value })
    // 登录后购物车会把游客车合并到会员车，角标要重拉
    cartStore.refreshCount()
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.replace(redirect)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '登录失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth container">
    <div class="auth__card">
      <div class="auth__head">
        <h1 class="auth__title">账号登录</h1>
        <p class="auth__sub">登录后可同步购物车、查看订单</p>
      </div>

      <form class="auth__form" @submit.prevent="submit()">
        <label class="field">
          <span class="field__label">账号</span>
          <input v-model="loginacct" class="field__input" type="text" autocomplete="username" placeholder="用户名 / 手机号" />
        </label>

        <label class="field">
          <span class="field__label">密码</span>
          <input v-model="password" class="field__input" type="password" autocomplete="current-password"
            placeholder="请输入密码" />
        </label>

        <p v-if="error" class="auth__error">{{ error }}</p>

        <button class="auth__submit" type="submit" :disabled="submitting">
          {{ submitting ? '登录中…' : '登 录' }}
        </button>
      </form>

      <div class="auth__foot">
        <span>还没有账号？</span>
        <RouterLink to="/reg.html" class="auth__link">免费注册</RouterLink>
        <RouterLink to="/" class="auth__link auth__link--muted">先逛逛</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.auth {
  display: flex;
  justify-content: center;
  padding: 48px 0 72px;
}

.auth__card {
  width: 420px;
  padding: 32px 36px 26px;
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-md);
}

.auth__head {
  margin-bottom: 22px;
  text-align: center;
}

.auth__title {
  font-size: 22px;
  font-weight: 700;
}

.auth__sub {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
}

.field {
  display: block;
  margin-bottom: 14px;
}

.field__label {
  display: block;
  margin-bottom: 6px;
  font-size: 12px;
  color: var(--text-2);
}

.field__input {
  width: 100%;
  height: 40px;
  padding: 0 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  outline: none;
  font-size: 14px;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.field__input:focus {
  border-color: var(--brand);
  box-shadow: 0 0 0 3px rgba(225, 37, 27, 0.1);
}

.auth__error {
  margin: 4px 0 10px;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
}

.auth__submit {
  width: 100%;
  height: 42px;
  border-radius: var(--radius-sm);
  background: var(--brand);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 4px;
  transition: background 0.2s;
}

.auth__submit:hover:not(:disabled) {
  background: var(--brand-dark);
}

.auth__submit:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.auth__foot {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
  font-size: 12px;
  color: var(--text-3);
}

.auth__link {
  color: var(--brand);
}

.auth__link--muted {
  margin-left: auto;
  color: var(--text-3);
}

.auth__tip {
  margin-top: 18px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
  font-size: 11px;
  line-height: 1.8;
  color: var(--text-3);
}

.auth__tip b {
  color: var(--text-2);
}
</style>