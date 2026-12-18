<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getPayInfo, mockPay } from '@/api/order'
import type { PayInfo } from '@/api/order'

/**
 * 收银台（支付宝沙箱）
 *
 * 流程：
 *   前端点支付 -> 整页跳 /api/order/web/alipay/{orderSn}
 *   -> 后端 AlipayTemplate 生成支付宝收银台 HTML 表单（带自动提交脚本）
 *   -> 浏览器自动 POST 到 openapi-sandbox，用户用沙箱买家账号付款
 *   -> 支付宝按 return_url 跳回 order.fkmall.work/paySuccess，那里主动查单纠正订单状态
 *
 * 异步通知 notify_url 必须是公网可达的地址（现在配的是 https://order.fkmall.work/payed/notify），
 * 支付宝付款成功后会由服务器回调它改订单状态；如果通知延迟或没到，
 * 同步跳回的支付结果页还会主动查一次支付宝（双保险）。
 *
 * 状态码：0 待付款 / 1 已付款 / 4 已取消（未付款超时被 MQ 关单）
 */
const route = useRoute()
const router = useRouter()

const orderSn = computed(() => String(route.params.orderSn ?? ''))

const loading = ref(true)
const error = ref('')
const info = ref<PayInfo | null>(null)

const cancelled = computed(() => info.value?.status === 4)
const alreadyPaid = computed(() => info.value?.paid === true || info.value?.status === 1)

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

/** 后端 Date 序列化成 ISO（UTC），按本地时区展示，避免差 8 小时 */
function formatTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ').slice(0, 19)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    info.value = await getPayInfo(orderSn.value)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '查询订单失败'
  } finally {
    loading.value = false
  }
}

/**
 * 走真实支付宝沙箱
 *
 * 后端 `/payOrder` 返回的是一段 HTML 表单 + 一段自动提交脚本（form 里调用 submit()），
 * 浏览器一加载就会自动 POST 到 openapi-sandbox 收银台，所以这里必须**整页跳转**，
 * 不能用 axios（那样只会拿到 HTML 字符串）。
 *
 * 注意：这段注释里不能出现 script 结束标签的字面量，
 * 否则 Vue 的 SFC 解析器会在注释处就把 <script> 块截断，报 "Invalid end tag"。
 *
 * 跳转路径走 /api/order/web/alipay/{orderSn}：
 *   Vite 代理剥掉 /api -> /order/web/alipay/{orderSn}（WebOrderController 里新加的接口）
 *   为什么不直接跳 /payOrder：老 PayWebController 把它映射在**根路径**，
 *   而代理会把 /api/order/payOrder 改写成 /order/payOrder → 404（No static resource order/payOrder）。
 *
 * 支付完成后支付宝按配置的 return_url 跳回 https://order.fkmall.work/paySuccess，
 * 那里会主动查一次支付结果纠正订单状态（即使异步 notify 还没到）。
 */
function payWithAlipay() {
  window.location.href = `/api/order/web/alipay/${encodeURIComponent(orderSn.value)}`
}

/**
 * 模拟支付（开发用）：不跳支付宝，后端构造一个和异步通知同构的 PayAsyncVo
 * 走 handlePayResult（写流水 + 改订单为已付款），链路和真实回调完全一样。
 *
 * 什么时候用：支付宝沙箱网关偶尔 504（Tengine 超时，是支付宝那边的问题），
 * 或者还没配沙箱买家账号时，用它把「已付款 → 后续订单流程」跑通。
 */
const mockPaying = ref(false)
async function payWithMock() {
  if (mockPaying.value) return
  mockPaying.value = true
  error.value = ''
  try {
    await mockPay(orderSn.value)
    // 直接去支付结果页：那边会调 /order/web/payResult 回显「已付款」
    router.push({ path: '/paySuccess', query: { orderSn: orderSn.value } })
  } catch (e) {
    error.value = e instanceof Error ? e.message : '模拟支付失败'
  } finally {
    mockPaying.value = false
  }
}

/** 模板里直接写 router.push('/') 会被 vue-tsc 判成 RouterClassic.value，包一层函数绕开 */
function goHome() {
  router.push('/')
}

onMounted(load)
</script>

<template>
  <div class="pay container">
    <header class="pay__head">
      <h1 class="pay__title">收银台</h1>
      <RouterLink to="/" class="pay__back">‹ 返回首页</RouterLink>
    </header>

    <div v-if="loading" class="panel card">
      <p>正在查询订单…</p>
    </div>

    <div v-else-if="error && !info" class="panel card">
      <p class="panel__title">查询失败</p>
      <p class="panel__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load()">重试</button>
    </div>

    <!-- 已付款（从支付宝跳回、或手动刷新后） -->
    <div v-else-if="alreadyPaid" class="panel card">
      <p class="panel__title">这笔订单已经支付过了</p>
      <p class="panel__text">订单号 {{ info?.orderSn }}，金额 ¥{{ formatPrice(info?.payAmount) }}。</p>
      <RouterLink to="/" class="btn-brand">回首页</RouterLink>
    </div>

    <!-- 已取消 -->
    <div v-else-if="cancelled" class="panel card">
      <p class="panel__title">订单已取消</p>
      <p class="panel__text">
        未付款超时，订单被 MQ 延迟消息自动关闭（状态 4）。重新下单即可。
      </p>
      <RouterLink to="/" class="btn-brand">回首页</RouterLink>
    </div>

    <!-- 待付款 -->
    <template v-else-if="info">
      <section class="block card">
        <div class="block__head">
          <h2 class="block__title">订单信息</h2>
        </div>
        <dl class="kv">
          <dt>订单号</dt>
          <dd class="kv__mono">{{ info.orderSn }}</dd>
          <dt>下单时间</dt>
          <dd>{{ formatTime(info.createTime) }}</dd>
          <dt>应付金额</dt>
          <dd class="kv__amount">¥{{ formatPrice(info.payAmount) }}</dd>
        </dl>
      </section>

      <section class="block card">
        <div class="block__head">
          <h2 class="block__title">选择支付方式</h2>
        </div>

        <div class="methods">
          <div class="method is-active">
            <span class="method__logo">支付宝</span>
            <span class="method__name">支付宝（沙箱）</span>
            <span class="method__tag">沙箱环境</span>
          </div>
          <div class="method is-disabled">
            <span class="method__logo method__logo--gray">微信</span>
            <span class="method__name">微信支付</span>
            <span class="method__tag method__tag--gray">未接入</span>
          </div>
        </div>

        <p class="hint">
          点下面的按钮会整页跳转到支付宝沙箱收银台（后端返回一段自动提交的表单）。
          付完款支付宝会按 <code>alipay.return_url</code> 跳回来，同时异步 notify 通知服务端；
          「支付结果」页也会主动查一次单并把订单改成「已付款」（双保险）。
          沙箱网关偶尔会 504（页面显示 Tengine 的 Gateway Time-out），那是支付宝那边超时，重试即可。
        </p>

        <p v-if="error" class="err">{{ error }}</p>

        <div class="actions">
          <button type="button" class="pay__btn pay__btn--alipay" @click="payWithAlipay()">
            用支付宝沙箱支付 ¥{{ formatPrice(info.payAmount) }}
          </button>
          <button
            type="button"
            class="pay__btn pay__btn--mock"
            :disabled="mockPaying"
            @click="payWithMock()"
          >
            {{ mockPaying ? '支付中…' : '模拟支付（开发用）' }}
          </button>
          <button type="button" class="pay__cancel" @click="goHome()">暂不支付</button>
        </div>

        <p class="hint">
          付完款没自动跳回来？
          <RouterLink :to="`/paySuccess?orderSn=${info.orderSn}`" class="hint__link">点这里查一下支付结果</RouterLink>
        </p>
      </section>
    </template>
  </div>
</template>

<style scoped>
.pay {
  padding-top: 12px;
  padding-bottom: 40px;
}

.pay__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 46px;
}

.pay__title {
  font-size: 20px;
  font-weight: 700;
}

.pay__back {
  font-size: 12px;
  color: var(--text-3);
}

.pay__back:hover {
  color: var(--brand);
}

.block {
  margin-bottom: 14px;
  padding: 18px 20px;
}

.block__head {
  margin-bottom: 12px;
}

.block__title {
  font-size: 15px;
  font-weight: 600;
}

/* 键值表 */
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
}

.kv__mono {
  font-family: Consolas, monospace;
}

.kv__amount {
  color: var(--brand);
  font-size: 20px;
  font-weight: 700;
}

/* 支付方式 */
.methods {
  display: flex;
  gap: 12px;
}

.method {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  cursor: pointer;
}

.method.is-active {
  border-color: var(--brand);
  background: var(--brand-tint);
}

.method.is-disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

.method__logo {
  padding: 3px 8px;
  border-radius: 3px;
  background: #1677ff;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
}

.method__logo--gray {
  background: #999;
}

.method__name {
  font-size: 13px;
}

.method__tag {
  padding: 0 6px;
  border-radius: 2px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  line-height: 15px;
}

.method__tag--gray {
  background: var(--text-3);
}

.hint {
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: #fff8e6;
  border: 1px solid #ffe1a8;
  color: #8a6116;
  font-size: 12px;
  line-height: 1.9;
}

.err {
  margin-top: 12px;
  padding: 8px 12px;
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
}

.hint__link {
  color: var(--brand);
  text-decoration: underline;
}

.actions {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 18px;
}

.pay__btn {
  height: 44px;
  padding: 0 24px;
  border-radius: var(--radius-sm);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
}

.pay__btn--alipay {
  background: #1677ff;
}

.pay__btn--alipay:hover {
  background: #0958d9;
}

/* 模拟支付：灰一点，和真实支付按钮区分开 */
.pay__btn--mock {
  background: #5c6470;
}

.pay__btn--mock:hover:not(:disabled) {
  background: #3f4753;
}

.pay__btn--mock:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.pay__cancel {
  font-size: 13px;
  color: var(--text-3);
}

/* 状态块 */
.panel {
  padding: 52px 24px;
  text-align: center;
}

.panel--success {
  padding: 44px 24px;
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
</style>
