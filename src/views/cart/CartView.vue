<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import CartRow from '@/components/cart/CartRow.vue'
import { useCartStore } from '@/stores/cart'
import { useUserStore } from '@/stores/user'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 购物车页
 *
 * 和老 cartList.html 的差别：
 *   - 老页面每次操作都是「GET + 整页 redirect 回 cart.html」
 *   - 这里改成「调接口 → 重新拉 /cart/web/list → 局部刷新」，页面不跳转
 *
 * 合计/勾选都是后端算的（CartVo 的 getter），前端只负责展示，不重算金额。
 * 未登录也能加购（cart 服务会给游客发 user-key Cookie），登录后 cart 服务会把游客车合并过来。
 */
const cartStore = useCartStore()
const user = useUserStore()
const router = useRouter()

const busy = ref(false)
const notice = ref('')
let noticeTimer: number | undefined

const items = computed(() => cartStore.items)
const isEmpty = computed(() => cartStore.isEmpty)

function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2400)
}

/** 包一层：所有写操作期间禁用交互，异常统一提示 */
async function run(action: () => Promise<void>, fallback: string) {
  if (busy.value) return
  busy.value = true
  try {
    await action()
  } catch (e) {
    toast(friendlyError(e, fallback))
  } finally {
    busy.value = false
  }
}

function toggleCheck(skuId: number, checked: boolean) {
  run(() => cartStore.toggleCheck(skuId, checked), '勾选失败')
}

function changeCount(skuId: number, num: number) {
  run(() => cartStore.changeCount(skuId, num), '修改数量失败')
}

function removeItem(skuId: number) {
  run(() => cartStore.remove(skuId), '删除失败')
}

function toggleAll() {
  run(() => cartStore.toggleCheckAll(!cartStore.checkAll), '全选失败')
}

function checkout() {
  if (cartStore.countNum === 0) {
    toast('购物车里没有商品')
    return
  }
  // 结算页要求登录（order 服务的拦截器在 /** 上），未登录先去登录再回来
  if (!user.isLogin) {
    router.push({ path: '/login.html', query: { redirect: '/toTrade' } })
    return
  }
  router.push('/toTrade')
}

onMounted(() => {
  cartStore.fetchCart()
})
</script>

<template>
  <div class="cart container">
    <header class="cart__head">
      <h1 class="cart__title">我的购物车</h1>
      <p v-if="user.isLogin" class="cart__user">已登录：{{ user.displayName }}</p>
      <p v-else class="cart__user cart__user--guest">未登录（游客购物车，登录后会自动合并）</p>
    </header>

    <!-- 加载中 -->
    <div v-if="cartStore.loading && isEmpty" class="cart__state card">
      <p>正在加载购物车…</p>
    </div>

    <!-- 出错 -->
    <div v-else-if="cartStore.error" class="cart__state card">
      <p class="cart__state-title">购物车加载失败</p>
      <p class="cart__state-text">{{ cartStore.error }}</p>
      <button type="button" class="btn-brand" @click="cartStore.fetchCart()">重试</button>
    </div>

    <!-- 空车 -->
    <div v-else-if="isEmpty" class="cart__state card">
      <p class="cart__state-title">购物车还是空的</p>
      <p class="cart__state-text">去逛逛，把喜欢的商品加进来吧。</p>
      <RouterLink to="/" class="btn-brand">去首页</RouterLink>
    </div>

    <!-- 正常 -->
    <template v-else>
      <div class="cart__table card">
        <div class="cart__table-head">
          <span class="col-check">
            <input type="checkbox" :checked="cartStore.checkAll" :disabled="busy" @change="toggleAll()" />
            全选
          </span>
          <span class="col-thumb">图片</span>
          <span class="col-title">商品信息</span>
          <span class="col-price">单价</span>
          <span class="col-qty">数量</span>
          <span class="col-subtotal">小计</span>
          <span class="col-op">操作</span>
        </div>

        <CartRow
          v-for="item in items"
          :key="item.skuId"
          :item="item"
          :busy="busy"
          @toggle-check="toggleCheck(item.skuId, $event)"
          @change-count="changeCount(item.skuId, $event)"
          @remove="removeItem(item.skuId)"
        />
      </div>

      <!-- 结算条 -->
      <div class="cart__bar card">
        <label class="cart__bar-all">
          <input type="checkbox" :checked="cartStore.checkAll" :disabled="busy" @change="toggleAll()" />
          全选
        </label>

        <RouterLink to="/" class="cart__bar-link">继续购物</RouterLink>

        <div class="cart__bar-right">
          <span class="cart__bar-info">
            已选 <b>{{ cartStore.countType }}</b> 种，共 <b>{{ cartStore.countNum }}</b> 件
          </span>
          <span class="cart__bar-total">
            合计（不含运费）：<b>¥{{ Number(cartStore.totalAmount).toFixed(2) }}</b>
          </span>
          <button type="button" class="cart__bar-btn" :disabled="busy" @click="checkout()">去结算</button>
        </div>
      </div>
    </template>

    <Transition name="toast">
      <div v-if="notice" class="toast">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.cart {
  padding-top: 16px;
}

.cart__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 48px;
}

.cart__title {
  font-size: 20px;
  font-weight: 700;
}

.cart__user {
  font-size: 12px;
  color: var(--text-3);
}

.cart__user--guest {
  color: #b8860b;
}

/* 表头 */
.cart__table {
  padding: 0 12px;
}

.cart__table-head {
  display: grid;
  grid-template-columns: 44px 100px minmax(0, 1fr) 100px 120px 110px 56px;
  align-items: center;
  gap: 12px;
  height: 42px;
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  color: var(--text-3);
}

.col-check {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;
}

.col-price,
.col-subtotal {
  text-align: right;
}

.col-qty {
  text-align: center;
}

.col-op {
  text-align: center;
}

/* 状态块 */
.cart__state {
  padding: 60px 24px;
  text-align: center;
}

.cart__state-title {
  margin-bottom: 10px;
  font-size: 16px;
  font-weight: 600;
}

.cart__state-text {
  margin-bottom: 18px;
  font-size: 13px;
  color: var(--text-2);
}

/* 结算条：吸在底部，页面滚也能看到 */
.cart__bar {
  position: sticky;
  bottom: 16px;
  display: flex;
  align-items: center;
  gap: 16px;
  margin-top: 12px;
  padding: 0 16px;
  height: 56px;
  box-shadow: var(--shadow-md);
}

.cart__bar-all {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  cursor: pointer;
}

.cart__bar-link {
  font-size: 13px;
  color: var(--text-2);
}

.cart__bar-link:hover {
  color: var(--brand);
}

.cart__bar-right {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-left: auto;
}

.cart__bar-info {
  font-size: 12px;
  color: var(--text-2);
}

.cart__bar-info b {
  color: var(--brand);
}

.cart__bar-total {
  font-size: 13px;
  color: var(--text-2);
}

.cart__bar-total b {
  color: var(--brand);
  font-size: 20px;
}

.cart__bar-btn {
  height: 40px;
  padding: 0 32px;
  border-radius: var(--radius-sm);
  background: var(--brand);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  transition: background 0.2s;
}

.cart__bar-btn:hover:not(:disabled) {
  background: var(--brand-dark);
}

.cart__bar-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

/* 轻提示 */
.toast {
  position: fixed;
  left: 50%;
  bottom: 88px;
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
