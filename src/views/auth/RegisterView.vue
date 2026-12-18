<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { sendSmsCode } from '@/api/auth'
import { checkPhoneAvailable } from '@/api/member'
import { useUserStore } from '@/stores/user'

/**
 * 注册页
 *
 * 流程和老 reg.html 一致，但改成 JSON：
 *   1. 点「获取验证码」→ 先查手机号是否已被注册（/api/member/web/account/check-phone）
 *      → 没被占用再 /api/auth/web/sms/sendCode（开发期 mock，直接把验证码返回给前端）
 *   2. 提交 → /api/auth/web/register（后端校验 Redis 里的验证码，再调 member 注册）
 *   3. 成功 → 跳登录页
 *
 * 手机号不能重复：
 *   - 前端预检（本页）：获取验证码前、提交前各查一次，重复就直接提示 + 给「去登录」入口，
 *     省得用户等完 60 秒冷却才被告知号码已被注册；
 *   - 后端硬约束（不动）：member 服务 MemberServiceImpl.regist() 里的 checkPhoneUnique
 *     （撞号抛 PhoneException → 返回「存在相同的手机号」），外加 ums_member.mobile 的唯一索引兜底。
 *
 * 校验规则和后端保持一致：用户名 3-19、密码 6-18、手机号 1[3-9]xxxxxxxxx、验证码 6 位。
 */
const router = useRouter()
const user = useUserStore()

const userName = ref('')
const password = ref('')
const phone = ref('')
const code = ref('')

const error = ref('')
const submitting = ref(false)
const sending = ref(false)
const devCode = ref('')
const countdown = ref(0)
/** 手机号已被注册（为 true 时页面上给「去登录」入口） */
const phoneTaken = ref(false)
let timer: number | undefined

const phoneValid = computed(() => /^1[3-9]\d{9}$/.test(phone.value.trim()))
const canSend = computed(() => phoneValid.value && countdown.value === 0 && !sending.value)

/** 手机号改了就把「已被注册」的提示清掉，重新判断 */
watch(phone, () => {
  if (phoneTaken.value) {
    phoneTaken.value = false
    error.value = ''
  }
})

/**
 * 预检手机号是否已被注册
 *
 * 返回 true 表示可以继续；false 表示已被注册（error / phoneTaken 已经设好）。
 * 查询接口本身挂了（会员服务没起）时**放行**，交给后端提交时兜底，
 * 不能因为一个体验优化把注册流程卡死。
 */
async function ensurePhoneFree(): Promise<boolean> {
  if (!phoneValid.value) {
    error.value = '手机号格式不正确'
    return false
  }
  try {
    const available = await checkPhoneAvailable(phone.value.trim())
    if (!available) {
      phoneTaken.value = true
      error.value = '该手机号已经注册过了，请直接登录'
      return false
    }
    return true
  } catch (e) {
    // 只有明确的「格式不对」才拦；其它（服务不可用、网络）一律放行
    const message = e instanceof Error ? e.message : ''
    if (message.includes('格式')) {
      error.value = message
      return false
    }
    return true
  }
}

async function getCode() {
  error.value = ''
  if (!phoneValid.value) {
    error.value = '手机号格式不正确'
    return
  }
  if (!(await ensurePhoneFree())) return

  sending.value = true
  try {
    devCode.value = await sendSmsCode(phone.value.trim())
    code.value = devCode.value
    startCountdown()
  } catch (e) {
    error.value = e instanceof Error ? e.message : '验证码发送失败'
  } finally {
    sending.value = false
  }
}

function startCountdown() {
  countdown.value = 60
  if (timer !== undefined) window.clearInterval(timer)
  timer = window.setInterval(() => {
    countdown.value -= 1
    if (countdown.value <= 0 && timer !== undefined) {
      window.clearInterval(timer)
      timer = undefined
    }
  }, 1000)
}

onBeforeUnmount(() => {
  if (timer !== undefined) window.clearInterval(timer)
})

async function submit() {
  error.value = ''

  const name = userName.value.trim()
  if (name.length < 3 || name.length > 19) {
    error.value = '用户名长度在 3-19 字符'
    return
  }
  if (password.value.length < 6 || password.value.length > 18) {
    error.value = '密码必须是 6-18 位字符'
    return
  }
  if (!phoneValid.value) {
    error.value = '手机号格式不正确'
    return
  }
  if (!code.value.trim()) {
    error.value = '请填写验证码'
    return
  }
  // 提交前再查一次手机号：防止「填完验证码才被告知撞号」，也挡住绕过按钮直接回车提交
  if (!(await ensurePhoneFree())) return

  submitting.value = true
  try {
    await user.register({
      userName: name,
      password: password.value,
      phone: phone.value.trim(),
      code: code.value.trim(),
    })
    router.replace('/login.html')
  } catch (e) {
    const message = e instanceof Error ? e.message : '注册失败，请稍后重试'
    error.value = message
    // 后端兜底校验拦下来的重复手机号（member 侧 checkPhoneUnique）
    if (
      (message.includes('手机号') && message.includes('相同')) ||
      message.includes('已注册')
    ) {
      phoneTaken.value = true
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth container">
    <div class="auth__card">
      <div class="auth__head">
        <h1 class="auth__title">注册新账号</h1>
        <p class="auth__sub">一个账号，逛遍方块商城</p>
      </div>

      <form class="auth__form" @submit.prevent="submit()">
        <label class="field">
          <span class="field__label">用户名</span>
          <input v-model="userName" class="field__input" type="text" placeholder="3-19 个字符" />
        </label>

        <label class="field">
          <span class="field__label">密码</span>
          <input
            v-model="password"
            class="field__input"
            type="password"
            autocomplete="new-password"
            placeholder="6-18 位字符"
          />
        </label>

        <label class="field">
          <span class="field__label">手机号</span>
          <input v-model="phone" class="field__input" type="tel" placeholder="11 位手机号" />
        </label>

        <label class="field">
          <span class="field__label">验证码</span>
          <div class="field__row">
            <input v-model="code" class="field__input" type="text" placeholder="6 位验证码" />
            <button type="button" class="field__code" :disabled="!canSend" @click="getCode()">
              {{ countdown > 0 ? `${countdown}s` : sending ? '发送中…' : '获取验证码' }}
            </button>
          </div>
        </label>

        <p v-if="devCode" class="auth__devcode">
          开发模式验证码：<b>{{ devCode }}</b>（后端 mock，已自动填入）
        </p>

        <p v-if="error" class="auth__error">
          {{ error }}
          <RouterLink v-if="phoneTaken" to="/login.html" class="auth__error-link">去登录 ›</RouterLink>
        </p>

        <button class="auth__submit" type="submit" :disabled="submitting">
          {{ submitting ? '提交中…' : '注 册' }}
        </button>
      </form>

      <div class="auth__foot">
        <span>已有账号？</span>
        <RouterLink to="/login.html" class="auth__link">去登录</RouterLink>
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

.field__row {
  display: flex;
  gap: 8px;
}

.field__row .field__input {
  flex: 1;
  min-width: 0;
}

.field__code {
  flex: 0 0 110px;
  height: 40px;
  border: 1px solid var(--brand);
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
  transition: background 0.2s;
}

.field__code:hover:not(:disabled) {
  background: #ffe0da;
}

.field__code:disabled {
  border-color: var(--line-strong);
  background: var(--bg-soft);
  color: var(--text-3);
  cursor: not-allowed;
}

.auth__devcode {
  margin: 4px 0 10px;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: #fff8e6;
  border: 1px solid #ffe1a8;
  color: #8a6116;
  font-size: 12px;
}

.auth__error {
  margin: 4px 0 10px;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
}

/* 手机号已被注册时，错误提示后面跟一个「去登录」 */
.auth__error-link {
  margin-left: 6px;
  color: var(--brand);
  font-weight: 600;
  text-decoration: underline;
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
</style>
