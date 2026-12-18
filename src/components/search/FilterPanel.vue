<script setup lang="ts">
import type { SearchBrand, SearchAttr, SearchCatalog } from '@/types/search'

/**
 * 左侧/顶部的筛选面板：分类、品牌、属性
 *
 * 和老 list.html 的三块一一对应（分类 catalog3Id、品牌 brandId、属性 attrs=attrId_值）。
 * 所有筛选都通过修改 URL query 生效，页面不做本地过滤 —— 后端 ES 才是唯一数据源，
 * 这样刷新、分享、后退都能还原结果。
 */
const props = defineProps<{
  brands: SearchBrand[] | null
  attrs: SearchAttr[] | null
  catalogs: SearchCatalog[] | null
  selectedBrandIds: string[]
  selectedAttrs: string[]
  selectedCatalogId: string
}>()

const emit = defineEmits<{
  'toggle-brand': [brandId: string]
  'toggle-attr': [attrId: string, value: string]
  'pick-catalog': [catalogId: string]
  clear: []
}>()

function isBrandActive(brandId: number): boolean {
  return props.selectedBrandIds.includes(String(brandId))
}

function isAttrActive(attrId: number, value: string): boolean {
  return props.selectedAttrs.includes(`${attrId}_${value}`)
}

function isCatalogActive(catalogId: number): boolean {
  return props.selectedCatalogId === String(catalogId)
}

const hasAny = () =>
  (props.catalogs?.length ?? 0) + (props.brands?.length ?? 0) + (props.attrs?.length ?? 0) > 0
</script>

<template>
  <section v-if="hasAny()" class="filter card">
    <!-- 分类 -->
    <div v-if="catalogs && catalogs.length" class="filter__row">
      <span class="filter__label">分类</span>
      <div class="filter__values">
        <button
          v-for="catalog in catalogs"
          :key="catalog.catalogId"
          type="button"
          class="chip"
          :class="{ 'is-active': isCatalogActive(catalog.catalogId) }"
          @click="emit('pick-catalog', String(catalog.catalogId))"
        >
          {{ catalog.catalogName }}
        </button>
      </div>
    </div>

    <!-- 品牌 -->
    <div v-if="brands && brands.length" class="filter__row">
      <span class="filter__label">品牌</span>
      <div class="filter__values">
        <button
          v-for="brand in brands"
          :key="brand.brandId"
          type="button"
          class="chip chip--brand"
          :class="{ 'is-active': isBrandActive(brand.brandId) }"
          :title="brand.brandName"
          @click="emit('toggle-brand', String(brand.brandId))"
        >
          <img v-if="brand.brandImg" :src="brand.brandImg" :alt="brand.brandName" class="chip__img" />
          <span>{{ brand.brandName }}</span>
        </button>
      </div>
    </div>

    <!-- 属性 -->
    <div v-for="attr in attrs" :key="attr.attrId" class="filter__row">
      <span class="filter__label">{{ attr.attrName }}</span>
      <div class="filter__values">
        <button
          v-for="value in attr.attrValue"
          :key="value"
          type="button"
          class="chip"
          :class="{ 'is-active': isAttrActive(attr.attrId, value) }"
          @click="emit('toggle-attr', String(attr.attrId), value)"
        >
          {{ value }}
        </button>
      </div>
    </div>

    <button type="button" class="filter__clear" @click="emit('clear')">清空筛选</button>
  </section>
</template>

<style scoped>
.filter {
  position: relative;
  padding: 10px 16px 12px;
}

.filter__row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 6px 0;
}

.filter__row + .filter__row {
  border-top: 1px dashed var(--line);
}

.filter__label {
  flex: 0 0 56px;
  padding-top: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.filter__values {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  flex: 1;
  min-width: 0;
}

.chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 10px;
  border: 1px solid transparent;
  border-radius: 2px;
  background: var(--bg-soft);
  font-size: 12px;
  color: var(--text-2);
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: all 0.15s;
}

.chip:hover {
  color: var(--brand);
  border-color: #ffd3cf;
}

.chip.is-active {
  background: var(--brand-tint);
  border-color: var(--brand);
  color: var(--brand);
  font-weight: 600;
}

.chip__img {
  width: 18px;
  height: 18px;
  object-fit: contain;
}

.filter__clear {
  position: absolute;
  right: 16px;
  top: 12px;
  font-size: 12px;
  color: var(--text-3);
}

.filter__clear:hover {
  color: var(--brand);
}
</style>
