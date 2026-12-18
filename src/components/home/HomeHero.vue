<script setup lang="ts">
import CategoryMenu from './CategoryMenu.vue'
import HeroSwiper from './HeroSwiper.vue'
import UserPanel from './UserPanel.vue'
// 右侧栏这三块先不上：数据全是 mock/home.ts 里的假数据，点进去也没有对应页面。
// 组件文件都还在，要恢复就把这三行 import 和模板里对应组件一起放开。
// import NewsFlash from './NewsFlash.vue'
// import ServiceGrid from './ServiceGrid.vue'
// import PaymentStrip from './PaymentStrip.vue'

import { CAROUSEL, PROMOS } from '@/mock/home'

/**
 * 首页首屏（对应老页面 .header_main 那一大块）
 *
 * 版式：左侧 190px 分类菜单 | 中间轮播 + 两个小广告 | 右侧 190px 用户/快报/服务
 * 和老版一致，但改成 CSS Grid，三列高度自动对齐，不再靠 float + 固定高度硬撑。
 *
 * 右侧栏现状：只保留用户面板（登录 / 我的订单入口），
 * 「促销公告 / 生活服务 / 国际支付」三块先注释，统一显示"暂无功能"。
 */
</script>

<template>
  <section class="hero container">
    <div class="hero__grid">
      <!-- 左：分类菜单 -->
      <CategoryMenu class="hero__col hero__col--menu" />

      <!-- 中：轮播 + 两个广告位 -->
      <div class="hero__col hero__col--center">
        <HeroSwiper :slides="CAROUSEL" />
        <div class="hero__promos">
          <RouterLink
            v-for="promo in PROMOS"
            :key="promo.id"
            :to="promo.link"
            class="promo"
            :title="promo.title"
          >
            <img :src="promo.image" :alt="promo.title" class="promo__img" loading="lazy" />
          </RouterLink>
        </div>
      </div>

      <!-- 右：用户面板 / （快报、服务宫格、国际支付先注释）-->
      <div class="hero__col hero__col--right">
        <UserPanel />

        <!--
          促销公告 / 生活服务 / 国际支付：先注释掉，改成一块"暂无功能"。
          原因：这三块的内容全来自 mock/home.ts，点进去没有真实页面，展示出来反而误导。
          恢复方式：把 script 里被注释的三行 import 放开，再把下面三个组件标签放开、删掉占位块。
        -->
        <!-- <NewsFlash /> -->
        <!-- <ServiceGrid /> -->
        <!-- <PaymentStrip /> -->

        <div class="hero__empty">
          <span class="hero__empty-title">暂无功能</span>
          <span class="hero__empty-desc">促销公告 · 生活服务 · 国际支付 待接入</span>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.hero {
  padding-top: 14px;
}

.hero__grid {
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr) 190px;
  gap: 10px;
  align-items: stretch;
}

.hero__col {
  min-width: 0;
}

.hero__col--center {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.hero__promos {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  height: 130px;
}

.promo {
  display: block;
  overflow: hidden;
  border-radius: var(--radius);
  background: #eef1f5;
}

.promo__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.4s ease;
}

.promo:hover .promo__img {
  transform: scale(1.04);
}

.hero__col--right {
  display: flex;
  flex-direction: column;
  gap: 10px;
  height: 520px;
  overflow: hidden;
}

/* 右侧栏占位：撑满用户面板以外的剩余高度，做成"空广告位"的样子 */
.hero__empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  min-height: 140px;
  border: 1px dashed var(--line-strong);
  border-radius: var(--radius);
  background: var(--white);
  text-align: center;
}

.hero__empty-title {
  font-size: 13px;
  color: var(--text-3);
  letter-spacing: 1px;
}

.hero__empty-desc {
  font-size: 11px;
  color: var(--text-3);
  opacity: 0.8;
}
</style>
