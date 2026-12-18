<script setup lang="ts">
import type { SkuEsModel } from '@/types/search'

/**
 * 商品网格（每页 16 条，4 列，和 EsConstant.PRODUCT_PAGE_SIZE 一致）
 *
 * 注意 skuTitle：命中关键词时后端会返回带高亮标签的原始 HTML
 * （实测是 `<b style='color:red'>华为</b>`，老 list.html 用的是 th:utext 按 HTML 渲染），
 * 所以这里必须 v-html。**风险点**：如果以后 ES 的 highlight 配置放开成用户可控内容，
 * 就得换成"先转义再插标记"的做法；当前是自家 ES 按关键词包标签，可控。
 */
defineProps<{ products: SkuEsModel[] | null }>()

function formatPrice(value: number): string {
  return Number(value).toFixed(2)
}
</script>

<template>
  <ul class="grid">
    <li v-for="product in products ?? []" :key="product.skuId" class="cell">
      <RouterLink :to="`/${product.skuId}.html`" class="cell__link">
        <div class="cell__imgbox">
          <img :src="product.skuImg" :alt="product.skuTitle" class="cell__img" loading="lazy" />
          <span v-if="!product.hasStock" class="cell__soldout">无货</span>
        </div>

        <p class="cell__price">
          <span class="cell__yen">¥</span>{{ formatPrice(product.skuPrice) }}
        </p>

        <p class="cell__title" v-html="product.skuTitle"></p>

        <p class="cell__meta">
          <span v-if="product.brandName" class="cell__brand">{{ product.brandName }}</span>
          <span class="cell__sale">已售 {{ product.saleCount ?? 0 }}</span>
        </p>
      </RouterLink>
    </li>
  </ul>
</template>

<style scoped>
.grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 12px;
}

.cell {
  border-radius: var(--radius);
  background: var(--white);
  overflow: hidden;
  transition: box-shadow 0.2s, transform 0.2s;
}

.cell:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.cell__link {
  display: block;
  padding: 16px 16px 14px;
}

.cell__imgbox {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 200px;
}

.cell__img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.cell__soldout {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.72);
  color: var(--text-3);
  font-size: 14px;
  letter-spacing: 2px;
}

.cell__price {
  margin-top: 10px;
  color: var(--brand);
  font-size: 20px;
  font-weight: 700;
}

.cell__yen {
  font-size: 13px;
  margin-right: 1px;
}

.cell__title {
  margin-top: 6px;
  min-height: 40px;
  font-size: 13px;
  line-height: 20px;
  color: var(--text-2);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* 关键词高亮：后端返回的是 <b style='color:red'>…</b>，这里统一成品牌红 */
.cell__title :deep(b),
.cell__title :deep(em),
.cell__title :deep(strong) {
  font-style: normal;
  font-weight: 600;
  color: var(--brand);
}

.cell__link:hover .cell__title {
  color: var(--brand);
}

.cell__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  font-size: 11px;
  color: var(--text-3);
}

.cell__brand {
  padding: 1px 6px;
  border: 1px solid var(--line-strong);
  border-radius: 2px;
}
</style>
