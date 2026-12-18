<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { searchProducts } from '@/api/search'
import type { SkuEsModel } from '@/types/search'

/**
 * 为你推荐
 *
 * 之前用的是 mock/home.ts 里的假商品（id 2001~2010），点进去是 2008.html 这种
 * 数据库里不存在的 skuId，详情页自然显示「商品不存在」。
 * 现在直接从检索引擎取真实商品（按热度排序），「换一批」= 翻到下一页真实结果。
 */
const LIST_SIZE = 10

const all = ref<SkuEsModel[]>([])
const pageNum = ref(1)
const totalPages = ref(1)
const loading = ref(true)

const visible = computed(() => all.value.slice(0, LIST_SIZE))

function formatPrice(value: number): string {
  return Number(value ?? 0).toFixed(2)
}

async function load(page: number) {
  loading.value = true
  try {
    const result = await searchProducts({ pageNum: page, sort: 'hotScore_desc' })
    const items = result.product ?? []
    if (items.length > 0) {
      all.value = items
      pageNum.value = page
      totalPages.value = Math.max(1, Number(result.totalPages) || 1)
    }
  } catch {
    // 检索服务不可用：保留已加载的数据（首次失败则整块不显示）
  } finally {
    loading.value = false
  }
}

function shuffle() {
  if (loading.value) return
  const next = pageNum.value >= totalPages.value ? 1 : pageNum.value + 1
  load(next)
}

onMounted(() => load(1))
</script>

<template>
  <section v-if="visible.length" class="recommend container card">
    <header class="recommend__head">
      <h2 class="recommend__title">为你推荐</h2>
      <span class="recommend__sub">根据你的浏览与购买偏好推荐</span>
      <button type="button" class="recommend__refresh" :disabled="loading" @click="shuffle()">
        <span class="recommend__refresh-icon">⟳</span>
        换一批
      </button>
    </header>

    <ul class="recommend__grid">
      <li v-for="item in visible" :key="item.skuId" class="card-item">
        <RouterLink :to="`/${item.skuId}.html`" class="card-item__link">
          <img :src="item.skuImg" :alt="item.skuTitle" class="card-item__img" loading="lazy" />
          <p class="card-item__title ellipsis-2">{{ item.skuTitle }}</p>
          <p class="card-item__price">
            <span class="price">¥{{ formatPrice(item.skuPrice) }}</span>
          </p>
          <span v-if="item.brandName" class="card-item__tag">{{ item.brandName }}</span>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.recommend {
  margin-top: 20px;
  padding: 0 16px 20px;
}

.recommend__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 62px;
  border-bottom: 1px solid var(--line);
}

.recommend__title {
  font-size: 20px;
  font-weight: 700;
}

.recommend__sub {
  font-size: 13px;
  color: var(--text-3);
}

.recommend__refresh {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  align-self: center;
  height: 28px;
  padding: 0 12px;
  border-radius: 14px;
  border: 1px solid var(--line-strong);
  font-size: 12px;
  color: var(--text-2);
  transition: all 0.2s;
}

.recommend__refresh:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.recommend__refresh:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.recommend__refresh-icon {
  font-size: 13px;
}

.recommend__grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  padding-top: 16px;
}

.card-item__link {
  position: relative;
  display: block;
  padding: 10px;
  border-radius: var(--radius);
  transition: box-shadow 0.2s, transform 0.2s;
}

.card-item__link:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.card-item__img {
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: contain;
  background: var(--bg-soft);
  border-radius: var(--radius-sm);
}

.card-item__title {
  margin-top: 8px;
  min-height: 36px;
  font-size: 13px;
  line-height: 18px;
  color: var(--text-2);
}

.card-item__link:hover .card-item__title {
  color: var(--brand);
}

.card-item__price {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 6px;
  font-size: 16px;
}

.card-item__tag {
  position: absolute;
  top: 16px;
  left: 16px;
  max-width: 80px;
  padding: 1px 6px;
  border-radius: 2px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
