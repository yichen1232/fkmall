<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

import { useCartStore } from '@/stores/cart'
import { openAssistant } from '@/components/aigc/assistantState'

/**
 * 右侧悬浮工具条
 *
 * 老页面左侧那一列 .left_floor（享品质/服饰美妆/家电手机…）功能其实很弱，
 * 就是几个锚点；Vue 版直接去掉，改成右侧常用操作条 —— 这是"结构改一点"的另一处。
 */
const cartStore = useCartStore()
const showTop = ref(false)

function scrollToTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function onScroll() {
  showTop.value = window.scrollY > 320
}

onMounted(() => window.addEventListener('scroll', onScroll, { passive: true }))
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))
</script>

<template>
  <aside class="toolbar">
    <button type="button" class="tool" title="AI 客户服务" @click="openAssistant()">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path
          d="M4 3h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-7l-5 4v-4H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z"
        />
      </svg>
      <span class="tool__label">AI客服</span>
    </button>

    <RouterLink to="/cart.html" class="tool" title="我的购物车">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path
          d="M2 3h2.2l.7 3h15l-1.9 8H7.4L5.5 4H2zm5.9 15a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4zm9 0a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4z"
        />
      </svg>
      <span class="tool__label">购物车</span>
      <span v-if="cartStore.headerCount" class="tool__badge">{{ cartStore.headerCount }}</span>
    </RouterLink>

    <RouterLink to="/member" class="tool" title="我的会员中心">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 12a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9zm0 2c-4.4 0-8 2.2-8 5v1h16v-1c0-2.8-3.6-5-8-5z" />
      </svg>
      <span class="tool__label">我的</span>
    </RouterLink>

    <button v-show="showTop" type="button" class="tool" title="返回顶部" @click="scrollToTop()">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M12 4l8 8h-5v8h-6v-8H4z" />
      </svg>
      <span class="tool__label">顶部</span>
    </button>
  </aside>
</template>

<style scoped>
.toolbar {
  position: fixed;
  right: 20px;
  bottom: 80px;
  z-index: 200;
  display: flex;
  flex-direction: column;
  gap: 1px;
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-md);
}

.tool {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 52px;
  height: 52px;
  background: var(--white);
  color: var(--text-2);
  transition: background 0.2s, color 0.2s;
}

.tool:hover {
  background: var(--brand);
  color: #fff;
}

.tool svg {
  width: 18px;
  height: 18px;
  fill: currentColor;
}

.tool__label {
  font-size: 11px;
}

.tool__badge {
  position: absolute;
  top: 4px;
  right: 6px;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
}

.tool:hover .tool__badge {
  background: #fff;
  color: var(--brand);
}
</style>
