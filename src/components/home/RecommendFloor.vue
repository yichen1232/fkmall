<script setup lang="ts">
import { computed, ref } from 'vue'

import { RECOMMEND_GOODS } from '@/mock/home'
import type { GoodsCard } from '@/types/home'

/**
 * 为你推荐
 *
 * 老首页只有"秒杀"一个楼层，这里补一个推荐楼层，
 * 目的是给"商品卡"组件定一个可复用的位子 —— 首页、搜索页、详情页的"看了又看"
 * 都能用同一个卡片结构，只是数据来源不同。
 *
 * 真实数据将来来自 search 服务的检索接口（首页推荐一般是查全部 + 排序），
 * 现在先用本地数据 + "换一批"，交互先跑通。
 */
const all = ref<GoodsCard[]>([...RECOMMEND_GOODS])
const batch = ref(0)

const LIST_SIZE = 10

const visible = computed(() => {
  const total = all.value.length
  if (total === 0) return []
  const offset = (batch.value * LIST_SIZE) % total
  const result: GoodsCard[] = []
  for (let i = 0; i < Math.min(LIST_SIZE, total); i += 1) {
    const item = all.value[(offset + i) % total]
    if (item) result.push(item)
  }
  return result
})

function shuffle() {
  // 洗牌 + 换批次，两种都有：洗牌换个组合，批次换个起点
  const list = [...all.value]
  for (let i = list.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1))
    const a = list[i]
    const b = list[j]
    if (a && b) {
      list[i] = b
      list[j] = a
    }
  }
  all.value = list
  batch.value += 1
}
</script>

<template>
  <section class="recommend container card">
    <header class="recommend__head">
      <h2 class="recommend__title">为你推荐</h2>
      <span class="recommend__sub">根据你的浏览与购买偏好推荐</span>
      <button type="button" class="recommend__refresh" @click="shuffle()">
        <span class="recommend__refresh-icon">⟳</span>
        换一批
      </button>
    </header>

    <ul class="recommend__grid">
      <li v-for="item in visible" :key="item.id" class="card-item">
        <RouterLink :to="`/${item.id}.html`" class="card-item__link">
          <img :src="item.image" :alt="item.title" class="card-item__img" loading="lazy" />
          <p class="card-item__title ellipsis-2">{{ item.title }}</p>
          <p class="card-item__price">
            <span class="price">¥{{ item.price }}</span>
            <s v-if="item.originPrice" class="price-origin">¥{{ item.originPrice }}</s>
          </p>
          <span class="card-item__tag">自营</span>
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

.recommend__refresh:hover {
  border-color: var(--brand);
  color: var(--brand);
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

.card-item__price .price-origin {
  font-size: 12px;
}

.card-item__tag {
  position: absolute;
  top: 16px;
  left: 16px;
  padding: 1px 6px;
  border-radius: 2px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
}
</style>
