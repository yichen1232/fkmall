<script setup lang="ts">
import { computed } from 'vue'

/**
 * 排序 / 结果统计条
 *
 * 排序参数格式由后端定：`字段_asc|desc`（MallSearchServiceimpl 里 split("_")），
 * 可用字段：hotScore（综合）、saleCount（销量）、skuPrice（价格）。
 */
const props = defineProps<{
  sort: string
  hasStock: boolean
  total: number
}>()

const emit = defineEmits<{
  'change-sort': [sort: string]
  'toggle-stock': []
}>()

const priceAsc = computed(() => props.sort === 'skuPrice_asc')
const priceDesc = computed(() => props.sort === 'skuPrice_desc')

const options = [
  { key: 'hotScore_desc', label: '综合' },
  { key: 'saleCount_desc', label: '销量' },
]

function pickPrice() {
  emit('change-sort', priceAsc.value ? 'skuPrice_desc' : 'skuPrice_asc')
}
</script>

<template>
  <div class="sortbar card">
    <div class="sortbar__items">
      <button
        v-for="option in options"
        :key="option.key"
        type="button"
        class="sortbar__item"
        :class="{ 'is-active': sort === option.key }"
        @click="emit('change-sort', option.key)"
      >
        {{ option.label }}
      </button>

      <button
        type="button"
        class="sortbar__item"
        :class="{ 'is-active': priceAsc || priceDesc }"
        @click="pickPrice()"
      >
        价格
        <span class="sortbar__arrows">
          <i :class="{ 'is-on': priceAsc }">▲</i>
          <i :class="{ 'is-on': priceDesc }">▼</i>
        </span>
      </button>

      <label class="sortbar__stock">
        <input type="checkbox" :checked="hasStock" @change="emit('toggle-stock')" />
        仅看有货
      </label>
    </div>

    <p class="sortbar__count">
      共 <b>{{ total }}</b> 件商品
    </p>
  </div>
</template>

<style scoped>
.sortbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding: 0 16px;
  height: 44px;
}

.sortbar__items {
  display: flex;
  align-items: center;
  gap: 6px;
}

.sortbar__item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  font-size: 12px;
  color: var(--text-2);
  transition: all 0.15s;
}

.sortbar__item:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.sortbar__item.is-active {
  border-color: var(--brand);
  background: var(--brand);
  color: #fff;
}

.sortbar__arrows {
  display: inline-flex;
  flex-direction: column;
  font-size: 7px;
  line-height: 1;
}

.sortbar__arrows i {
  font-style: normal;
  color: currentColor;
  opacity: 0.45;
}

.sortbar__arrows i.is-on {
  opacity: 1;
}

.sortbar__stock {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: 6px;
  font-size: 12px;
  color: var(--text-2);
  cursor: pointer;
  user-select: none;
}

.sortbar__count {
  font-size: 12px;
  color: var(--text-3);
}

.sortbar__count b {
  color: var(--brand);
  font-size: 14px;
  margin: 0 2px;
}
</style>
