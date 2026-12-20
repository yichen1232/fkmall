<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'

import TopBar from '@/components/home/TopBar.vue'
import SiteHeader from '@/components/home/SiteHeader.vue'
import NavStrip from '@/components/home/NavStrip.vue'
import SiteFooter from '@/components/home/SiteFooter.vue'
import SideToolbar from '@/components/home/SideToolbar.vue'
import AiAssistant from '@/components/aigc/AiAssistant.vue'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

/**
 * 页面骨架
 *
 * 启动时做两件事：
 *   1. 问后端"我登录了吗"（/api/auth/web/me）—— 登录态在 Redis session 里，前端不存 localStorage
 *   2. 拉一次购物车件数（/api/cart/web/count）—— 顶栏和右下角角标共用
 */
const route = useRoute()
const user = useUserStore()
const cartStore = useCartStore()

/**
 * 登录 / 注册页只保留顶部通栏（和登录卡片），不显示商城的 logo 搜索头部、分类导航和页脚
 * （参考淘宝登录页：品牌区放在登录卡片左侧，不需要整站导航）
 */
const AUTH_ROUTES = ['login', 'register', 'legacy-login', 'legacy-register']
const isAuthPage = computed(() => AUTH_ROUTES.includes(String(route.name ?? '')))

onMounted(async () => {
  await user.fetchMe()
  cartStore.refreshCount()
})
</script>

<template>
  <div class="layout">
    <!-- 顶部通栏：登录态 / 我的订单 / 客服 -->
    <TopBar />
    <!-- 头部：logo + 城市 + 搜索 + 购物车（登录/注册页不显示） -->
    <template v-if="!isAuthPage">
      <SiteHeader />
      <!-- 主导航：频道入口 -->
      <NavStrip />
    </template>

    <main class="layout__main" :class="{ 'layout__main--auth': isAuthPage }">
      <RouterView />
    </main>

    <SiteFooter v-if="!isAuthPage" />
    <!-- 右侧悬浮工具条 -->
    <SideToolbar />
    <!-- 全站 C 端 AI 导购客服（悬浮按钮 + 聊天面板） -->
    <AiAssistant />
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

/* 登录/注册页不显示页头页脚，内容区撑满剩余高度 */
.layout__main--auth {
  padding-bottom: 0;
}
</style>
