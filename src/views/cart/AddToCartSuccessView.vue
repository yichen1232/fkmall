<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'

import { getSkuItem } from '@/api/item'
import type { SkuInfo } from '@/types/item'
import { useCartStore } from '@/stores/cart'

/**
 * 加购成功页（老页面 cart/templates/success.html，地址 /addToCartSuccess.html?skuId=）
 *
 * 老流程：详情页点「加入购物车」→ GET /addToCart → 302 到 cart.fkmall.work/addToCartSuccess.html?skuId=
 * 新流程：详情页 add 成功后 router.push('/addToCartSuccess.html?skuId=…')，页面长这样。
 *
 * 数据：
 *   - 商品信息复用详情页接口（/api/product/web/item/{skuId}），只取 info 那一段
 *   - 购物车件数用 pinia 里的角标（加购成功后 store 已经刷过，不再重复请求整车）
 *
 * 老页面底下还有一块「猜你喜欢」的轮播，那是 mock 的广告位，这里没搬
 * （首页已经有推荐楼层，没必要在这种结果页再放一遍假数据）。
 */
const route = useRoute()
const cartStore = useCartStore()

const loading = ref(true)
const error = ref('')
const info = ref<SkuInfo | null>(null)

/** 老地址带的是 ?skuId=，也兼容 /3.html 那种纯数字路径习惯 */
const skuId = computed(() => {
  const raw = route.query.skuId ?? route.params.skuId
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' ? value.trim() : ''
})

const cartCount = computed(() => cartStore.headerCount || cartStore.countNum)
const goCartCount = computed(() => Math.max(cartCount.value, 1))

async function load() {
  loading.value = true
  error.value = ''
  if (!skuId.value) {
    loading.value = false
    error.value = '地址里没有 skuId，可能是直接打开了这个页面。'
    return
  }
  try {
    const data = await getSkuItem(skuId.value)
    info.value = data.info ?? null
    if (!info.value) {
      error.value = `没查到 skuId=${skuId.value} 的商品信息。`
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '商品信息加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  // 角标以服务端为准：加购是在详情页调的接口，这里只补一次轻量查询
  cartStore.refreshCount()
  load()
})
</script>

<template>
  <div class="add-success container">
    <!-- 顶部「已加入」提示条 -->
    <section class="banner card">
      <p class="banner__icon">✓</p>
      <div class="banner__text">
        <h1 class="banner__title">商品已成功加入购物车</h1>
        <p class="banner__desc">
          购物车里现在有 <b>{{ goCartCount }}</b> 件商品，可以继续挑，也可以直接去结算。
        </p>
      </div>
      <div class="banner__actions">
        <RouterLink to="/cart.html" class="btn-brand">去购物车结算</RouterLink>
        <RouterLink to="/" class="banner__link">继续购物</RouterLink>
      </div>
    </section>

    <!-- 刚加的那件商品 -->
    <section class="goods card">
      <h2 class="goods__head">刚加入的商品</h2>

      <p v-if="loading" class="goods__text">正在读取商品信息…</p>
      <p v-else-if="error" class="goods__text goods__text--warn">
        {{ error }}（不影响加购结果，去购物车看一眼即可）
      </p>

      <article v-else-if="info" class="goods__row">
        <RouterLink :to="`/${info.skuId}.html`" class="goods__thumb">
          <img :src="info.skuDefaultImg" :alt="info.skuName" loading="lazy" />
        </RouterLink>

        <div class="goods__body">
          <RouterLink :to="`/${info.skuId}.html`" class="goods__name ellipsis-2">
            {{ info.skuTitle || info.skuName }}
          </RouterLink>
          <p class="goods__meta">
            <span>数量 ×1</span>
            <span v-if="info.skuSubtitle" class="goods__sub ellipsis">{{ info.skuSubtitle }}</span>
          </p>
        </div>

        <p class="goods__price">¥{{ Number(info.price ?? 0).toFixed(2) }}</p>

        <RouterLink :to="`/${info.skuId}.html`" class="goods__again">再看看</RouterLink>
      </article>
    </section>

    <!-- 下一步去哪儿 -->
    <section class="next card">
      <h2 class="next__head">接下来</h2>
      <div class="next__list">
        <RouterLink to="/cart.html" class="next__item">
          <b>去购物车</b>
          <span>改数量、勾选商品、看合计</span>
        </RouterLink>
        <RouterLink to="/toTrade" class="next__item">
          <b>去结算</b>
          <span>选收货地址、提交订单</span>
        </RouterLink>
        <RouterLink to="/memberOrder.html" class="next__item">
          <b>我的订单</b>
          <span>查历史订单和待付款</span>
        </RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.add-success {
  padding-top: 16px;
  padding-bottom: 40px;
}

/* 顶部提示条 */
.banner {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 22px 24px;
  border-top: 3px solid #2ba471;
}

.banner__icon {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: #2ba471;
  color: #fff;
  font-size: 22px;
  line-height: 44px;
  text-align: center;
}

.banner__text {
  min-width: 0;
}

.banner__title {
  font-size: 20px;
  font-weight: 700;
}

.banner__desc {
  margin-top: 6px;
  font-size: 13px;
  color: var(--text-2);
}

.banner__desc b {
  color: var(--brand);
}

.banner__actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-left: auto;
}

.banner__link {
  font-size: 13px;
  color: var(--text-3);
}

.banner__link:hover {
  color: var(--brand);
}

/* 刚加入的商品 */
.goods {
  margin-top: 14px;
  padding: 16px 20px 6px;
}

.goods__head {
  font-size: 15px;
  font-weight: 600;
}

.goods__text {
  padding: 20px 0;
  font-size: 13px;
  color: var(--text-2);
}

.goods__text--warn {
  color: var(--brand);
}

.goods__row {
  display: grid;
  grid-template-columns: 84px minmax(0, 1fr) 110px 80px;
  align-items: center;
  gap: 16px;
  padding: 16px 0 18px;
}

.goods__thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 84px;
  height: 84px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--white);
  overflow: hidden;
}

.goods__thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.goods__name {
  font-size: 14px;
  line-height: 20px;
  color: var(--text);
}

.goods__name:hover {
  color: var(--brand);
}

.goods__meta {
  display: flex;
  gap: 12px;
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
}

.goods__sub {
  max-width: 320px;
}

.goods__price {
  font-size: 16px;
  font-weight: 600;
  color: var(--brand);
  text-align: right;
}

.goods__again {
  height: 30px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  font-size: 12px;
  line-height: 30px;
  text-align: center;
  color: var(--text-2);
}

.goods__again:hover {
  border-color: var(--brand);
  color: var(--brand);
}

/* 接下来 */
.next {
  margin-top: 14px;
  padding: 16px 20px 20px;
}

.next__head {
  font-size: 15px;
  font-weight: 600;
}

.next__list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 14px;
}

.next__item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  transition: border-color 0.2s, background 0.2s;
}

.next__item:hover {
  border-color: var(--brand);
  background: var(--white);
}

.next__item b {
  font-size: 14px;
  color: var(--text);
}

.next__item span {
  font-size: 12px;
  color: var(--text-3);
}
</style>
