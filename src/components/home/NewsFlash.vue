<script setup lang="ts">
import { computed, ref } from 'vue'

import { NEWS_NOTICE, NEWS_PROMOTION } from '@/mock/home'

/**
 * 快报 / 公告（对应老页面 .header_new）
 * 老实现是 $.hover 切 class + show/hide；这里是 tab 状态 + 计算属性。
 */
const tabs = [
  { key: 'promotion', label: '促销' },
  { key: 'notice', label: '公告' },
] as const

type TabKey = (typeof tabs)[number]['key']

const active = ref<TabKey>('promotion')

const list = computed(() => (active.value === 'promotion' ? NEWS_PROMOTION : NEWS_NOTICE))
</script>

<template>
  <div class="news card">
    <div class="news__head">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="news__tab"
        :class="{ 'is-active': active === tab.key }"
        @click="active = tab.key"
      >
        {{ tab.label }}
      </button>
      <RouterLink to="/sitemap" class="news__more">更多 ›</RouterLink>
    </div>

    <ul class="news__list">
      <li v-for="item in list" :key="item.id" class="news__item">
        <RouterLink to="/sitemap" class="news__text ellipsis">{{ item.text }}</RouterLink>
        <span class="news__time">{{ item.time }}</span>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.news {
  display: flex;
  flex-direction: column;
  flex: 1 1 auto;
  min-height: 0;
  padding: 10px 12px;
}

.news__head {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 6px;
  border-bottom: 1px solid var(--line);
}

.news__tab {
  position: relative;
  font-size: 13px;
  color: var(--text-2);
  padding-bottom: 4px;
}

.news__tab.is-active {
  color: var(--brand);
  font-weight: 600;
}

.news__tab.is-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  border-radius: 1px;
  background: var(--brand);
}

.news__more {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.news__more:hover {
  color: var(--brand);
}

.news__list {
  flex: 1;
  min-height: 0;
  padding-top: 4px;
  overflow: hidden;
}

.news__item {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 24px;
  font-size: 12px;
}

.news__text {
  flex: 1;
  min-width: 0;
  color: var(--text-2);
  transition: color 0.15s;
}

.news__text:hover {
  color: var(--brand);
}

.news__time {
  flex: 0 0 auto;
  color: var(--text-3);
  font-size: 11px;
}
</style>
