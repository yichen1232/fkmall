<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getOrderDetail } from '@/api/order'
import type { OrderItemRecord, OrderRecord } from '@/types/order'

/**
 * 秒杀结果页（老页面 seckill/templates/success.html）
 *
 * 老流程：seckill.fkmall.work/kill?... → SeckillController.kill() 里 remoteKill 下单 → 直接渲染 success.html
 * 新流程：/seckill 页点「立即抢购」→ POST /api/seckill/seckill/web/kill → 拿到 orderSn
 *        → router.push('/seckillSuccess.html?orderSn=…')，页面长这样。
 *
 * 关键点：秒杀单是**异步**创建的 —— 秒杀服务只扣库存 + 发 MQ，订单服务消费消息后才 insert oms_order。
 * 所以刚抢完马上查 /api/order/web/detail/{orderSn} 经常是 404，这里会自动重试几次（最多 8 次 / 约 10 秒）。
 */
const route = useRoute()
const router = useRouter()

const MAX_TRIES = 8
const RETRY_MS = 1200

const loading = ref(true)
const error = ref('')
const order = ref<OrderRecord | null>(null)
const items = ref<OrderItemRecord[]>([])
const tries = ref(0)
const waiting = ref(false)
let timer: number | undefined

const orderSn = computed(() => {
  const raw = route.query.orderSn
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' ? value.trim() : ''
})

const statusText = computed(() => {
  const status = order.value?.status
  if (status === null || status === undefined) return '待付款'
  if (status === 0) return '待付款'
  if (status === 1) return '已付款'
  if (status === 2) return '已发货'
  if (status === 3) return '已完成'
  if (status === 4) return '已取消'
  return `状态 ${status}`
})

/** 秒杀单金额：pay_amount；商品行也可能还没落库 */
const amount = computed(() => Number(order.value?.payAmount ?? 0))

const totalPieces = computed(() => items.value.reduce((sum, item) => sum + Number(item.skuQuantity ?? 0), 0))

function firstItemName(item: OrderItemRecord): string {
  return item.skuName || item.spuName || `商品 ${item.skuId}`
}

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

function formatTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ').slice(0, 19)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function clearTimer() {
  if (timer !== undefined) {
    window.clearTimeout(timer)
    timer = undefined
  }
}

/** 查一次订单；查不到就 1.2 秒后再查（订单服务异步建单） */
async function load() {
  if (!orderSn.value) {
    loading.value = false
    error.value = '地址里没有订单号（orderSn），可能是直接打开了这个页面。'
    return
  }

  tries.value += 1
  loading.value = tries.value === 1
  error.value = ''
  try {
    const data = await getOrderDetail(orderSn.value)
    order.value = data.order
    items.value = data.items
    waiting.value = false
    clearTimer()
    loading.value = false
  } catch (e) {
    const message = e instanceof Error ? e.message : '订单查询失败'
    if (tries.value < MAX_TRIES) {
      // 订单还没建出来：继续等，不当作错误
      waiting.value = true
      loading.value = false
      timer = window.setTimeout(load, RETRY_MS)
      return
    }
    clearTimer()
    waiting.value = false
    loading.value = false
    error.value = message.includes('订单不存在')
      ? '订单还在生成中（秒杀单走 MQ 异步创建），去「我的订单」刷新一下就能看到。'
      : `${message}（确认 order 9010 是否在运行）`
  }
}

function payNow() {
  router.push(`/pay/${orderSn.value}`)
}

onMounted(load)
onBeforeUnmount(clearTimer)
</script>

<template>
  <div class="sk-result container">
    <section class="banner card">
      <p class="banner__icon">✓</p>
      <div class="banner__text">
        <h1 class="banner__title">抢购成功</h1>
        <p class="banner__desc">
          订单已生成（秒杀单由 MQ 异步创建），请在 30 分钟内完成支付，超时会自动关单。
        </p>
      </div>
      <div class="banner__actions">
        <button v-if="order && order.status === 0" type="button" class="btn-brand" @click="payNow()">
          去支付 ¥{{ formatPrice(amount) }}
        </button>
        <RouterLink to="/seckill" class="banner__link">继续抢购</RouterLink>
      </div>
    </section>

    <!-- 订单信息 -->
    <section class="block card">
      <h2 class="block__title">订单信息</h2>

      <p v-if="loading" class="block__text">正在确认订单…</p>

      <p v-else-if="waiting" class="block__text">
        订单还在生成中（秒杀服务只发 MQ，订单服务消费后建单），稍等几秒…
        <span class="block__spin">已查 {{ tries }} 次</span>
      </p>

      <p v-else-if="error" class="block__text block__text--warn">{{ error }}</p>

      <dl v-else-if="order" class="kv">
        <dt>订单号</dt>
        <dd class="kv__mono">{{ order.orderSn }}</dd>
        <dt>订单状态</dt>
        <dd>{{ statusText }}</dd>
        <dt>下单时间</dt>
        <dd>{{ formatTime(order.createTime) }}</dd>
        <dt>应付金额</dt>
        <dd class="kv__amount">¥{{ formatPrice(amount) }}</dd>
        <dt>收货人</dt>
        <dd>{{ order.receiverName ?? '—' }} {{ order.receiverPhone ?? '' }}</dd>
      </dl>

      <div class="block__actions">
        <button v-if="order && order.status === 0" type="button" class="btn-brand" @click="payNow()">
          去支付
        </button>
        <RouterLink to="/memberOrder.html" class="block__link">我的订单</RouterLink>
        <RouterLink to="/seckill" class="block__link">继续抢购</RouterLink>
        <RouterLink v-if="orderSn" :to="`/order/detail/${orderSn}`" class="block__link">订单详情</RouterLink>
      </div>
    </section>

    <!-- 抢到的商品 -->
    <section v-if="items.length" class="block card">
      <h2 class="block__title">
        抢到的商品
        <span class="block__sub">共 {{ totalPieces }} 件</span>
      </h2>

      <ul class="items">
        <li v-for="item in items" :key="item.id" class="item">
          <RouterLink :to="`/${item.skuId}.html`" class="item__thumb">
            <img :src="item.skuPic" :alt="firstItemName(item)" loading="lazy" />
          </RouterLink>
          <div class="item__body">
            <RouterLink :to="`/${item.skuId}.html`" class="item__name ellipsis-2">{{ firstItemName(item) }}</RouterLink>
            <p class="item__meta">秒杀价 ¥{{ formatPrice(item.skuPrice) }} × {{ item.skuQuantity }}</p>
          </div>
          <span class="item__subtotal">¥{{ formatPrice(item.realAmount) }}</span>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.sk-result {
  padding-top: 16px;
  padding-bottom: 40px;
}

.banner {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 22px 24px;
  border-top: 3px solid var(--brand);
}

.banner__icon {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: var(--brand);
  color: #fff;
  font-size: 22px;
  line-height: 44px;
  text-align: center;
}

.banner__title {
  font-size: 20px;
  font-weight: 700;
}

.banner__desc {
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--text-2);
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

.block {
  margin-top: 14px;
  padding: 16px 20px 20px;
}

.block__title {
  font-size: 15px;
  font-weight: 600;
}

.block__sub {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--text-3);
}

.block__text {
  margin-top: 12px;
  font-size: 13px;
  color: var(--text-2);
}

.block__text--warn {
  color: var(--brand);
}

.block__spin {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-3);
}

.kv {
  display: grid;
  grid-template-columns: 88px minmax(0, 1fr);
  gap: 10px 16px;
  margin-top: 14px;
  font-size: 13px;
}

.kv dt {
  color: var(--text-3);
}

.kv dd {
  color: var(--text);
  word-break: break-all;
}

.kv__mono {
  font-family: Consolas, monospace;
  font-size: 12px;
}

.kv__amount {
  font-size: 16px;
  font-weight: 600;
  color: var(--brand);
}

.block__actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px dashed var(--line);
}

.block__link {
  font-size: 13px;
  color: var(--text-2);
}

.block__link:hover {
  color: var(--brand);
}

.items {
  margin-top: 10px;
}

.item {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 90px;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
}

.item + .item {
  border-top: 1px dashed var(--line);
}

.item__thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  background: var(--white);
  overflow: hidden;
}

.item__thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.item__name {
  font-size: 13px;
  line-height: 19px;
  color: var(--text);
}

.item__name:hover {
  color: var(--brand);
}

.item__meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.item__subtotal {
  font-size: 14px;
  color: var(--brand);
  text-align: right;
}
</style>
