<script setup lang="ts">
/**
 * 面包屑
 * 老详情页 item.html 里是写死的「首页 > 手机通讯 > 手机 > 华为…」，
 * 这里改成传数组，页面自己决定层级（以后接分类接口还能做可点击层级）。
 */
interface Crumb {
  label: string
  to?: string
}

defineProps<{ items: Crumb[] }>()
</script>

<template>
  <nav class="crumb" aria-label="面包屑">
    <RouterLink to="/" class="crumb__item">首页</RouterLink>
    <template v-for="(item, index) in items" :key="`${item.label}-${index}`">
      <span class="crumb__sep" aria-hidden="true">›</span>
      <RouterLink v-if="item.to" :to="item.to" class="crumb__item">{{ item.label }}</RouterLink>
      <span v-else class="crumb__item crumb__item--current">{{ item.label }}</span>
    </template>
  </nav>
</template>

<style scoped>
.crumb {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 40px;
  font-size: 12px;
  color: var(--text-3);
  overflow: hidden;
}

.crumb__item {
  color: var(--text-3);
  white-space: nowrap;
}

a.crumb__item:hover {
  color: var(--brand);
}

.crumb__item--current {
  color: var(--text-2);
  overflow: hidden;
  text-overflow: ellipsis;
}

.crumb__sep {
  color: var(--line-strong);
}
</style>
