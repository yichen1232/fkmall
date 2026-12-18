<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getOrderDetail } from '@/api/order'
import type { OrderItemRecord, OrderRecord } from '@/types/order'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 等待付款页（参考原版 html/等待付款/index.html）
 *
 * 老项目（Thymeleaf）没做这一页：confirm.html 提交完直接在页面上弹一块「下单成功」。
 * 原版京东的流程是 结算页 → 提交成功 → 「等待付款」页 → 收银台，所以这里补上，
 * 提交订单后由 ConfirmView 跳过来（地址 /orderSuccess.html?orderSn=…）。
 *
 * 数据：GET /api/order/web/detail/{orderSn}（带 order + items，且校验归属）。
 * 降级：万一查不到（服务没起 / 会话过期），仍然用地址里带的 payAmount 显示金额和去支付按钮，
 *       不让用户卡在这一页。
 */
const route = useRoute()
const router = useRouter()

const loading = ref(true)
const error = ref('')
const order = ref<OrderRecord | null>(null)
const items = ref<OrderItemRecord[]>([])

const orderSn = computed(() => {
  const raw = route.query.orderSn
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' ? value.trim() : ''
})

/** 地址里带的金额（下单接口的返回值），查不到订单时兜底用 */
const fallbackAmount = computed(() => Number(route.query.payAmount ?? 0))

const payAmount = computed(() => Number(order.value?.payAmount ?? fallbackAmount.value))
const paid = computed(() => order.value?.status === 1)
const cancelled = computed(() => order.value?.status === 4)

const receiverText = computed(() => {
  const o = order.value
  if (!o) return ''
  const region = [o.receiverProvince, o.receiverCity, o.receiverRegion].filter(Boolean).join(' ')
  return `${region} ${o.receiverDetailAddress ?? ''}`.trim()
})

const totalPieces = computed(() =>
  items.value.reduce((sum, item) => sum + Number(item.skuQuantity ?? 0), 0),
)

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

function itemName(item: OrderItemRecord): string {
  return item.skuName || item.spuName || `商品 ${item.skuId}`
}

function formatTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ').slice(0, 19)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

/** 未付款时告诉用户还剩多久（后端关单延迟是 30 分钟） */
const closeTip = computed(() => {
  if (order.value?.status !== 0) return ''
  return '请在下单后 30 分钟内完成支付，超时订单会自动取消并释放库存。'
})

async function load() {
  loading.value = true
  error.value = ''
  if (!orderSn.value) {
    loading.value = false
    error.value = '没有找到订单信息，请返回「我的订单」查看。'
    return
  }
  try {
    const data = await getOrderDetail(orderSn.value)
    order.value = data.order
    items.value = data.items
  } catch (e) {
    error.value = friendlyError(e, '订单加载失败')
  } finally {
    loading.value = false
  }
}

function payNow() {
  router.push(`/pay/${orderSn.value}`)
}

onMounted(load)
</script>

<template>
  <div class="wait-pay container">
    <!-- 顶部状态条 -->
    <section class="banner card">
      <p class="banner__icon" :class="{ 'banner__icon--done': paid }">{{ paid ? '✓' : '¥' }}</p>
      <div class="banner__text">
        <h1 class="banner__title">
          {{ paid ? '订单已支付' : cancelled ? '订单已取消' : '订单提交成功，等待付款' }}
        </h1>
        <p v-if="!paid && !cancelled" class="banner__desc">
          应付金额 <b class="banner__amount">¥{{ formatPrice(payAmount) }}</b>
          <span v-if="closeTip" class="banner__close">{{ closeTip }}</span>
        </p>
        <p v-else-if="paid" class="banner__desc">
          金额 ¥{{ formatPrice(payAmount) }}<template v-if="order?.paymentTime">
            ，支付时间 {{ formatTime(order.paymentTime) }}</template>。
        </p>
        <p v-else class="banner__desc">未付款超时，订单已被自动关闭，重新下单即可。</p>
      </div>

      <div class="banner__actions">
        <button v-if="!paid && !cancelled && orderSn" type="button" class="btn-brand" @click="payNow()">
          立即支付 ¥{{ formatPrice(payAmount) }}
        </button>
        <RouterLink to="/memberOrder.html" class="banner__link">我的订单</RouterLink>
        <RouterLink to="/" class="banner__link">继续购物</RouterLink>
      </div>
    </section>

    <!-- 订单信息 -->
    <section class="block card">
      <h2 class="block__title">订单信息</h2>

      <p v-if="loading" class="block__text">正在读取订单…</p>
      <p v-else-if="error" class="block__text block__text--warn">
        {{ error }}
        <template v-if="orderSn">（订单号 {{ orderSn }}<template v-if="fallbackAmount">，应付 ¥{{ formatPrice(fallbackAmount) }}</template>，
          可以点上面的按钮直接去支付）</template>
      </p>

      <dl v-else class="kv">
        <dt>订单编号</dt>
        <dd class="kv__mono">{{ order?.orderSn ?? orderSn }}</dd>
        <dt>下单时间</dt>
        <dd>{{ formatTime(order?.createTime) }}</dd>
        <dt>应付金额</dt>
        <dd class="kv__amount">¥{{ formatPrice(payAmount) }}</dd>
        <dt v-if="receiverText">收货信息</dt>
        <dd v-if="receiverText">
          {{ order?.receiverName ?? '—' }} {{ order?.receiverPhone ?? '' }}<br />{{ receiverText }}
        </dd>
        <dt v-if="order?.note">订单备注</dt>
        <dd v-if="order?.note">{{ order.note }}</dd>
      </dl>

      <div class="block__actions">
        <button v-if="!paid && !cancelled && orderSn" type="button" class="btn-brand" @click="payNow()">
          去收银台
        </button>
        <RouterLink v-if="orderSn" :to="`/order/detail/${orderSn}`" class="block__link">订单详情</RouterLink>
        <RouterLink to="/memberOrder.html" class="block__link">我的订单</RouterLink>
      </div>
    </section>

    <!-- 商品清单 -->
    <section v-if="items.length" class="block card">
      <h2 class="block__title">
        商品清单
        <span class="block__sub">共 {{ totalPieces }} 件</span>
      </h2>

      <ul class="items">
        <li v-for="item in items" :key="item.id" class="item">
          <RouterLink :to="`/${item.skuId}.html`" class="item__thumb">
            <img :src="item.skuPic" :alt="itemName(item)" loading="lazy" />
          </RouterLink>
          <div class="item__body">
            <RouterLink :to="`/${item.skuId}.html`" class="item__name ellipsis-2">{{ itemName(item) }}</RouterLink>
            <p class="item__meta">¥{{ formatPrice(item.skuPrice) }} × {{ item.skuQuantity }}</p>
          </div>
          <span class="item__subtotal">¥{{ formatPrice(item.realAmount) }}</span>
        </li>
      </ul>

      <div class="summary">
        <p class="summary__row">
          <span>商品总额</span>
          <b>¥{{ formatPrice(order?.totalAmount) }}</b>
        </p>
        <p class="summary__row">
          <span>运费</span>
          <b>¥{{ formatPrice(order?.freightAmount) }}</b>
        </p>
        <p class="summary__row summary__row--total">
          <span>应付总额</span>
          <b>¥{{ formatPrice(payAmount) }}</b>
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.wait-pay {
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
  font-size: 20px;
  line-height: 44px;
  text-align: center;
}

.banner__icon--done {
  background: #2ba471;
  font-size: 22px;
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
  line-height: 1.8;
  color: var(--text-2);
}

.banner__amount {
  color: var(--brand);
  font-size: 17px;
}

.banner__close {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-3);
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
  line-height: 1.9;
  color: var(--text-2);
}

.block__text--warn {
  color: var(--brand);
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
  line-height: 1.7;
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

.summary {
  margin-top: 6px;
  padding-top: 12px;
  border-top: 1px solid var(--line);
}

.summary__row {
  display: flex;
  align-items: baseline;
  justify-content: flex-end;
  gap: 10px;
  padding: 3px 0;
  font-size: 13px;
  color: var(--text-2);
}

.summary__row b {
  min-width: 90px;
  text-align: right;
  font-weight: 600;
  color: var(--text);
}

.summary__row--total b {
  font-size: 17px;
  color: var(--brand);
}
</style>
