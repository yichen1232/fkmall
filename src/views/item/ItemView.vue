<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import BreadCrumb from '@/components/item/BreadCrumb.vue'
import Gallery from '@/components/item/Gallery.vue'
import PriceBox from '@/components/item/PriceBox.vue'
import SkuSelector from '@/components/item/SkuSelector.vue'
import ServiceTags from '@/components/item/ServiceTags.vue'
import DetailTabs from '@/components/item/DetailTabs.vue'
import RecommendList from '@/components/item/RecommendList.vue'

import { getSkuItem } from '@/api/item'
import { useCartStore } from '@/stores/cart'
import type { SkuItemVo } from '@/types/item'

/**
 * 商品详情页
 *
 * 和老 templates/item.html 的关系：
 *   - 数据完全一样：都来自 skuInfoService.item(skuId)（这边走 WebItemController 的 JSON）
 *   - 老页面用 Thymeleaf 拼 HTML，这边用组件拼
 *   - SKU 切换：老页面是整页跳转 /{skuId}.html，这边是 router.replace 改 URL + 重新拉数据
 *     （URL 依旧是 /item/{skuId}，刷新/分享都能还原）
 *
 * 服务依赖：只需要 fkmall-product。
 * 秒杀信息（seckillSkuVo）后端已 try-catch 降级，秒杀服务没起就是 null，页面自动不显示秒杀价。
 */
const route = useRoute()
const router = useRouter()
const cartStore = useCartStore()

const loading = ref(true)
const error = ref('')
const data = ref<SkuItemVo | null>(null)
const notice = ref('')
const adding = ref(false)
let noticeTimer: number | undefined

const skuId = computed(() => String(route.params.skuId ?? ''))

/** 面包屑：类目名后端没给，先用"商品详情"占位，后面接分类接口再补层级 */
const crumbs = computed(() => [{ label: '商品详情' }])

async function load() {
  loading.value = true
  error.value = ''
  data.value = null
  try {
    data.value = await getSkuItem(skuId.value)
  } catch {
    error.value = `没拿到 skuId=${skuId.value} 的数据。检查：1) fkmall-product 是否在 10000 端口运行；2) WebItemController 是否已编译生效；3) 这个 skuId 在 pms_sku_info 里是否存在。`
  } finally {
    loading.value = false
  }
}

/** SKU 选择收敛到唯一 sku 时切换：改 URL（不新增历史记录），watch 会重新加载 */
function onSkuChange(nextSkuId: number) {
  router.replace(`/${nextSkuId}.html`)
}

function showNotice(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2600)
}

/**
 * 加入购物车：调 cart 服务，成功后**留在当前页**只弹一条提示
 *
 * 以前是 router.push('/addToCartSuccess.html?skuId=…') 跳「加购成功页」，
 * 京东是原地弹提示 + 角标 +1，不打断浏览。所以：
 *   - 「加入购物车」→ 成功后 showNotice('已成功加入购物车')，页面不跳
 *   - 「立即购买」→ 直接去购物车结算（goCheckout = true），这个保留跳转
 * 角标不用手动改：cartStore.add() 内部会重新拉一次 countNum 并写进 headerCount。
 *
 * ! 注意：/addToCartSuccess.html 路由还留着（老地址/书签仍能打开），只是不再主动跳过去。
 */
async function addToCart(goCheckout = false) {
  const info = data.value?.info
  if (!info || adding.value) return

  adding.value = true
  try {
    await cartStore.add(info.skuId, 1)
    if (goCheckout) {
      router.push('/cart.html')
      return
    }
    showNotice('已成功加入购物车')
  } catch (e) {
    showNotice(e instanceof Error ? e.message : '加入购物车失败，确认 fkmall-cart(40000) 是否启动')
  } finally {
    adding.value = false
  }
}

watch(skuId, () => {
  if (skuId.value) load()
})

onMounted(load)
</script>

<template>
  <div class="item container">
    <BreadCrumb :items="crumbs" />

    <!-- 加载中 -->
    <div v-if="loading" class="panel card">
      <p class="panel__text">正在加载商品…</p>
    </div>

    <!-- 出错 -->
    <div v-else-if="error" class="panel card">
      <p class="panel__title">商品加载失败</p>
      <p class="panel__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load()">重试</button>
    </div>

    <!-- 正常 -->
    <template v-else-if="data && data.info">
      <!--
        版式对齐京东详情页：
          左列 = 主图 + 买家评价 / 规格参数 / 图文详情 / 售后保障 + 看了又看  （跟着页面滚）
          右列 = 标题 / 价格 / 规格选择 / 服务 / 数量 / 加购与购买              （sticky，不随滚轮走）
      -->
      <section class="detail">
        <div class="detail__left">
          <div class="gallery-card card">
            <Gallery :images="data.images" :fallback="data.info.skuDefaultImg" />
          </div>

          <DetailTabs
            :group-attrs="data.groupAttrs"
            :desc="data.desc"
            :spu-id="data.info.spuId"
          />

          <RecommendList :exclude-id="data.info.skuId" />
        </div>

        <aside class="detail__right">
          <div class="info card">
            <h1 class="info__title">{{ data.info.skuTitle || data.info.skuName }}</h1>
            <p v-if="data.info.skuSubtitle" class="info__subtitle">{{ data.info.skuSubtitle }}</p>

            <PriceBox :price="data.info.price" :seckill="data.seckillSkuVo" />

            <SkuSelector
              :sale-attr="data.saleAttr"
              :current-sku-id="data.info.skuId"
              @change="onSkuChange"
            />

            <ServiceTags :has-stock="data.hasStock" />

            <div class="info__buy">
              <div class="info__qty">
                <span class="info__qty-label">数量</span>
                <span class="info__qty-value">1</span>
                <span class="info__qty-tip">（一次加 1 件，数量可在购物车里改）</span>
              </div>
              <div class="info__buttons">
                <button
                  type="button"
                  class="info__btn info__btn--cart"
                  :disabled="adding"
                  @click="addToCart(false)"
                >
                  {{ adding ? '加入中…' : '加入购物车' }}
                </button>
                <button
                  type="button"
                  class="info__btn info__btn--buy"
                  :disabled="adding"
                  @click="addToCart(true)"
                >
                  立即购买
                </button>
              </div>
            </div>
          </div>
        </aside>
      </section>
    </template>

    <!-- 数据为空 -->
    <div v-else class="panel card">
      <p class="panel__title">没有这个商品</p>
      <p class="panel__text">skuId={{ skuId }} 在 pms_sku_info 里查不到，换个商品看看。</p>
      <RouterLink to="/" class="btn-brand">回首页</RouterLink>
    </div>

    <!-- 轻提示 -->
    <Transition name="notice">
      <div v-if="notice" class="notice">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.item {
  padding-top: 4px;
}

.panel {
  padding: 60px 24px;
  text-align: center;
}

.panel__title {
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 10px;
}

.panel__text {
  margin-bottom: 18px;
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-2);
  white-space: pre-wrap;
}

/* ---------- 主体：左列（滚动）+ 右列（sticky 信息栏） ---------- */
.detail {
  display: grid;
  /* 右列固定 360px，左列自适应剩余（1190 - 360 - 20 ≈ 810） */
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 20px;
  align-items: start;
  margin-top: 12px;
}

.detail__left {
  min-width: 0;
}

.gallery-card {
  padding: 20px;
}

/* 右列：滚轮滚左列时这块不动（京东就是这个交互） */
.detail__right {
  position: sticky;
  /* 顶部导航条是 sticky 的（高 44px），这里要避开它 */
  top: 56px;
  /* 内容比视口高时在内部滚，保证"加入购物车"按钮始终能点到 */
  max-height: calc(100vh - 68px);
  overflow-y: auto;
  scrollbar-width: thin;
}

.info {
  padding: 20px;
}

.info__title {
  font-size: 20px;
  font-weight: 600;
  line-height: 1.5;
}

.info__subtitle {
  margin-top: 6px;
  font-size: 13px;
  color: var(--brand);
}

.info :deep(.price-box) {
  margin-top: 12px;
}

.info__buy {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px dashed var(--line-strong);
}

.info__qty {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
  font-size: 12px;
  color: var(--text-3);
}

.info__qty-value {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 28px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  color: var(--text);
  font-size: 13px;
}

.info__qty-tip {
  font-size: 11px;
}

.info__buttons {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.info__btn {
  height: 44px;
  border-radius: var(--radius-sm);
  font-size: 15px;
  font-weight: 600;
  transition: filter 0.2s, background 0.2s;
}

.info__btn--cart {
  background: #ffe4de;
  color: var(--brand);
}

.info__btn--cart:hover {
  background: #ffd6cd;
}

.info__btn--buy {
  background: var(--brand);
  color: #fff;
}

.info__btn--buy:hover {
  background: var(--brand-dark);
}

/* ---------- 轻提示 ---------- */
.notice {
  position: fixed;
  left: 50%;
  bottom: 80px;
  z-index: 300;
  transform: translateX(-50%);
  padding: 10px 18px;
  border-radius: 20px;
  background: rgba(31, 35, 41, 0.88);
  color: #fff;
  font-size: 13px;
}

.notice-enter-active,
.notice-leave-active {
  transition: opacity 0.25s, transform 0.25s;
}

.notice-enter-from,
.notice-leave-to {
  opacity: 0;
  transform: translate(-50%, 8px);
}
</style>
