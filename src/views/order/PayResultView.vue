<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPayResult } from '@/api/order'
import type { PayResult } from '@/api/order'

/**
 * 支付结果页（支付宝同步跳回 return_url）
 *
 * 支付宝付完款会把浏览器 302 回 `alipay.return_url`，并带上：
 *   out_trade_no=订单号 & trade_no=支付宝流水号 & total_amount=金额 & sign=签名 ...
 * 所以这个页面的地址要配成：
 *   开发：http://localhost:5173/pay/success
 *   线上：https://order.fkmall.work/pay/success（或网关下的 /pay/success）
 * 改的是 Nacos 里 fkmall-order 的 alipay.return_url（本地 application.yml 会被它覆盖）。
 *
 * 为什么还需要后端：异步 notify_url 是服务器间回调（现在是公网 https 地址），
 * 可能比浏览器跳转慢一点甚至失败，所以这里再调一次 /order/web/payResult 主动去问支付宝（双保险）。
 * 沙箱回调有时慢几秒，所以没查到「已付款」时会自动重试 2 次（共 3 次）。
 *
 * 参数兼容：优先读 out_trade_no（支付宝给的），其次 orderSn（自己手动拼的地址）。
 */
const route = useRoute()
const router = useRouter()

const MAX_TRIES = 3
const RETRY_MS = 2500

const loading = ref(true)
const error = ref('')
const result = ref<PayResult | null>(null)
const tries = ref(0)
let timer: number | undefined

/** 支付宝带的是 out_trade_no，也允许直接 ?orderSn=xxx */
const orderSn = computed(() => {
  const raw = route.query.out_trade_no ?? route.query.orderSn
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' ? value.trim() : ''
})

const paid = computed(() => result.value?.paid === true)

const statusText = computed(() => {
  const status = result.value?.status
  if (status === null || status === undefined) return '未知'
  if (status === 0) return '待付款'
  if (status === 1) return '已付款'
  if (status === 2) return '已发货'
  if (status === 3) return '已完成'
  if (status === 4) return '已取消'
  return `状态 ${status}`
})

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

function clearTimer() {
  if (timer !== undefined) {
    window.clearInterval(timer)
    timer = undefined
  }
}

async function load() {
  if (!orderSn.value) {
    loading.value = false
    error.value = '地址里没有订单号（out_trade_no），可能不是从支付宝正常跳回来的。'
    return
  }

  tries.value += 1
  error.value = ''
  try {
    result.value = await getPayResult(orderSn.value)
    // 还没查到已付款就隔几秒再问一次（最多 MAX_TRIES 次）
    if (result.value.paid || tries.value >= MAX_TRIES) {
      clearTimer()
      loading.value = false
    }
  } catch (e) {
    clearTimer()
    const message = e instanceof Error ? e.message : '查询支付结果失败'
    error.value = `${message}（确认 order 9010 是否在运行）`
    loading.value = false
  }
}

function goOrderDetail() {
  router.push(`/order/detail/${orderSn.value}`)
}

function goPayAgain() {
  router.push(`/pay/${orderSn.value}`)
}

onMounted(() => {
  load()
  // 没有订单号就不用轮询了（load 里已经把错误提示写好）
  if (orderSn.value) timer = window.setInterval(load, RETRY_MS)
})

onBeforeUnmount(clearTimer)
</script>

<template>
  <div class="pay-result container">
    <section class="card panel">
      <template v-if="loading">
        <p class="panel__icon">⏳</p>
        <h1 class="panel__title">正在确认支付结果…</h1>
        <p class="panel__text">正在向支付宝查询订单 {{ orderSn || '—' }} 的支付状态，请稍候。</p>
      </template>

      <template v-else-if="error">
        <p class="panel__icon panel__icon--fail">!</p>
        <h1 class="panel__title">没能确认支付结果</h1>
        <p class="panel__text">{{ error }}</p>
      </template>

      <template v-else-if="paid">
        <p class="panel__icon panel__icon--ok">✓</p>
        <h1 class="panel__title">支付成功</h1>
        <p class="panel__text">
          订单 {{ result?.orderSn }} 已付款，商家会尽快为您备货。
        </p>
      </template>

      <template v-else>
        <p class="panel__icon panel__icon--fail">!</p>
        <h1 class="panel__title">还没有收到付款</h1>
        <p class="panel__text">
          {{ result?.tip || `当前订单状态：${statusText}` }}
        </p>
        <p v-if="tries > 1" class="panel__hint">已自动查询 {{ tries }} 次</p>
      </template>

      <!-- 订单信息 -->
      <dl v-if="!loading && result" class="info">
        <dt>订单号</dt>
        <dd class="info__mono">{{ result.orderSn }}</dd>
        <dt>订单状态</dt>
        <dd>{{ statusText }}</dd>
        <dt>应付金额</dt>
        <dd class="info__price">¥{{ formatPrice(result.payAmount) }}</dd>
        <template v-if="result.tradeNo">
          <dt>支付宝流水号</dt>
          <dd class="info__mono">{{ result.tradeNo }}</dd>
        </template>
      </dl>

      <div class="panel__actions">
        <button
          v-if="!paid && result && !error"
          type="button"
          class="btn-brand"
          @click="goPayAgain"
        >
          去收银台重新支付
        </button>
        <RouterLink to="/memberOrder.html" class="panel__btn">我的订单</RouterLink>
        <button v-if="orderSn" type="button" class="panel__btn" @click="goOrderDetail">
          订单详情
        </button>
        <RouterLink to="/" class="panel__btn">继续逛</RouterLink>
      </div>
    </section>
  </div>
</template>

<style scoped>
.pay-result {
  padding-top: 20px;
  padding-bottom: 40px;
}

.panel {
  padding: 40px 24px 32px;
  text-align: center;
}

.panel__icon {
  width: 56px;
  height: 56px;
  margin: 0 auto 14px;
  border-radius: 50%;
  font-size: 26px;
  line-height: 56px;
  color: #fff;
  background: var(--text-3);
}

.panel__icon--ok {
  background: #2ba471;
}

.panel__icon--fail {
  background: var(--brand);
}

.panel__title {
  font-size: 20px;
  font-weight: 700;
}

.panel__text {
  margin-top: 10px;
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-2);
}

.panel__hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
}

.info {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 8px 16px;
  max-width: 460px;
  margin: 22px auto 0;
  padding-top: 18px;
  border-top: 1px dashed var(--line);
  font-size: 13px;
  text-align: left;
}

.info dt {
  color: var(--text-3);
}

.info dd {
  color: var(--text);
  word-break: break-all;
}

.info__mono {
  font-family: Consolas, monospace;
  font-size: 12px;
}

.info__price {
  color: var(--brand);
  font-weight: 600;
}

.panel__actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 10px;
  margin-top: 24px;
}

.panel__btn {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 18px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--text-2);
  background: var(--white);
  cursor: pointer;
}

.panel__btn:hover {
  border-color: var(--brand);
  color: var(--brand);
}
</style>
