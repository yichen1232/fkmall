<script setup lang="ts">
import { TRUST_ITEMS } from '@/mock/home'

/**
 * 服务保障条
 * 老首页没有这一块（老页面在 section_second 之后直接结束，连页脚都没有）。
 * 这里补上是"整体结构改一点"的部分：让首屏之下有个视觉停顿，
 * 也把电商最该讲清楚的四点（正品/物流/售后/价格）放到用户眼前。
 */
</script>

<template>
  <section class="trust container card">
    <ul class="trust__list">
      <li v-for="item in TRUST_ITEMS" :key="item.id" class="trust__item">
        <span class="trust__icon">{{ item.short }}</span>
        <div class="trust__text">
          <p class="trust__title">{{ item.title }}</p>
          <p class="trust__desc">{{ item.desc }}</p>
        </div>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.trust {
  margin-top: 20px;
  padding: 18px 16px;
}

.trust__list {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
}

.trust__item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 20px;
}

.trust__item + .trust__item {
  border-left: 1px solid var(--line);
}

.trust__icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 40px;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 16px;
  font-weight: 700;
}

.trust__title {
  font-size: 14px;
  font-weight: 600;
}

.trust__desc {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-3);
}
</style>
