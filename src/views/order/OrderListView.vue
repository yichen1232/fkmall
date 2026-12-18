<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { cancelOrder, listMyOrders } from '@/api/order'
import type { MyOrderPage } from '@/api/order'
import type { OrderRecord } from '@/types/order'
import { useUserStore } from '@/stores/user'

/**
 * 我的订单
 *
 * 数据来源：订单服务的老接口 `/order/order/listWithItem`（未新增后端代码）。
 *   - 后端按 ThreadLocal 里的登录会员过滤，前端传不了别人的 memberId（安全）
 *   - 每单已经带好 orderItemEntityList，不需要再逐单调详情
 *
 * 老页面 member/memberOrder.html 用 Thymeleaf 渲染同一个接口，这里换成组件化渲染。
 *
 * 状态筛选：后端 `queryPageWithItem` 已支持可选的 `status` 参数
 * （没传就查全部，传了就按 status 走 SQL 过滤），所以 tab 切换是服务端过滤，
 * 不会出现「前端假过滤、一翻页就露馅」的问题。
 */
const router = useRouter()
const user = useUserStore()

const STATUS_TEXT: Record<number, string> = {
  0: '待付款',
  1: '已付款',
  2: '已发货',
  3: '已完成',
  4: '已取消',
  5: '售后中',
  6: '售后完成',
}

const PAGE_SIZE = 5

/** 顶部状态 tab：null 表示不限状态 */
const TABS: Array<{ label: string; value: number | null }> = [
  { label: '全部订单', value: null },
  { label: '待付款', value: 0 },
  { label: '已付款', value: 1 },
  { label: '已发货', value: 2 },
  { label: '已完成', value: 3 },
  { label: '已取消', value: 4 },
]

const loading = ref(true)
const error = ref('')
const page = ref<MyOrderPage | null>(null)
const pageNum = ref(1)
const activeStatus = ref<number | null>(null)

const orders = computed<OrderRecord[]>(() => page.value?.list ?? [])
const isEmpty = computed(() => !loading.value && !error.value && orders.value.length === 0)

function statusText(status: number): string {
  return STATUS_TEXT[status] ?? `未知(${status})`
}

/** 秒杀单后端曾经没填 skuName，这里做一次兜底展示 */
function itemName(item: { skuName: string | null; spuName: string | null; skuId: number }): string {
  return item.skuName || item.spuName || `商品 ${item.skuId}`
}

function statusClass(status: number): string {
  if (status === 0) return 's-wait'
  if (status === 4) return 's-cancel'
  if (status === 1 || status === 2 || status === 3) return 's-done'
  return 's-other'
}

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

/**
 * 下单时间
 *
 * 后端 `oms_order.create_time` 曾经是 NULL（buildOrder 只设了 modify_time），
 * 已在 OrderServiceImpl.saveOrder 里补齐。
 *
 * 另外注意序列化格式：订单服务返回的是 Jackson 的 ISO 字符串
 *   "2026-12-06T12:31:16.000+00:00"（UTC）
 * 直接 replace('T',' ') 会显示成 UTC 时间（比北京时间少 8 小时），
 * 所以这里统一用 Date 解析后按本地时区格式化。
 * 兜底：createTime 仍为空时，用订单号前 14 位（IdWorker 时间 ID）还原。
 */
function formatTime(value: string | null, orderSn: string): string {
  if (value) {
    const date = new Date(value)
    if (!Number.isNaN(date.getTime())) {
      const pad = (n: number) => String(n).padStart(2, '0')
      return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
    }
    return value.replace('T', ' ').slice(0, 19)
  }

  const digits = (orderSn ?? '').slice(0, 14)
  if (/^\d{14}$/.test(digits)) {
    const y = digits.slice(0, 4)
    const mo = digits.slice(4, 6)
    const d = digits.slice(6, 8)
    const h = digits.slice(8, 10)
    const mi = digits.slice(10, 12)
    const s = digits.slice(12, 14)
    return `${y}-${mo}-${d} ${h}:${mi}:${s}（据订单号推算）`
  }
  return '—'
}

/** skuAttrsVals 形如 "8GB+256GB;星河银"，拆成小块展示 */
function attrList(value: string | null): string[] {
  if (!value) return []
  return value
    .split(';')
    .map((item) => item.trim())
    .filter(Boolean)
}

function totalPieces(order: OrderRecord): number {
  return (order.orderItemEntityList ?? []).reduce((sum, item) => sum + Number(item.skuQuantity ?? 0), 0)
}

async function load(target = pageNum.value) {
  loading.value = true
  error.value = ''
  try {
    page.value = await listMyOrders(target, PAGE_SIZE, activeStatus.value ?? undefined)
    pageNum.value = page.value.currPage || target
  } catch (e) {
    const message = e instanceof Error ? e.message : '加载失败'
    error.value = message.includes('未登录') || message.includes('IllegalState')
      ? '需要登录才能查看订单'
      : `订单加载失败：${message}（确认 order 9010 是否在运行）`
    page.value = null
  } finally {
    loading.value = false
  }
}

/** 切 tab：状态变了就回到第 1 页重新查 */
function switchTab(value: number | null) {
  if (activeStatus.value === value) return
  activeStatus.value = value
  load(1)
}

function goPage(target: number) {
  const total = page.value?.totalPage ?? 0
  if (target < 1 || (total > 0 && target > total) || target === pageNum.value) return
  load(target)
}

function goPay(order: OrderRecord) {
  router.push(`/pay/${order.orderSn}`)
}

/* 轻提示（取消订单成功/失败用；列表页原来没有 toast） */
const notice = ref('')
let noticeTimer: number | undefined
function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2600)
}

/**
 * 取消订单：只有「待付款」能取消（后端也会再校验一次归属和状态）
 *
 * 取消后后端会发 MQ 释放锁定库存，所以刷新列表就能看到状态变成「已取消」。
 */
const cancelling = ref('')
async function cancel(order: OrderRecord) {
  if (cancelling.value) return
  if (!window.confirm(`确定要取消订单 ${order.orderSn} 吗？取消后库存会被释放。`)) return

  cancelling.value = order.orderSn
  try {
    await cancelOrder(order.orderSn)
    toast('订单已取消')
    await load(pageNum.value)
  } catch (e) {
    toast(e instanceof Error ? e.message : '取消订单失败')
  } finally {
    cancelling.value = ''
  }
}

/** 重新购买：把这一单的商品逐个加回购物车 */
const rebuying = ref('')
async function rebuy(order: OrderRecord) {
  if (rebuying.value) return
  rebuying.value = order.orderSn
  try {
    const { addToCart } = await import('@/api/cart')
    for (const item of order.orderItemEntityList ?? []) {
      await addToCart(item.skuId, Number(item.skuQuantity ?? 1))
    }
    router.push('/cart.html')
  } catch (e) {
    error.value = e instanceof Error ? e.message : '加入购物车失败'
  } finally {
    rebuying.value = ''
  }
}

onMounted(() => {
  if (!user.isLogin) {
    router.replace({ path: '/login.html', query: { redirect: '/memberOrder.html' } })
    return
  }
  load(1)
})

onBeforeUnmount(() => {
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
})
</script>

<template>
  <div class="orders container">
    <header class="orders__head">
      <h1 class="orders__title">我的订单</h1>
      <p v-if="page" class="orders__sub">共 {{ page.totalCount }} 笔订单</p>
    </header>

    <nav class="tabs">
      <button
        v-for="tab in TABS"
        :key="String(tab.value)"
        type="button"
        class="tabs__item"
        :class="{ 'is-active': activeStatus === tab.value }"
        @click="switchTab(tab.value)"
      >
        {{ tab.label }}
      </button>
    </nav>

    <div v-if="loading" class="panel card">
      <p>正在加载订单…</p>
    </div>

    <div v-else-if="error" class="panel card">
      <p class="panel__title">加载失败</p>
      <p class="panel__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load(pageNum)">重试</button>
    </div>

    <div v-else-if="isEmpty" class="panel card">
      <p class="panel__title">{{ activeStatus === null ? '还没有订单' : '这个状态下没有订单' }}</p>
      <p class="panel__text">
        {{ activeStatus === null ? '去逛逛，下单后会在这里看到。' : '换个状态看看，或者去首页挑点东西。' }}
      </p>
      <RouterLink to="/" class="btn-brand">去首页</RouterLink>
    </div>

    <template v-else>
      <article v-for="order in orders" :key="order.orderSn" class="order card">
        <header class="order__head">
          <span class="order__time">{{ formatTime(order.createTime, order.orderSn) }}</span>
          <span class="order__sn">订单号：{{ order.orderSn }}</span>
          <span class="order__status" :class="statusClass(order.status)">{{ statusText(order.status) }}</span>
        </header>

        <div class="order__body">
          <ul class="items">
            <li v-for="item in order.orderItemEntityList ?? []" :key="item.id" class="item">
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
            </li>
          </ul>

          <div class="order__side">
            <p class="order__amount">
              <span>实付</span>
              <b>¥{{ formatPrice(order.payAmount) }}</b>
            </p>
            <p class="order__pieces">共 {{ totalPieces(order) }} 件</p>
            <p class="order__receiver">
              收货人：{{ order.receiverName ?? '—' }} {{ order.receiverPhone ?? '' }}
            </p>

            <div class="order__actions">
              <button
                v-if="order.status === 0"
                type="button"
                class="btn-brand"
                @click="goPay(order)"
              >
                去支付
              </button>
              <button
                v-if="order.status === 0"
                type="button"
                class="order__btn"
                :disabled="cancelling === order.orderSn"
                @click="cancel(order)"
              >
                {{ cancelling === order.orderSn ? '取消中…' : '取消订单' }}
              </button>
              <RouterLink :to="`/order/detail/${order.orderSn}`" class="order__btn">订单详情</RouterLink>
              <button
                v-if="order.status === 4"
                type="button"
                class="order__btn"
                :disabled="rebuying === order.orderSn"
                @click="rebuy(order)"
              >
                {{ rebuying === order.orderSn ? '加购中…' : '重新购买' }}
              </button>
              <span v-if="order.status === 1" class="order__hint">商家正在备货</span>
            </div>
          </div>
        </div>
      </article>

      <nav v-if="(page?.totalPage ?? 0) > 1" class="pager">
        <button type="button" class="pager__btn" :disabled="pageNum <= 1" @click="goPage(pageNum - 1)">
          上一页
        </button>
        <span class="pager__info">第 {{ pageNum }} / {{ page?.totalPage }} 页</span>
        <button
          type="button"
          class="pager__btn"
          :disabled="pageNum >= (page?.totalPage ?? 1)"
          @click="goPage(pageNum + 1)"
        >
          下一页
        </button>
      </nav>
    </template>

    <Transition name="toast">
      <div v-if="notice" class="toast">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.orders {
  padding-top: 12px;
  padding-bottom: 32px;
}

.orders__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 46px;
}

.orders__title {
  font-size: 20px;
  font-weight: 700;
}

.orders__sub {
  font-size: 12px;
  color: var(--text-3);
}

/* 状态 tab */
.tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 12px;
  padding: 0 4px;
  background: var(--white);
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
}

.tabs__item {
  position: relative;
  height: 42px;
  padding: 0 18px;
  font-size: 13px;
  color: var(--text-2);
  background: transparent;
  cursor: pointer;
}

.tabs__item:hover {
  color: var(--brand);
}

.tabs__item.is-active {
  color: var(--brand);
  font-weight: 600;
}

.tabs__item.is-active::after {
  content: '';
  position: absolute;
  left: 18px;
  right: 18px;
  bottom: 0;
  height: 2px;
  background: var(--brand);
}

/* 单个订单卡片 */
.order {
  margin-bottom: 14px;
  overflow: hidden;
}

.order__head {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 10px 16px;
  background: var(--bg-soft);
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  color: var(--text-3);
}

.order__sn {
  font-family: Consolas, monospace;
}

.order__status {
  margin-left: auto;
  padding: 1px 8px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
}

.s-wait {
  background: var(--brand-tint);
  color: var(--brand);
}

.s-done {
  background: #e8f7ec;
  color: #2ba471;
}

.s-cancel {
  background: #f2f3f5;
  color: var(--text-3);
}

.s-other {
  background: #fff8e6;
  color: #8a6116;
}

.order__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 240px;
}

.items {
  padding: 4px 16px;
}

.item {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr) 90px 50px;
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
  overflow: hidden;
  background: var(--white);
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

.item__price {
  font-size: 13px;
  color: var(--text-2);
  text-align: right;
}

.item__qty {
  font-size: 12px;
  color: var(--text-3);
  text-align: right;
}

/* 右侧汇总 */
.order__side {
  padding: 14px 16px;
  border-left: 1px solid var(--line);
}

.order__amount {
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 12px;
  color: var(--text-3);
}

.order__amount b {
  color: var(--brand);
  font-size: 18px;
}

.order__pieces {
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.order__receiver {
  margin-top: 8px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-2);
}

.order__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
}

.order__btn {
  height: 32px;
  padding: 0 14px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  font-size: 12px;
  color: var(--text-2);
}

.order__btn:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.order__hint {
  font-size: 12px;
  color: var(--text-3);
}

/* 分页 */
.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  margin-top: 8px;
}

.pager__btn {
  height: 32px;
  padding: 0 16px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 12px;
  color: var(--text-2);
}

.pager__btn:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.pager__btn:disabled {
  color: var(--text-3);
  cursor: not-allowed;
}

.pager__info {
  font-size: 12px;
  color: var(--text-3);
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

/* 轻提示（和确认页/详情页同款） */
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
