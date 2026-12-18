<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { cancelOrder, getOrderDetail } from '@/api/order'
import type { OrderItemRecord, OrderRecord } from '@/types/order'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 订单详情
 *
 * 数据：GET /api/order/web/detail/{orderSn} -> { order, items }
 * 后端会校验订单归属（order.memberId == 登录会员 id），不是本人的返回 403。
 *
 * 老模板 order/templates/detail.html 是个纯静态的京东页面（几乎没有 Thymeleaf 绑定），
 * 所以这一页是按真实数据重画的，不是照抄 HTML。
 */
const route = useRoute()
const router = useRouter()

const STATUS_TEXT: Record<number, string> = {
  0: '待付款',
  1: '已付款',
  2: '已发货',
  3: '已完成',
  4: '已取消',
  5: '售后中',
  6: '售后完成',
}

const orderSn = computed(() => String(route.params.orderSn ?? ''))
const loading = ref(true)
const error = ref('')
const order = ref<OrderRecord | null>(null)
const items = ref<OrderItemRecord[]>([])

const totalPieces = computed(() =>
  items.value.reduce((sum, item) => sum + Number(item.skuQuantity ?? 0), 0),
)

const receiverText = computed(() => {
  const o = order.value
  if (!o) return '—'
  return [o.receiverProvince, o.receiverCity, o.receiverRegion, o.receiverDetailAddress]
    .filter(Boolean)
    .join(' ')
})

function statusText(status: number | null | undefined): string {
  if (status === null || status === undefined) return '未知'
  return STATUS_TEXT[status] ?? `未知(${status})`
}

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

/** 后端 Date 是 ISO（UTC），按本地时区显示；为空就用订单号前 14 位兜底 */
function formatTime(value: string | null | undefined, fallbackFromSn = false): string {
  if (value) {
    const date = new Date(value)
    if (!Number.isNaN(date.getTime())) {
      const pad = (n: number) => String(n).padStart(2, '0')
      return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
    }
    return String(value).replace('T', ' ').slice(0, 19)
  }
  if (fallbackFromSn) {
    const digits = orderSn.value.slice(0, 14)
    if (/^\d{14}$/.test(digits)) {
      return `${digits.slice(0, 4)}-${digits.slice(4, 6)}-${digits.slice(6, 8)} ${digits.slice(8, 10)}:${digits.slice(10, 12)}:${digits.slice(12, 14)}（据订单号推算）`
    }
  }
  return '—'
}

function attrList(value: string | null): string[] {
  if (!value) return []
  return value
    .split(';')
    .map((item) => item.trim())
    .filter(Boolean)
}

/** 秒杀单后端曾经没填 skuName，这里兜底展示 */
function itemName(item: OrderItemRecord): string {
  return item.skuName || item.spuName || `商品 ${item.skuId}`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const data = await getOrderDetail(orderSn.value)
    order.value = data.order
    items.value = data.items
  } catch (e) {
    error.value = friendlyError(e, '加载失败')
  } finally {
    loading.value = false
  }
}

/* 取消订单（只有待付款能取消，后端会再校验一次归属和状态） */
const cancelling = ref(false)
const notice = ref('')
let noticeTimer: number | undefined
function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2600)
}

async function cancel() {
  const o = order.value
  if (!o || cancelling.value) return
  if (!window.confirm(`确定要取消订单 ${o.orderSn} 吗？取消后库存会被释放。`)) return

  cancelling.value = true
  try {
    await cancelOrder(o.orderSn)
    toast('订单已取消')
    await load()
  } catch (e) {
    toast(friendlyError(e, '取消订单失败'))
  } finally {
    cancelling.value = false
  }
}

onMounted(load)

onBeforeUnmount(() => {
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
})
</script>

<template>
  <div class="detail container">
    <header class="detail__head">
      <h1 class="detail__title">订单详情</h1>
      <button type="button" class="detail__back" @click="router.back()">‹ 返回</button>
    </header>

    <div v-if="loading" class="panel card">
      <p>正在加载订单…</p>
    </div>

    <div v-else-if="error" class="panel card">
      <p class="panel__title">加载失败</p>
      <p class="panel__text">{{ error }}</p>
      <div class="panel__actions">
        <button type="button" class="btn-brand" @click="load()">重试</button>
        <RouterLink to="/memberOrder.html" class="panel__link">返回订单列表</RouterLink>
      </div>
    </div>

    <template v-else-if="order">
      <!-- 状态条 -->
      <section class="status card">
        <div class="status__left">
          <p class="status__text">{{ statusText(order.status) }}</p>
          <p class="status__hint">
            <template v-if="order.status === 0">订单已提交，等待付款（超时会自动取消并释放库存）</template>
            <template v-else-if="order.status === 1">已付款，商家备货中</template>
            <template v-else-if="order.status === 4">订单已取消</template>
            <template v-else>订单处理中</template>
          </p>
        </div>
        <button v-if="order.status === 0" type="button" class="status__pay" @click="router.push(`/pay/${order.orderSn}`)">
          去支付 ¥{{ formatPrice(order.payAmount) }}
        </button>
        <button
          v-if="order.status === 0"
          type="button"
          class="status__cancel"
          :disabled="cancelling"
          @click="cancel()"
        >
          {{ cancelling ? '取消中…' : '取消订单' }}
        </button>
      </section>

      <!-- 基础信息 -->
      <section class="block card">
        <h2 class="block__title">订单信息</h2>
        <dl class="kv">
          <dt>订单编号</dt>
          <dd class="kv__mono">{{ order.orderSn }}</dd>
          <dt>下单时间</dt>
          <dd>{{ formatTime(order.createTime, true) }}</dd>
          <dt>支付时间</dt>
          <dd>{{ formatTime(order.paymentTime) }}</dd>
          <dt>支付方式</dt>
          <dd>{{ order.payType === null ? '未支付' : order.payType === 1 ? '支付宝' : `其他(${order.payType})` }}</dd>
        </dl>
      </section>

      <!-- 收货信息 -->
      <section class="block card">
        <h2 class="block__title">收货信息</h2>
        <dl class="kv">
          <dt>收货人</dt>
          <dd>{{ order.receiverName ?? '—' }}</dd>
          <dt>联系电话</dt>
          <dd>{{ order.receiverPhone ?? '—' }}</dd>
          <dt>收货地址</dt>
          <dd>{{ receiverText }}</dd>
          <dt>订单备注</dt>
          <dd>{{ order.note || '—' }}</dd>
        </dl>
      </section>

      <!-- 商品清单 -->
      <section class="block card">
        <h2 class="block__title">商品清单 <span class="block__sub">共 {{ totalPieces }} 件</span></h2>

        <ul class="items">
          <li v-for="item in items" :key="item.id" class="item">
            <RouterLink :to="`/${item.skuId}.html`" class="item__thumb">
              <img :src="item.skuPic" :alt="itemName(item)" loading="lazy" />
            </RouterLink>
            <div class="item__body">
              <RouterLink :to="`/${item.skuId}.html`" class="item__name ellipsis-2">{{ itemName(item) }}</RouterLink>
              <p v-if="attrList(item.skuAttrsVals).length" class="item__attrs">
                <span v-for="attr in attrList(item.skuAttrsVals)" :key="attr" class="item__attr">{{ attr }}</span>
              </p>
            </div>
            <span class="item__price">¥{{ formatPrice(item.skuPrice) }}</span>
            <span class="item__qty">×{{ item.skuQuantity }}</span>
            <span class="item__subtotal">¥{{ formatPrice(item.realAmount) }}</span>
          </li>
        </ul>

        <div class="summary">
          <div class="summary__row">
            <span>商品总额</span>
            <b>¥{{ formatPrice(order.totalAmount) }}</b>
          </div>
          <div class="summary__row">
            <span>运费</span>
            <b>¥{{ formatPrice(order.freightAmount) }}</b>
          </div>
          <div class="summary__row">
            <span>优惠</span>
            <b>-¥{{ formatPrice(Number(order.couponAmount ?? 0) + Number(order.promotionAmount ?? 0) + Number(order.integrationAmount ?? 0)) }}</b>
          </div>
          <div class="summary__row summary__row--total">
            <span>应付总额</span>
            <b>¥{{ formatPrice(order.payAmount) }}</b>
          </div>
        </div>
      </section>
    </template>

    <Transition name="toast">
      <div v-if="notice" class="toast">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.detail {
  padding-top: 12px;
  padding-bottom: 36px;
}

.detail__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 46px;
}

.detail__title {
  font-size: 20px;
  font-weight: 700;
}

.detail__back {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.detail__back:hover {
  color: var(--brand);
}

/* 状态条 */
.status {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 14px;
  padding: 18px 20px;
}

.status__left {
  flex: 1;
  min-width: 0;
}

.status__text {
  font-size: 18px;
  font-weight: 700;
  color: var(--brand);
}

.status__hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
}

.status__pay {
  height: 38px;
  padding: 0 22px;
  border-radius: var(--radius-sm);
  background: var(--brand);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
}

.status__pay:hover {
  background: var(--brand-dark);
}

.status__cancel {
  height: 38px;
  padding: 0 22px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--text-2);
  font-size: 14px;
}

.status__cancel:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.status__cancel:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 通用块 */
.block {
  margin-bottom: 14px;
  padding: 16px 20px;
}

.block__title {
  margin-bottom: 12px;
  font-size: 15px;
  font-weight: 600;
}

.block__sub {
  margin-left: 8px;
  font-size: 12px;
  font-weight: 400;
  color: var(--text-3);
}

.kv {
  display: grid;
  grid-template-columns: 96px 1fr;
  gap: 8px 12px;
  margin: 0;
  font-size: 13px;
}

.kv dt {
  color: var(--text-3);
}

.kv dd {
  margin: 0;
  color: var(--text);
  word-break: break-all;
}

.kv__mono {
  font-family: Consolas, monospace;
}

/* 商品 */
.items {
  border-top: 1px solid var(--line);
}

.item {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 100px 60px 110px;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.item__thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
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
}

.item__name:hover {
  color: var(--brand);
}

.item__attrs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 4px;
}

.item__attr {
  padding: 1px 6px;
  border-radius: 2px;
  background: var(--bg-soft);
  color: var(--text-3);
  font-size: 11px;
}

.item__price,
.item__qty {
  font-size: 13px;
  color: var(--text-2);
  text-align: right;
}

.item__subtotal {
  font-size: 14px;
  font-weight: 600;
  color: var(--brand);
  text-align: right;
}

/* 汇总 */
.summary {
  width: 320px;
  margin-left: auto;
  padding-top: 12px;
}

.summary__row {
  display: flex;
  justify-content: space-between;
  padding: 4px 0;
  font-size: 13px;
  color: var(--text-2);
}

.summary__row b {
  color: var(--text);
}

.summary__row--total {
  margin-top: 6px;
  padding-top: 10px;
  border-top: 1px dashed var(--line-strong);
}

.summary__row--total b {
  color: var(--brand);
  font-size: 20px;
  font-weight: 700;
}

/* 状态块 */
.panel {
  padding: 56px 24px;
  text-align: center;
}

.panel__title {
  margin-bottom: 10px;
  font-size: 16px;
  font-weight: 600;
}

.panel__text {
  margin-bottom: 18px;
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-2);
}

.panel__actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
}

.panel__link {
  font-size: 12px;
  color: var(--text-3);
}

.panel__link:hover {
  color: var(--brand);
}

/* 轻提示 */
.toast {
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

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s, transform 0.25s;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, 8px);
}
</style>
