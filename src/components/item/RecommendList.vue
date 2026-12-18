<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { searchProducts } from '@/api/search'
import type { SkuEsModel } from '@/types/search'

/**
 * 「看了又看」推荐横排
 *
 * 之前用的是 mock/home.ts 里的假商品（id 2001~2010），点进去是 2008.html 这种
 * 数据库里根本不存在的 skuId，详情页永远提示「商品不存在」。
 * 现在改成从检索引擎取真实商品（按热度排序），链接全部指向真实 SKU。
 * excludeId 用来把当前商品从推荐里去掉，避免"推荐自己"。
 */
const props = defineProps<{ excludeId?: number }>()

const all = ref<SkuEsModel[]>([])

const list = computed(() =>
  all.value.filter((item) => item.skuId !== props.excludeId).slice(0, 5),
)

function formatPrice(value: number): string {
  return Number(value ?? 0).toFixed(2)
}

onMounted(async () => {
  try {
    const result = await searchProducts({ pageNum: 1, sort: 'hotScore_desc' })
    all.value = result.product ?? []
  } catch {
    // 检索服务不可用时直接不显示推荐区，不再回退到假数据的商品链接
    all.value = []
  }
})
</script>

<template>
  <section v-if="list.length" class="recommend card">
    <header class="recommend__head">
      <h2 class="recommend__title">看了又看</h2>
    </header>
    <ul class="recommend__list">
      <li v-for="item in list" :key="item.skuId" class="goods">
        <RouterLink :to="`/${item.skuId}.html`" class="goods__link">
          <img :src="item.skuImg" :alt="item.skuTitle" class="goods__img" loading="lazy" />
          <p class="goods__title ellipsis-2">{{ item.skuTitle }}</p>
          <p class="price">¥{{ formatPrice(item.skuPrice) }}</p>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.recommend {
  margin-top: 20px;
  padding: 0 16px 18px;
}

.recommend__head {
  display: flex;
  align-items: center;
  height: 52px;
  border-bottom: 1px solid var(--line);
}

.recommend__title {
  font-size: 16px;
  font-weight: 600;
}

.recommend__list {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  padding-top: 14px;
}

.goods__link {
  display: block;
  padding: 8px;
  border-radius: var(--radius);
  transition: box-shadow 0.2s, transform 0.2s;
}

.goods__link:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.goods__img {
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: contain;
  background: var(--bg-soft);
  border-radius: var(--radius-sm);
}

.goods__title {
  margin-top: 8px;
  min-height: 36px;
  font-size: 12px;
  line-height: 18px;
  color: var(--text-2);
}

.goods__link:hover .goods__title {
  color: var(--brand);
}

.goods .price {
  margin-top: 4px;
  font-size: 15px;
}
</style>
