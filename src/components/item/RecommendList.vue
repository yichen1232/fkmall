<script setup lang="ts">
import { computed } from 'vue'

import { RECOMMEND_GOODS } from '@/mock/home'

/**
 * 「看了又看」推荐横排
 *
 * 现在复用首页的推荐数据（mock/home.ts），等 search 服务的推荐接口就绪后，
 * 把 RECOMMEND_GOODS 换成一次 api 调用即可，组件本身不用动。
 * excludeId 用来把当前商品从推荐里去掉，避免"推荐自己"。
 */
const props = defineProps<{ excludeId?: number }>()

const list = computed(() =>
  RECOMMEND_GOODS.filter((item) => item.id !== String(props.excludeId ?? '')).slice(0, 5),
)
</script>

<template>
  <section class="recommend card">
    <header class="recommend__head">
      <h2 class="recommend__title">看了又看</h2>
    </header>
    <ul class="recommend__list">
      <li v-for="item in list" :key="item.id" class="goods">
        <RouterLink :to="`/${item.id}.html`" class="goods__link">
          <img :src="item.image" :alt="item.title" class="goods__img" loading="lazy" />
          <p class="goods__title ellipsis-2">{{ item.title }}</p>
          <p class="price">¥{{ item.price }}</p>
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
