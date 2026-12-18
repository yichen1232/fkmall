<script setup lang="ts">
import { SERVICES } from '@/mock/home'

/**
 * 生活服务 12 宫格（对应老页面 .ser_box 那一片）
 * 图标用"圆形底 + 单字"实现的：项目里没有配套图标字体，
 * 与其塞一堆 emoji，不如用品牌色圆圈，风格统一又不依赖资源。
 */
</script>

<template>
  <div class="services card">
    <div class="services__head">
      <span class="services__title">生活服务</span>
      <RouterLink to="/sitemap" class="services__more">全部 ›</RouterLink>
    </div>
    <ul class="services__grid">
      <li v-for="item in SERVICES" :key="item.id">
        <RouterLink to="/sitemap" class="service">
          <span class="service__icon" :style="{ background: item.color }">{{ item.short }}</span>
          <span class="service__label">{{ item.label }}</span>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.services {
  flex: 0 0 168px;
  padding: 8px 12px;
}

.services__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.services__title {
  font-size: 13px;
  font-weight: 600;
}

.services__more {
  font-size: 12px;
  color: var(--text-3);
}

.services__more:hover {
  color: var(--brand);
}

.services__grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px 0;
}

.service {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}

.service__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  transition: transform 0.2s;
}

.service:hover .service__icon {
  transform: translateY(-2px);
}

.service__label {
  font-size: 10px;
  color: var(--text-2);
}

.service:hover .service__label {
  color: var(--brand);
}
</style>
