<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import FilterPanel from '@/components/search/FilterPanel.vue'
import SortBar from '@/components/search/SortBar.vue'
import ProductGrid from '@/components/search/ProductGrid.vue'
import PaginationBar from '@/components/search/PaginationBar.vue'

import { searchProducts } from '@/api/search'
import type { SearchResult } from '@/types/search'

/**
 * 搜索页
 *
 * 设计原则：**URL 是唯一状态源**
 *   - 所有筛选/排序/分页都写进 route.query，页面自己不做本地过滤；
 *   - 改了 query -> watch 触发 -> 请求后端 ES -> 渲染。
 *   好处：刷新、分享链接、浏览器后退全都能还原。
 *
 * 参数和后端 SearchParam 一一对应：
 *   keyword / brandId(多个) / catalog3Id / attrs(attrId_值, 多个) /
 *   sort(字段_asc|desc) / hasStock(1) / skuPrice(0-1000) / pageNum
 */
const route = useRoute()
const router = useRouter()

const loading = ref(true)
const error = ref('')
const result = ref<SearchResult | null>(null)

/* ---------------- 从 URL 解析条件 ---------------- */
function asString(value: unknown): string {
  if (Array.isArray(value)) return value[0] ? String(value[0]) : ''
  return value === null || value === undefined ? '' : String(value)
}

function asList(value: unknown): string[] {
  if (Array.isArray(value)) return value.map((item) => String(item)).filter(Boolean)
  return value === null || value === undefined || value === '' ? [] : [String(value)]
}

const keyword = computed(() => asString(route.query.keyword))
const sort = computed(() => asString(route.query.sort) || 'hotScore_desc')
const pageNum = computed(() => Math.max(1, Number(asString(route.query.pageNum) || 1)))
const hasStock = computed(() => asString(route.query.hasStock) === '1')
const catalog1Id = computed(() => asString(route.query.catalog1Id))
const catalog3Id = computed(() => asString(route.query.catalog3Id))
const brandIds = computed(() => asList(route.query.brandId))
const attrs = computed(() => asList(route.query.attrs))

/* ---------------- 请求 ---------------- */
async function load() {
  loading.value = true
  error.value = ''
  try {
    result.value = await searchProducts({
      keyword: keyword.value || undefined,
      brandId: brandIds.value,
      catalog3Id: catalog3Id.value || undefined,
      attrs: attrs.value,
      sort: sort.value,
      hasStock: hasStock.value ? 1 : undefined,
      pageNum: pageNum.value,
    })
  } catch {
    error.value = '检索失败。检查：1) fkmall-search 是否在 12000 端口运行；2) ES(9200) 是否可连；3) WebSearchController 是否已编译生效。'
    result.value = null
  } finally {
    loading.value = false
  }
}

watch(
  () => route.fullPath,
  () => {
    if (route.path === '/list.html' || route.path === '/search') load()
  },
  { immediate: true },
)

/* ---------------- 改条件：统一走 URL ---------------- */
type QueryValue = string | string[] | undefined

function pushQuery(patch: Record<string, QueryValue>) {
  const next: Record<string, QueryValue> = {}
  for (const [key, value] of Object.entries(route.query)) {
    if (value === null || value === undefined) continue
    next[key] = Array.isArray(value) ? value.map((item) => String(item)) : String(value)
  }

  for (const [key, value] of Object.entries(patch)) {
    const empty = value === undefined || (Array.isArray(value) && value.length === 0)
    if (empty) delete next[key]
    else next[key] = value
  }

  // 换筛选条件一律回到第 1 页（分页自身除外）
  if (!('pageNum' in patch)) delete next.pageNum

  router.push({ path: '/list.html', query: next })
}

function toggleBrand(brandId: string) {
  const set = new Set(brandIds.value)
  if (set.has(brandId)) set.delete(brandId)
  else set.add(brandId)
  pushQuery({ brandId: [...set] })
}

/** 同一个属性组只能选一个值（京东就是这样），换值等于替换 */
function toggleAttr(attrId: string, value: string) {
  const token = `${attrId}_${value}`
  const others = attrs.value.filter((item) => !item.startsWith(`${attrId}_`))
  const exists = attrs.value.includes(token)
  pushQuery({ attrs: exists ? others : [...others, token] })
}

function pickCatalog(catalogId: string) {
  pushQuery({ catalog3Id: catalog3Id.value === catalogId ? undefined : catalogId })
}

function changeSort(nextSort: string) {
  pushQuery({ sort: nextSort === 'hotScore_desc' ? undefined : nextSort })
}

function toggleStock() {
  pushQuery({ hasStock: hasStock.value ? undefined : '1' })
}

function goPage(page: number) {
  pushQuery({ pageNum: String(page) })
}

function clearAll() {
  router.push({ path: '/list.html', query: keyword.value ? { keyword: keyword.value } : {} })
}

/* ---------------- 已选条件的 chips ---------------- */
interface Chip {
  key: string
  value?: string
  text: string
}

const chips = computed<Chip[]>(() => {
  const list: Chip[] = []

  if (keyword.value) list.push({ key: 'keyword', text: `关键词：${keyword.value}` })

  if (catalog3Id.value) {
    const hit = result.value?.catalogs?.find((catalog) => String(catalog.catalogId) === catalog3Id.value)
    list.push({ key: 'catalog3Id', text: `分类：${hit?.catalogName ?? catalog3Id.value}` })
  }

  for (const brandId of brandIds.value) {
    const hit = result.value?.brands?.find((brand) => String(brand.brandId) === brandId)
    list.push({ key: 'brandId', value: brandId, text: `品牌：${hit?.brandName ?? brandId}` })
  }

  for (const token of attrs.value) {
    const [attrId, value] = token.split('_')
    const hit = result.value?.attrs?.find((attr) => String(attr.attrId) === attrId)
    list.push({ key: 'attrs', value: token, text: `${hit?.attrName ?? attrId}：${value ?? ''}` })
  }

  if (hasStock.value) list.push({ key: 'hasStock', text: '仅看有货' })

  return list
})

function removeChip(chip: Chip) {
  if (chip.key === 'brandId' && chip.value) {
    pushQuery({ brandId: brandIds.value.filter((id) => id !== chip.value) })
    return
  }
  if (chip.key === 'attrs' && chip.value) {
    pushQuery({ attrs: attrs.value.filter((token) => token !== chip.value) })
    return
  }
  pushQuery({ [chip.key]: undefined })
}

const total = computed(() => result.value?.total ?? 0)
const showEmpty = computed(() => !loading.value && !error.value && total.value === 0)
</script>

<template>
  <div class="search container">
    <header class="search__head">
      <h1 class="search__title">
        <template v-if="keyword">“{{ keyword }}” 的搜索结果</template>
        <template v-else>全部商品</template>
      </h1>
      <p v-if="!loading && !error" class="search__sub">共 {{ total }} 件商品</p>
    </header>

    <p v-if="catalog1Id" class="search__notice">
      当前带的是「一级分类」参数（catalog1Id={{ catalog1Id }}），检索服务只支持三级分类（catalog3Id），
      所以先按全部商品展示 —— 在左侧菜单里继续点到三级分类才会真正过滤。
    </p>

    <!-- 已选条件 -->
    <div v-if="chips.length" class="chips">
      <span class="chips__label">已选条件</span>
      <button v-for="chip in chips" :key="`${chip.key}-${chip.value ?? ''}`" type="button" class="chips__item" @click="removeChip(chip)">
        {{ chip.text }}
        <span class="chips__x" aria-hidden="true">×</span>
      </button>
      <button type="button" class="chips__clear" @click="clearAll()">清空全部</button>
    </div>

    <FilterPanel
      :brands="result?.brands ?? null"
      :attrs="result?.attrs ?? null"
      :catalogs="result?.catalogs ?? null"
      :selected-brand-ids="brandIds"
      :selected-attrs="attrs"
      :selected-catalog-id="catalog3Id"
      @toggle-brand="toggleBrand"
      @toggle-attr="toggleAttr"
      @pick-catalog="pickCatalog"
      @clear="clearAll()"
    />

    <SortBar
      :sort="sort"
      :has-stock="hasStock"
      :total="total"
      @change-sort="changeSort"
      @toggle-stock="toggleStock"
    />

    <!-- 状态 -->
    <div v-if="loading" class="state card">
      <p>正在检索…</p>
    </div>

    <div v-else-if="error" class="state card">
      <p class="state__title">检索失败</p>
      <p class="state__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load()">重试</button>
    </div>

    <div v-else-if="showEmpty" class="state card">
      <p class="state__title">没有找到相关商品</p>
      <p class="state__text">
        试试：减少筛选条件、换个关键词，或者去
        <RouterLink to="/" class="state__link">首页</RouterLink> 逛逛。
      </p>
    </div>

    <template v-else>
      <ProductGrid :products="result?.product ?? null" />
      <PaginationBar
        :page-num="result?.pageNum ?? pageNum"
        :total-pages="result?.totalPages ?? 1"
        @go="goPage"
      />
    </template>
  </div>
</template>

<style scoped>
.search {
  padding-top: 8px;
  padding-bottom: 24px;
}

.search__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 44px;
}

.search__title {
  font-size: 18px;
  font-weight: 600;
}

.search__sub {
  font-size: 12px;
  color: var(--text-3);
}

.search__notice {
  margin-bottom: 10px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: #fff8e6;
  border: 1px solid #ffe1a8;
  color: #8a6116;
  font-size: 12px;
  line-height: 1.8;
}

/* 已选条件 */
.chips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  padding: 8px 12px;
  border-radius: var(--radius) var(--radius) 0 0;
  background: var(--white);
  border-bottom: 1px solid var(--line);
}

.chips__label {
  font-size: 12px;
  color: var(--text-3);
}

.chips__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 8px;
  border: 1px solid var(--brand);
  border-radius: 2px;
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
}

.chips__x {
  font-size: 13px;
  line-height: 1;
}

.chips__clear {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.chips__clear:hover {
  color: var(--brand);
}

/* 状态块 */
.state {
  margin-top: 12px;
  padding: 60px 24px;
  text-align: center;
}

.state__title {
  margin-bottom: 10px;
  font-size: 16px;
  font-weight: 600;
}

.state__text {
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-2);
}

.state__link {
  color: var(--brand);
}
</style>
