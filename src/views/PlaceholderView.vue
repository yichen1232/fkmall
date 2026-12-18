<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

/**
 * 占位页
 *
 * 还没开发的导航链接（页脚里的购物指南 / 配送方式 / 支付方式 / 售后服务各项、
 * 顶栏的 PLUS 会员 / 企业采购 / 客户服务 / 网站导航 / 手机版 等）都落到这里：
 * 统一提示「该页面暂未开发」，不请求任何接口，也不让链接变成 404。
 *
 * 页脚链接会带 ?name=链接名（如 ?name=配送服务查询），这里优先用它当标题；
 * 其它路由用 router 里配置的 meta.title；真正没匹配到的地址（not-found）仍显示「页面不存在」。
 */
const route = useRoute()

const isNotFound = computed(() => route.name === 'not-found')

const title = computed(() => {
  const name = route.query.name
  if (typeof name === 'string' && name.trim()) {
    return name.trim()
  }
  return (route.meta.title as string | undefined) ?? '页面不存在'
})

const message = computed(() => (isNotFound.value ? '你访问的页面不存在' : '该页面暂未开发'))
</script>

<template>
  <div class="placeholder container">
    <div class="placeholder__card card">
      <p class="placeholder__eyebrow">{{ isNotFound ? '404' : 'COMING SOON' }}</p>
      <h1 class="placeholder__title">{{ title }}</h1>
      <p class="placeholder__desc">{{ message }}</p>
      <p class="placeholder__meta">当前路径：<code>{{ route.fullPath }}</code></p>

      <div class="placeholder__actions">
        <RouterLink to="/" class="btn-brand">返回首页</RouterLink>
        <RouterLink to="/list.html" class="placeholder__link">去搜索</RouterLink>
        <RouterLink to="/seckill" class="placeholder__link">去秒杀</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.placeholder {
  padding-top: 40px;
}

.placeholder__card {
  padding: 48px;
  text-align: center;
  border: 1px dashed var(--line-strong);
}

.placeholder__eyebrow {
  font-size: 12px;
  letter-spacing: 2px;
  color: var(--text-3);
}

.placeholder__title {
  margin-top: 12px;
  font-size: 28px;
  font-weight: 600;
}

.placeholder__desc {
  max-width: 620px;
  margin: 16px auto 0;
  font-size: 15px;
  color: var(--text-2);
  line-height: 1.8;
}

.placeholder__meta {
  margin-top: 14px;
  color: var(--text-3);
  font-size: 13px;
}

.placeholder__meta code {
  padding: 2px 6px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  color: var(--text-2);
}

.placeholder__actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 16px;
  margin-top: 28px;
}

.placeholder__link {
  font-size: 13px;
  color: var(--text-3);
}

.placeholder__link:hover {
  color: var(--brand);
}
</style>
