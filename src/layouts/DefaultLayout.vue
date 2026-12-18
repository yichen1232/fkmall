<script setup lang="ts">
import { onMounted } from 'vue'

import TopBar from '@/components/home/TopBar.vue'
import SiteHeader from '@/components/home/SiteHeader.vue'
import NavStrip from '@/components/home/NavStrip.vue'
import SiteFooter from '@/components/home/SiteFooter.vue'
import SideToolbar from '@/components/home/SideToolbar.vue'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

/**
 * 页面骨架
 *
 * 启动时做两件事：
 *   1. 问后端"我登录了吗"（/api/auth/web/me）—— 登录态在 Redis session 里，前端不存 localStorage
 *   2. 拉一次购物车件数（/api/cart/web/count）—— 顶栏和右下角角标共用
 */
const user = useUserStore()
const cartStore = useCartStore()

onMounted(async () => {
  await user.fetchMe()
  cartStore.refreshCount()
})
</script>

<template>
  <div class="layout">
    <!-- 顶部通栏：登录态 / 我的订单 / 客服 -->
    <TopBar />
    <!-- 头部：logo + 城市 + 搜索 + 购物车 -->
    <SiteHeader />
    <!-- 主导航：频道入口 -->
    <NavStrip />

    <main class="layout__main">
      <RouterView />
    </main>

    <SiteFooter />
    <!-- 右侧悬浮工具条 -->
    <SideToolbar />
  </div>
</template>

<style scoped>
.layout {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.layout__main {
  flex: 1;
  padding-bottom: 48px;
}
</style>
