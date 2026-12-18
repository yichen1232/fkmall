<script setup lang="ts">
/**
 * 登录 / 注册页外壳（参考 Taobao 登录页）
 *
 * 左侧是品牌区：logo + 标题 + 图标（本项目没有扫码登录，用品牌图标占位视觉区）；
 * 右侧是表单区，由 LoginView / RegisterView 通过默认插槽塞进来。
 * 登录/注册页不展示商城的整站页头、分类导航和页脚（见 DefaultLayout）。
 */
defineProps<{ brandTitle: string; brandDesc: string }>()
</script>

<template>
  <div class="auth">
    <div class="auth__card">
      <aside class="auth__brand">
        <RouterLink to="/" class="auth__logo">
          <span class="auth__logo-mark">方块</span>
          <span class="auth__logo-text">
            方块商城
            <small>FKMALL</small>
          </span>
        </RouterLink>

        <p class="auth__brand-title">{{ brandTitle }}</p>
        <p class="auth__brand-desc">{{ brandDesc }}</p>

        <div class="auth__art" aria-hidden="true">
          <svg viewBox="0 0 120 120">
            <circle cx="60" cy="60" r="58" fill="#ffffff" opacity="0.55" />
            <path
              d="M40 46h40l-3.6 35a6 6 0 0 1-6 5.4H49.6a6 6 0 0 1-6-5.4z"
              fill="var(--brand)"
            />
            <path
              d="M48 46a12 12 0 0 1 24 0"
              fill="none"
              stroke="var(--brand)"
              stroke-width="6"
              stroke-linecap="round"
            />
            <circle cx="52" cy="64" r="3" fill="#fff" />
            <circle cx="68" cy="64" r="3" fill="#fff" />
            <path
              d="M52 76c4.5 4 11.5 4 16 0"
              fill="none"
              stroke="#fff"
              stroke-width="3"
              stroke-linecap="round"
            />
          </svg>
        </div>
      </aside>

      <div class="auth__panel">
        <slot />
      </div>
    </div>
  </div>
</template>

<style scoped>
.auth {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 16px 64px;
}

.auth__card {
  display: flex;
  width: 880px;
  max-width: 100%;
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-md);
  overflow: hidden;
}

/* ---------- 左侧品牌区 ---------- */
.auth__brand {
  display: flex;
  flex: 0 0 340px;
  flex-direction: column;
  padding: 40px 34px 28px;
  background: linear-gradient(160deg, #fff4f1 0%, #ffe6e0 55%, #ffd6ce 100%);
}

.auth__logo {
  display: flex;
  align-items: center;
  gap: 10px;
}

.auth__logo-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: linear-gradient(135deg, #f0453c, var(--brand));
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 1px;
  box-shadow: 0 6px 14px rgba(225, 37, 27, 0.28);
}

.auth__logo-text {
  display: flex;
  flex-direction: column;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--brand);
  line-height: 1.1;
}

.auth__logo-text small {
  font-size: 10px;
  font-weight: 500;
  letter-spacing: 3px;
  color: var(--text-3);
}

.auth__brand-title {
  margin-top: 52px;
  font-size: 24px;
  font-weight: 700;
  line-height: 1.45;
  color: var(--text);
}

.auth__brand-desc {
  margin-top: 10px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--text-2);
}

.auth__art {
  display: flex;
  justify-content: center;
  margin-top: auto;
  padding-top: 20px;
}

.auth__art svg {
  width: 148px;
  height: 148px;
}

/* ---------- 右侧表单区 ---------- */
.auth__panel {
  flex: 1;
  min-width: 0;
  padding: 40px 44px 32px;
}

@media (max-width: 760px) {
  .auth__card {
    width: 420px;
  }

  .auth__brand {
    display: none;
  }

  .auth__panel {
    padding: 32px 28px 26px;
  }
}
</style>
