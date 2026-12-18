<script setup lang="ts">
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

/**
 * 顶部通栏（对应真京东首页最上面那条浅灰工具条）
 * 版式参考：左边「京东首页 / 京东全球版 / 登录注册」，右边「购物车 / 我的订单 / 我的京东 / 企业采购 / 商家服务 / 网站导航 / 手机京东」
 */
const user = useUserStore()
const cartStore = useCartStore()

const links = [
  // 只留已经做了真实页面的入口；
  // 「我的京东 / 企业采购 / 商家服务 / 客户服务 / 网站导航 / 手机方块」现在都是占位页（PlaceholderView），
  // 点进去是一片"这一页老版本也没有实现"，先注释掉，等对应页面做出来再把 is 放开。
  { label: '我的订单', to: '/memberOrder.html' },
  // { label: '我的京东', to: '/member' },
  // { label: '企业采购', to: '/enterprise' },
  // { label: '商家服务', to: '/sitemap' },
  // { label: '客户服务', to: '/service' },
  // { label: '网站导航', to: '/sitemap' },
]
</script>

<template>
  <div class="topbar">
    <div class="container topbar__inner">
      <div class="topbar__left">
        <RouterLink to="/" class="topbar__link">方块商城首页</RouterLink>
        <span class="topbar__divider" aria-hidden="true"></span>
        <RouterLink to="/list.html?tag=global" class="topbar__link">全球版</RouterLink>
        <span class="topbar__divider" aria-hidden="true"></span>

        <template v-if="user.isLogin">
          <span class="topbar__hi">
            Hi，<b class="topbar__name">{{ user.displayName }}</b>
          </span>
          <button type="button" class="topbar__link topbar__logout" @click="user.logout()">退出</button>
        </template>
        <template v-else>
          <RouterLink to="/login.html" class="topbar__login">你好，请登录</RouterLink>
          <RouterLink to="/reg.html" class="topbar__link topbar__link--tint">免费注册</RouterLink>
        </template>
      </div>

      <ul class="topbar__right">
        <li>
          <RouterLink to="/cart.html" class="topbar__link topbar__cart">
            购物车
            <span class="topbar__cart-num">{{ cartStore.headerCount }}</span>
          </RouterLink>
        </li>
        <li v-for="link in links" :key="link.to" class="topbar__item">
          <RouterLink :to="link.to" class="topbar__link">{{ link.label }}</RouterLink>
        </li>
        <!-- 手机方块也是占位页，先注释，等做了再放开 -->
        <!-- <li class="topbar__item">
          <RouterLink to="/app" class="topbar__link">手机方块</RouterLink>
        </li> -->
      </ul>
    </div>
  </div>
</template>

<style scoped>
.topbar {
  background: #f7f8fa;
  border-bottom: 1px solid var(--line);
  color: var(--text-2);
  font-size: 12px;
}

.topbar__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 32px;
}

.topbar__left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.topbar__hi {
  color: var(--text-3);
}

.topbar__name {
  color: var(--text);
  font-weight: 600;
}

.topbar__login {
  color: var(--brand);
}

.topbar__login:hover {
  color: var(--brand-dark);
}

.topbar__right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.topbar__cart {
  color: var(--brand);
}

.topbar__cart-num {
  display: inline-block;
  min-width: 16px;
  height: 16px;
  margin-left: 2px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  line-height: 16px;
  text-align: center;
}

.topbar__link {
  transition: color 0.2s;
}

.topbar__link:hover {
  color: var(--brand);
}

.topbar__link--tint {
  color: var(--brand);
}

.topbar__logout {
  font-size: 12px;
  color: var(--text-2);
}

.topbar__logout:hover {
  color: var(--brand);
}

.topbar__divider {
  width: 1px;
  height: 12px;
  background: var(--line-strong);
}
</style>
