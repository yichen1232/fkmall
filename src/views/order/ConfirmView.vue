<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { addAddress, getFare, getOrderConfirm, listAddresses, submitOrder } from '@/api/order'
import type { AddressPayload } from '@/api/order'
import RegionPicker from '@/components/order/RegionPicker.vue'
import type { MemberAddress, OrderConfirm } from '@/types/order'
import type { RegionValue } from '@/types/region'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'

/**
 * 订单确认页（结算页）
 *
 * 版式对齐京东「商品结算」：
 *   左列（跟着页面滚）  收货人信息 / 订单信息（店铺、配送、商品、留言）
 *   右列（sticky 停住） 付款详情（商品总额 / 运费 / 应付总额）+ 支付方式 + 提交订单
 *
 * 数据来源：GET /api/order/web/confirm -> orderService.confirmOrder()
 *   它自己去 cart 拿「已勾选商品」、去 member 拿「收货地址」、去 ware 拿「库存」。
 *   所以这页能不能打开取决于 cart(40000) + member(8000) + ware(11000) 都在。
 *
 * 运费必须自己查：订单服务提交时校验 `payPrice == 商品总额 + 运费`，
 * 而 confirm 返回的 payPrice 只含商品总额（运费 = 手机号最后一位）。
 *
 * 支付方式在右栏只是展示（和收银台 PayView 的口径一致：支付宝沙箱已接、微信未接入）；
 * 真正的支付动作在提交订单之后的「等待付款 → 收银台」完成。
 */
const router = useRouter()
const user = useUserStore()
const cartStore = useCartStore()

const loading = ref(true)
const error = ref('')
const confirm = ref<OrderConfirm | null>(null)

const addresses = ref<MemberAddress[]>([])
const selectedAddressId = ref<number | null>(null)
/** 运费：ware 的 getFare 算（手机号最后一位），随选中地址变化 */
const freight = ref(0)

/** 地址超过 3 个时先折叠，点「展开全部地址」再全显示（京东同款交互） */
const showAllAddress = ref(false)

/** 买家留言，提交时作为 remarks 传给后端，落 oms_order.note */
const remarks = ref('')

const submitting = ref(false)

const showAddressForm = ref(false)
const savingAddress = ref(false)
const addressError = ref('')
const form = ref<AddressPayload>({
  name: '',
  phone: '',
  province: '',
  city: '',
  region: '',
  areacode: '',
  detailAddress: '',
  defaultStatus: 0,
})

/**
 * 省市区选择器的 v-model：和 form 的 province/city/region/areacode 双向同步。
 * 选择器内部只关心这四个字段，不直接改整个 form（避免它误改 name/phone）。
 */
const regionValue = computed<RegionValue>({
  get: () => ({
    province: form.value.province,
    city: form.value.city,
    region: form.value.region,
    adcode: form.value.areacode,
  }),
  set: (value) => {
    form.value.province = value.province
    form.value.city = value.city
    form.value.region = value.region
    form.value.areacode = value.adcode ?? ''
  },
})

const notice = ref('')
let noticeTimer: number | undefined

const items = computed(() => confirm.value?.items ?? [])
const isEmpty = computed(() => !loading.value && !error.value && items.value.length === 0)
const selectedAddress = computed(
  () => addresses.value.find((item) => item.id === selectedAddressId.value) ?? null,
)
/** 包邮：后端 confirm 时按购物车的 skuId 查，整单包邮则运费由商家承担 */
const allFreeShipping = computed(() => confirm.value?.allFreeShipping === true)
/** 应付总额 = 商品总额 + 运费（包邮时运费为 0，必须和后端 payAmount 同口径） */
const goodsTotal = computed(() => Number(confirm.value?.total ?? 0))
const payTotal = computed(() => goodsTotal.value + freight.value)

const visibleAddresses = computed(() =>
  showAllAddress.value ? addresses.value : addresses.value.slice(0, 3),
)
const hasMoreAddresses = computed(() => addresses.value.length > 3)

function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2600)
}

function formatPrice(value: number | null | undefined): string {
  return Number(value ?? 0).toFixed(2)
}

/** 地址行展示：省市区拼一起，避免 null 出现 "nullnull" */
function addressText(address: MemberAddress): string {
  return [address.province, address.city, address.region].filter(Boolean).join(' ')
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    confirm.value = await getOrderConfirm()

    addresses.value = confirm.value.memberAddressVos ?? []
    // 优先选中默认地址，其次第一条
    const preferred =
      addresses.value.find((item) => item.defaultStatus === 1) ?? addresses.value[0] ?? null
    selectedAddressId.value = preferred ? preferred.id : null
  } catch (e) {
    const message = e instanceof Error ? e.message : '加载失败'
    error.value = message.includes('请先登录')
      ? '需要登录才能结算，请先登录'
      : `结算页加载失败：${message}（确认 cart 40000 / member 8000 / ware 11000 是否都在运行）`
  } finally {
    loading.value = false
  }
}

/** 只刷新地址（新增地址后不用重新跑整个 confirmOrder） */
async function reloadAddresses() {
  try {
    addresses.value = await listAddresses()
    const preferred = addresses.value.find((item) => item.defaultStatus === 1) ?? addresses.value[0]
    if (preferred && !addresses.value.some((item) => item.id === selectedAddressId.value)) {
      selectedAddressId.value = preferred.id
    }
  } catch (e) {
    toast(e instanceof Error ? e.message : '地址刷新失败')
  }
}

async function submitAddress() {
  addressError.value = ''
  if (!form.value.name.trim() || !form.value.phone.trim() || !form.value.detailAddress.trim()) {
    addressError.value = '收货人、手机号、详细地址都要填'
    return
  }
  if (!form.value.province || !form.value.city || !form.value.region) {
    addressError.value = '请选择所在地区（省 / 市 / 区）'
    return
  }
  if (!/^1[3-9]\d{9}$/.test(form.value.phone.trim())) {
    addressError.value = '手机号格式不正确'
    return
  }

  savingAddress.value = true
  try {
    addresses.value = await addAddress({
      ...form.value,
      name: form.value.name.trim(),
      phone: form.value.phone.trim(),
      detailAddress: form.value.detailAddress.trim(),
    })
    const created = addresses.value[addresses.value.length - 1]
    if (created) selectedAddressId.value = created.id
    showAddressForm.value = false
    // 清空表单（省市区也一起清，避免下次打开还带着上一条地址的地区）
    form.value = {
      ...form.value,
      name: '',
      phone: '',
      province: '',
      city: '',
      region: '',
      areacode: '',
      detailAddress: '',
      defaultStatus: 0,
    }
    toast('地址已保存')
  } catch (e) {
    addressError.value = e instanceof Error ? e.message : '保存失败'
  } finally {
    savingAddress.value = false
  }
}

function submitOrderNow() {
  const address = selectedAddress.value
  const token = confirm.value?.orderToken
  if (!address || !token) {
    toast('请先选择收货地址')
    return
  }
  if (submitting.value) return

  submitting.value = true
  submitOrder({
    addrId: address.id,
    // 关键：商品总额 + 运费，和后端 createOrder 里的 payAmount 同口径
    payPrice: Number(payTotal.value.toFixed(2)),
    orderToken: token,
    // 买家留言：后端 buildOrder 会落到 oms_order.note
    remarks: remarks.value.trim() || undefined,
  })
    .then(async (result) => {
      // 下单成功后后端已经清空了 Redis 里该会员的购物车，前端同步一下角标
      await cartStore.fetchCart()
      // 参考原版流程：结算 → 提交成功 → 「等待付款」页 → 收银台
      router.push({
        path: '/orderSuccess.html',
        query: { orderSn: result.orderSn, payAmount: String(result.payAmount) },
      })
    })
    .catch((e) => {
      toast(e instanceof Error ? e.message : '下单失败')
    })
    .finally(() => {
      submitting.value = false
    })
}

/**
 * 换地址 -> 重新查运费（ware 按手机号最后一位算，所以换地址会变）
 *
 * 整单包邮时不再查：运费由商家承担，页面固定 0，
 * 和后端 applyFreeShipping() 的结果对齐，否则提交必然「价格有变化」。
 */
watch(selectedAddressId, async (id) => {
  if (!id) {
    freight.value = 0
    return
  }
  if (allFreeShipping.value) {
    freight.value = 0
    return
  }
  freight.value = await getFare(id)
})

function goLogin() {
  router.push({ path: '/login.html', query: { redirect: '/toTrade' } })
}

onMounted(load)
</script>

<template>
  <div class="confirm container">
    <header class="confirm__head">
      <h1 class="confirm__title">确认订单</h1>
      <RouterLink to="/cart.html" class="confirm__back">‹ 返回购物车</RouterLink>
    </header>

    <!-- 未登录 -->
    <div v-if="error && error.includes('登录')" class="panel card">
      <p class="panel__title">请先登录</p>
      <p class="panel__text">结算需要用到你的收货地址，登录后才能继续。</p>
      <button type="button" class="btn-brand" @click="goLogin()">去登录</button>
    </div>

    <!-- 其他错误 -->
    <div v-else-if="error" class="panel card">
      <p class="panel__title">结算页加载失败</p>
      <p class="panel__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load()">重试</button>
    </div>

    <div v-else-if="loading" class="panel card">
      <p class="panel__text">正在加载结算信息…</p>
    </div>

    <!-- 没有勾选商品 -->
    <div v-else-if="isEmpty" class="panel card">
      <p class="panel__title">没有勾选的商品</p>
      <p class="panel__text">回到购物车勾选商品后再来结算。</p>
      <RouterLink to="/cart.html" class="btn-brand">去购物车</RouterLink>
    </div>

    <template v-else>
      <div class="cols">
        <!-- ============ 左列：跟着页面滚 ============ -->
        <div class="cols__main">
          <!-- 收货人信息 -->
          <section class="block card">
            <div class="block__head">
              <h2 class="block__title">收货人信息</h2>
              <span v-if="addresses.length > 0" class="block__hint">共 {{ addresses.length }} 个地址</span>
              <button type="button" class="block__action" @click="showAddressForm = !showAddressForm">
                {{ showAddressForm ? '收起' : '＋ 新增地址' }}
              </button>
            </div>

            <div v-if="visibleAddresses.length" class="addr-list">
              <button
                v-for="address in visibleAddresses"
                :key="address.id"
                type="button"
                class="addr"
                :class="{ 'is-active': selectedAddressId === address.id }"
                @click="selectedAddressId = address.id"
              >
                <span class="addr__radio" aria-hidden="true"></span>
                <span class="addr__body">
                  <span class="addr__line1">
                    <span v-if="address.defaultStatus === 1" class="addr__tag">默认</span>
                    <span class="addr__region">{{ addressText(address) }}</span>
                  </span>
                  <span class="addr__line2">{{ address.detailAddress }}</span>
                  <span class="addr__line3">
                    <span class="addr__name">{{ address.name }}</span>
                    <span class="addr__phone">{{ address.phone }}</span>
                  </span>
                </span>
              </button>
            </div>

            <p v-else class="block__empty">还没有收货地址，先新增一个。</p>

            <button
              v-if="hasMoreAddresses"
              type="button"
              class="addr-more"
              @click="showAllAddress = !showAllAddress"
            >
              {{ showAllAddress ? '收起地址 ▴' : `展开全部地址（${addresses.length}）▾` }}
            </button>

            <!-- 新增地址表单 -->
            <div v-if="showAddressForm" class="addr-form">
              <div class="addr-form__grid">
                <label class="field field--wide">
                  <span class="field__label">收货人</span>
                  <input v-model="form.name" class="field__input" type="text" placeholder="姓名" />
                </label>
                <label class="field field--wide">
                  <span class="field__label">手机号</span>
                  <input v-model="form.phone" class="field__input" type="tel" placeholder="11 位手机号" />
                </label>
                <div class="field field--full">
                  <span class="field__label">所在地区</span>
                  <!-- 省 / 市 / 区：京东那种下拉面板（api/region.ts + RegionPicker.vue） -->
                  <RegionPicker v-model="regionValue" />
                </div>
                <label class="field field--full">
                  <span class="field__label">详细地址</span>
                  <input
                    v-model="form.detailAddress"
                    class="field__input"
                    type="text"
                    placeholder="街道、门牌号、小区、楼栋"
                  />
                </label>
              </div>

              <label class="addr-form__default">
                <input v-model="form.defaultStatus" type="checkbox" :true-value="1" :false-value="0" />
                <span>设为默认收货地址，下单时会优先使用该地址</span>
              </label>

              <p v-if="addressError" class="addr-form__error">{{ addressError }}</p>

              <div class="addr-form__actions">
                <button type="button" class="btn-brand" :disabled="savingAddress" @click="submitAddress()">
                  {{ savingAddress ? '保存中…' : '保存地址' }}
                </button>
                <button type="button" class="addr-form__cancel" @click="showAddressForm = false">取消</button>
              </div>
            </div>

            <p v-if="!user.isLogin" class="block__warn">未登录状态下无法保存地址。</p>
          </section>

          <!-- 订单信息 -->
          <section class="block card">
            <div class="block__head">
              <h2 class="block__title">订单信息</h2>
              <span class="block__hint">共 {{ confirm?.count ?? 0 }} 件</span>
              <RouterLink to="/cart.html" class="block__action">返回购物车</RouterLink>
            </div>

            <!-- 店铺 -->
            <div class="shop">
              <span class="shop__badge">自营</span>
              <span class="shop__name">方块自营官方店</span>
            </div>

            <!-- 配送 -->
            <div class="delivery">
              <span class="delivery__label">配送</span>
              <span class="delivery__value">方块快递 · 预计明天发货</span>
            </div>

            <!-- 商品 -->
            <ul class="goods-list">
              <li v-for="item in items" :key="item.skuId" class="goods">
                <RouterLink :to="`/${item.skuId}.html`" class="goods__thumb">
                  <img :src="item.image" :alt="item.title" loading="lazy" />
                </RouterLink>
                <div class="goods__body">
                  <RouterLink :to="`/${item.skuId}.html`" class="goods__title ellipsis-2">{{ item.title }}</RouterLink>
                  <p v-if="item.skuAttrValues && item.skuAttrValues.length" class="goods__attrs">
                    <span v-for="attr in item.skuAttrValues" :key="attr" class="goods__attr">{{ attr }}</span>
                  </p>
                  <p class="goods__service">支持 7 天无理由退货</p>
                </div>
                <span class="goods__price">¥{{ formatPrice(item.price) }}</span>
                <span class="goods__count">×{{ item.count }}</span>
                <span class="goods__subtotal">¥{{ formatPrice(item.totalPrice) }}</span>
              </li>
            </ul>

            <!-- 留言 -->
            <div class="remark">
              <label class="remark__label" for="order-remark">留言</label>
              <input
                id="order-remark"
                v-model="remarks"
                class="remark__input"
                type="text"
                maxlength="200"
                placeholder="选填，建议先与商家沟通确认（最多 200 字）"
              />
            </div>
          </section>
        </div>

        <!-- ============ 右列：sticky 付款详情 ============ -->
        <aside class="cols__side">
          <div class="side card">
            <p class="side__safe">
              <svg class="side__safe-icon" viewBox="0 0 20 20" aria-hidden="true">
                <path
                  d="M10 1.6 3.6 4v5.6c0 4 2.7 7.4 6.4 8.8 3.7-1.4 6.4-4.8 6.4-8.8V4L10 1.6zm0 4.2a2 2 0 1 1 0 4 2 2 0 0 1 0-4zm0 8.4c-1.6 0-3-.8-3.8-2 .8-1 2.2-1.6 3.8-1.6s3 .6 3.8 1.6c-.8 1.2-2.2 2-3.8 2z"
                />
              </svg>
              支付安全保障中
            </p>

            <div class="side__block">
              <div class="side__head">
                <h2 class="side__title">付款详情</h2>
                <span class="side__hint">共 {{ confirm?.count ?? 0 }} 件商品</span>
              </div>

              <ul class="side__rows">
                <li class="side__row">
                  <span>商品总额</span>
                  <b>¥{{ formatPrice(confirm?.total) }}</b>
                </li>
                <li class="side__row">
                  <span>{{ allFreeShipping ? '运费（本单商品包邮）' : '运费（按手机号尾号计算）' }}</span>
                  <b v-if="allFreeShipping">包邮 ¥0.00</b>
                  <b v-else>¥{{ formatPrice(freight) }}</b>
                </li>
                <li class="side__row side__row--muted">
                  <span>收货人</span>
                  <b>{{ selectedAddress ? `${selectedAddress.name} ${selectedAddress.phone}` : '未选择' }}</b>
                </li>
              </ul>
            </div>

            <div class="side__block">
              <h2 class="side__title">支付方式</h2>
              <ul class="pays">
                <li class="pay is-active">
                  <span class="pay__radio" aria-hidden="true"></span>
                  <span class="pay__name">支付宝（沙箱）</span>
                </li>
                <li class="pay is-disabled">
                  <span class="pay__radio" aria-hidden="true"></span>
                  <span class="pay__name">微信支付</span>
                  <span class="pay__tag">未接入</span>
                </li>
              </ul>
              <p class="side__note">提交后在收银台完成支付（支付宝沙箱 / 模拟支付）。</p>
            </div>

            <div class="side__total">
              <span>应付总额</span>
              <b>¥{{ formatPrice(payTotal) }}</b>
            </div>

            <button
              type="button"
              class="side__submit"
              :disabled="submitting || !selectedAddress"
              @click="submitOrderNow()"
            >
              {{ submitting ? '提交中…' : '提交订单' }}
            </button>

            <p class="side__tip">
              应付 = 商品总额 + 运费，提交时后端会按这个口径再校验一次价格。
              订单令牌（orderToken）是一次性的，同一张页面只能提交一次。
              <template v-if="allFreeShipping">本单商品全部包邮，运费由商家承担，实付里不含运费。</template>
            </p>
          </div>
        </aside>
      </div>
    </template>

    <Transition name="toast">
      <div v-if="notice" class="toast">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.confirm {
  padding-top: 12px;
  padding-bottom: 36px;
}

.confirm__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 46px;
}

.confirm__title {
  font-size: 20px;
  font-weight: 700;
}

.confirm__back {
  font-size: 12px;
  color: var(--text-3);
}

.confirm__back:hover {
  color: var(--brand);
}

/* ---------- 两列布局：左内容滚动 + 右付款栏 sticky ---------- */
.cols {
  display: grid;
  /* 右栏固定 360px，左栏自适应（1190 - 360 - 20 ≈ 810） */
  grid-template-columns: minmax(0, 1fr) 360px;
  gap: 20px;
  align-items: start;
}

.cols__main {
  min-width: 0;
}

.cols__side {
  position: sticky;
  /* 顶部导航条 44px 是 sticky 的，避开它 */
  top: 56px;
  max-height: calc(100vh - 68px);
  overflow-y: auto;
  scrollbar-width: thin;
}

/* 通用块 */
.block {
  margin-bottom: 14px;
  padding: 16px;
}

.block__head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.block__title {
  font-size: 15px;
  font-weight: 600;
}

.block__hint {
  font-size: 12px;
  color: var(--text-3);
}

.block__action {
  margin-left: auto;
  font-size: 12px;
  color: var(--brand);
}

.block__empty {
  padding: 12px 0;
  font-size: 13px;
  color: var(--text-3);
}

.block__warn {
  margin-top: 8px;
  font-size: 12px;
  color: #b8860b;
}

/* ---------- 地址卡片 ---------- */
.addr-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.addr {
  display: flex;
  gap: 8px;
  padding: 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  text-align: left;
  transition: all 0.15s;
}

.addr:hover {
  border-color: var(--brand);
}

.addr.is-active {
  border-color: var(--brand);
  background: var(--brand-tint);
}

.addr__radio {
  flex: 0 0 auto;
  width: 14px;
  height: 14px;
  margin-top: 3px;
  border: 1px solid var(--line-strong);
  border-radius: 50%;
  background: var(--white);
}

.addr.is-active .addr__radio {
  border: 4px solid var(--brand);
}

.addr__body {
  min-width: 0;
}

.addr__line1 {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-2);
}

.addr__tag {
  flex: 0 0 auto;
  padding: 0 5px;
  border-radius: 2px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  line-height: 14px;
}

.addr__region {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.addr__line2 {
  display: block;
  margin-top: 3px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  line-height: 18px;
  word-break: break-all;
}

.addr__line3 {
  display: block;
  margin-top: 3px;
  font-size: 12px;
  color: var(--text-2);
}

.addr__name {
  color: var(--text);
}

.addr__phone {
  margin-left: 8px;
}

.addr-more {
  display: block;
  margin: 10px auto 0;
  font-size: 12px;
  color: var(--text-3);
}

.addr-more:hover {
  color: var(--brand);
}

/* ---------- 新增地址表单 ---------- */
.addr-form {
  margin-top: 14px;
  padding: 14px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
}

.addr-form__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px 12px;
}

.field {
  min-width: 0;
}

.field--wide {
  grid-column: span 2;
}

/* 详细地址独占一行（省市区选择器占了 2 列） */
.field--full {
  grid-column: 1 / -1;
}

/* 设为默认收货地址 */
.addr-form__default {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 12px;
  font-size: 12px;
  color: var(--brand);
  cursor: pointer;
}

.addr-form__default input {
  width: 14px;
  height: 14px;
  accent-color: var(--brand);
}

.field__label {
  display: block;
  margin-bottom: 4px;
  font-size: 11px;
  color: var(--text-3);
}

.field__input {
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  outline: none;
  font-size: 13px;
  background: var(--white);
}

.field__input:focus {
  border-color: var(--brand);
}

.addr-form__error {
  margin-top: 8px;
  padding: 6px 10px;
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  font-size: 12px;
}

.addr-form__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
}

.addr-form__cancel {
  font-size: 12px;
  color: var(--text-3);
}

/* ---------- 店铺 / 配送 ---------- */
.shop {
  display: flex;
  align-items: center;
  gap: 8px;
  padding-bottom: 10px;
}

.shop__badge {
  padding: 0 5px;
  border-radius: 2px;
  background: var(--brand);
  color: #fff;
  font-size: 10px;
  line-height: 15px;
}

.shop__name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}

.delivery {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
  padding: 8px 10px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  font-size: 12px;
}

.delivery__label {
  flex: 0 0 auto;
  color: var(--text-3);
}

.delivery__value {
  color: var(--text-2);
}

/* ---------- 商品清单 ---------- */
.goods-list {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--line);
}

.goods {
  display: grid;
  grid-template-columns: 72px minmax(0, 1fr) 100px 70px 110px;
  align-items: center;
  gap: 12px;
  padding: 12px 0;
  border-bottom: 1px solid var(--line);
}

.goods__thumb {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  border: 1px solid var(--line);
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: var(--white);
}

.goods__thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.goods__title {
  font-size: 13px;
  line-height: 19px;
  color: var(--text);
}

.goods__title:hover {
  color: var(--brand);
}

.goods__attrs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 4px;
}

.goods__attr {
  padding: 1px 6px;
  border-radius: 2px;
  background: var(--bg-soft);
  color: var(--text-3);
  font-size: 11px;
}

.goods__service {
  margin-top: 6px;
  font-size: 11px;
  color: var(--text-3);
}

.goods__price,
.goods__count {
  font-size: 13px;
  color: var(--text-2);
  text-align: right;
}

.goods__subtotal {
  font-size: 14px;
  font-weight: 600;
  color: var(--brand);
  text-align: right;
}

/* ---------- 留言 ---------- */
.remark {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
}

.remark__label {
  flex: 0 0 44px;
  font-size: 12px;
  color: var(--text-3);
}

.remark__input {
  flex: 1;
  min-width: 0;
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  outline: none;
  font-size: 13px;
  background: var(--white);
}

.remark__input:focus {
  border-color: var(--brand);
}

/* ---------- 右列：付款详情 ---------- */
.side {
  padding: 0 18px 18px;
}

.side__safe {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 -18px 14px;
  padding: 12px 18px;
  border-radius: var(--radius) var(--radius) 0 0;
  background: #fff8ef;
  color: #b8860b;
  font-size: 12px;
}

.side__safe-icon {
  width: 16px;
  height: 16px;
  fill: currentColor;
}

.side__block + .side__block {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.side__head {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.side__title {
  font-size: 15px;
  font-weight: 600;
}

.side__hint {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.side__rows {
  margin: 0;
  padding: 0;
  list-style: none;
}

.side__row {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  padding: 4px 0;
  font-size: 13px;
  color: var(--text-2);
}

.side__row b {
  color: var(--text);
  font-weight: 600;
}

.side__row--muted {
  font-size: 12px;
  color: var(--text-3);
}

.side__row--muted b {
  color: var(--text-2);
  font-weight: 400;
}

/* 支付方式 */
.pays {
  margin: 10px 0 0;
  padding: 0;
  list-style: none;
}

.pay {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 0;
  font-size: 13px;
  color: var(--text);
}

.pay__radio {
  flex: 0 0 auto;
  width: 14px;
  height: 14px;
  border: 1px solid var(--line-strong);
  border-radius: 50%;
  background: var(--white);
}

.pay.is-active .pay__radio {
  border: 4px solid var(--brand);
}

.pay.is-disabled {
  color: var(--text-3);
}

.pay.is-disabled .pay__radio {
  background: var(--bg-soft);
}

.pay__tag {
  margin-left: auto;
  padding: 0 6px;
  border-radius: 2px;
  background: var(--bg-soft);
  color: var(--text-3);
  font-size: 11px;
}

.side__note {
  margin-top: 8px;
  font-size: 11px;
  line-height: 1.7;
  color: var(--text-3);
}

/* 应付总额 + 提交 */
.side__total {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--line);
  font-size: 13px;
  color: var(--text-2);
}

.side__total b {
  color: var(--brand);
  font-size: 24px;
  font-weight: 700;
}

.side__submit {
  width: 100%;
  height: 46px;
  margin-top: 14px;
  border-radius: var(--radius-sm);
  background: var(--brand);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  transition: background 0.2s;
}

.side__submit:hover:not(:disabled) {
  background: var(--brand-dark);
}

.side__submit:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.side__tip {
  margin-top: 10px;
  font-size: 11px;
  line-height: 1.8;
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
