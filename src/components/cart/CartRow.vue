<script setup lang="ts">
import type { CartItem } from '@/types/cart'

/**
 * 购物车单行
 *
 * 所有交互都往父组件抛事件，组件本身不改数据 ——
 * 因为改完必须重新拉一次后端的车（勾选合计是后端算的），父组件统一处理。
 */
defineProps<{ item: CartItem; busy?: boolean }>()

const emit = defineEmits<{
  'toggle-check': [checked: boolean]
  'change-count': [num: number]
  remove: []
}>()

function formatPrice(value: number): string {
  return Number(value ?? 0).toFixed(2)
}

function step(item: CartItem, delta: number) {
  const next = item.count + delta
  if (next < 1) return
  emit('change-count', next)
}
</script>

<template>
  <div class="row">
    <label class="row__check">
      <input
        type="checkbox"
        :checked="item.check"
        :disabled="busy"
        @change="emit('toggle-check', ($event.target as HTMLInputElement).checked)"
      />
    </label>

    <RouterLink :to="`/${item.skuId}.html`" class="row__thumb">
      <img :src="item.image" :alt="item.title" loading="lazy" />
    </RouterLink>

    <div class="row__body">
      <RouterLink :to="`/${item.skuId}.html`" class="row__title ellipsis-2">{{ item.title }}</RouterLink>

      <p v-if="item.skuAttrValues && item.skuAttrValues.length" class="row__attrs">
        <span v-for="attr in item.skuAttrValues" :key="attr" class="row__attr">{{ attr }}</span>
      </p>

      <p class="row__stock">现货 · 48 小时内发货</p>
    </div>

    <div class="row__price">¥{{ formatPrice(item.price) }}</div>

    <div class="row__qty">
      <button type="button" class="row__step" :disabled="busy || item.count <= 1" @click="step(item, -1)">−</button>
      <span class="row__num">{{ item.count }}</span>
      <button type="button" class="row__step" :disabled="busy" @click="step(item, 1)">＋</button>
    </div>

    <div class="row__subtotal">¥{{ formatPrice(item.totalPrice) }}</div>

    <button type="button" class="row__del" :disabled="busy" @click="emit('remove')">删除</button>
  </div>
</template>

<style scoped>
.row {
  display: grid;
  grid-template-columns: 44px 100px minmax(0, 1fr) 100px 120px 110px 56px;
  align-items: center;
  gap: 12px;
  padding: 16px 12px;
  border-bottom: 1px solid var(--line);
  transition: background 0.15s;
}

.row:hover {
  background: var(--bg-soft);
}

.row__check {
  display: flex;
  justify-content: center;
}

.row__thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100px;
  height: 100px;
  border-radius: var(--radius-sm);
  background: var(--white);
  border: 1px solid var(--line);
  overflow: hidden;
}

.row__thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.row__body {
  min-width: 0;
}

.row__title {
  font-size: 13px;
  line-height: 20px;
  color: var(--text);
  transition: color 0.15s;
}

.row__title:hover {
  color: var(--brand);
}

.row__attrs {
  display: flex;
  gap: 6px;
  margin-top: 6px;
  flex-wrap: wrap;
}

.row__attr {
  padding: 1px 6px;
  border-radius: 2px;
  background: var(--bg-soft);
  color: var(--text-3);
  font-size: 11px;
}

.row__stock {
  margin-top: 6px;
  font-size: 11px;
  color: var(--text-3);
}

.row__price,
.row__subtotal {
  font-size: 13px;
  color: var(--text-2);
  text-align: right;
}

.row__subtotal {
  color: var(--brand);
  font-weight: 600;
}

.row__qty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 0;
}

.row__step {
  width: 28px;
  height: 28px;
  border: 1px solid var(--line-strong);
  background: var(--white);
  color: var(--text-2);
  font-size: 14px;
  line-height: 1;
  transition: all 0.15s;
}

.row__step:first-child {
  border-radius: var(--radius-sm) 0 0 var(--radius-sm);
}

.row__step:last-child {
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
}

.row__step:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.row__step:disabled {
  color: var(--text-3);
  cursor: not-allowed;
}

.row__num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 28px;
  border-top: 1px solid var(--line-strong);
  border-bottom: 1px solid var(--line-strong);
  font-size: 13px;
}

.row__del {
  font-size: 12px;
  color: var(--text-3);
}

.row__del:hover:not(:disabled) {
  color: var(--brand);
}
</style>
