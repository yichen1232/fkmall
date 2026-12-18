<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { fetchCouponCenter, receiveCoupon } from '@/api/coupon'
import type { CouponCenterItem } from '@/types/coupon'
import { useUserStore } from '@/stores/user'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 领券中心（对齐京东的版式：顶部 banner + 分类 tab + 券卡片网格）
 *
 * 数据链路：
 *   GET  /api/coupon/coupon/web/center?couponType=&page=&limit=
 *        -> coupon 服务只返回「已发布且还没过领取结束时间」的券，
 *           剩余可领、我已领、按钮状态都由后端算好（status 0 可领 / 1 未开始 / 2 已抢光 / 3 已领取）
 *   POST /api/coupon/coupon/web/receive?couponId=
 *        -> 后端加券行锁 + 条件扣减 + 写明细，业务校验失败的 message 直接返回给这里
 *
 * 注意：会员身份靠 session（FKMSESSION），前端不传 memberId；
 * 未登录也能逛，点「立即领取」才跳登录。
 */
const router = useRouter()
const user = useUserStore()

/** 顶部 tab：推荐 = 不传 couponType（对应券的 coupon_type：0 全场 / 1 会员 / 2 购物 / 3 注册） */
const tabs: Array<{ label: string; value: number | null }> = [
  { label: '推荐', value: null },
  { label: '全场赠券', value: 0 },
  { label: '会员赠券', value: 1 },
  { label: '购物赠券', value: 2 },
  { label: '注册赠券', value: 3 },
]

const activeTab = ref<number | null>(null)
const list = ref<CouponCenterItem[]>([])
const page = ref(1)
const pageSize = 12
const total = ref(0)
const loading = ref(false)
const error = ref('')
const receivingId = ref<number | null>(null)
const notice = ref('')
let noticeTimer: number | undefined

/**
 * 图片加载失败的券（couponId 集合）
 *
 * 有些券的 coupon_img 指向的是已经不存在的 OSS 地址（实测 demo/coupon-*.png 全是破图），
 * 破图时浏览器会把 alt 文字（券名）撑在缩略图里，很难看。
 * 这里在 <img @error> 时记下来，改用和「没有 coupon_img 的券」一样的「券」字占位。
 * 用 Set 而不是给每项加字段：列表项是接口返回的纯对象，不想污染数据。
 */
const brokenImgs = reactive(new Set<number>())

function onImgError(couponId: number) {
  brokenImgs.add(couponId)
}

const hasMore = computed(() => list.value.length < total.value)

function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 2600)
}

/** 金额展示：整数不带小数，避免出现 50.0000 */
function money(value: number | null | undefined): string {
  if (value === null || value === undefined) return '0'
  const n = Number(value)
  return Number.isInteger(n) ? String(n) : n.toFixed(2)
}

async function load(reset = false) {
  if (loading.value) return
  loading.value = true
  error.value = ''
  if (reset) {
    page.value = 1
    list.value = []
  }
  try {
    const result = await fetchCouponCenter({
      couponType: activeTab.value,
      page: page.value,
      limit: pageSize,
    })
    list.value = reset ? result.list : [...list.value, ...result.list]
    total.value = result.totalCount
  } catch (e) {
    error.value = friendlyError(e, '加载失败')
  } finally {
    loading.value = false
  }
}

function switchTab(value: number | null) {
  if (activeTab.value === value) return
  activeTab.value = value
  load(true)
}

function loadMore() {
  if (loading.value || !hasMore.value) return
  page.value += 1
  load()
}

async function receive(item: CouponCenterItem) {
  if (item.status !== 0 || receivingId.value !== null) return

  if (!user.isLogin) {
    router.push({ path: '/login.html', query: { redirect: '/coupon' } })
    return
  }

  receivingId.value = item.couponId
  try {
    await receiveCoupon(item.couponId)
    // 就地更新这张卡片，不整页重拉：重拉会把用户滚到的位置冲掉
    item.myReceived += 1
    item.remainCount = Math.max(0, item.remainCount - 1)
    if (item.perLimit && item.myReceived >= item.perLimit) {
      item.status = 3
      item.statusText = '已领取'
    }
    if (item.remainCount <= 0) {
      item.status = 2
      item.statusText = '已抢光'
    }
    toast('领取成功，可在「我的优惠券」查看')
  } catch (e) {
    toast(friendlyError(e, '领取失败'))
  } finally {
    receivingId.value = null
  }
}

onMounted(() => {
  load(true)
})
</script>

<template>
  <div class="coupon-center">
    <!-- 顶部 banner：和京东一样只做氛围，不放数据 -->
    <div class="banner">
      <h1>领券中心</h1>
      <p>券后好物 低至 1 元</p>
    </div>

    <div class="container">
      <!-- 分类 tab -->
      <div class="tabs">
        <button
          v-for="tab in tabs"
          :key="String(tab.value)"
          class="tab"
          :class="{ active: activeTab === tab.value }"
          type="button"
          @click="switchTab(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>

      <p v-if="error" class="hint error">{{ error }}</p>
      <p v-else-if="loading && list.length === 0" class="hint">正在加载优惠券…</p>
      <p v-else-if="list.length === 0" class="hint">当前没有可领的优惠券</p>

      <!-- 券卡片网格 -->
      <ul class="grid">
        <li v-for="item in list" :key="item.couponId" class="card">
          <div class="thumb">
            <img
              v-if="item.couponImg && !brokenImgs.has(item.couponId)"
              :src="item.couponImg"
              :alt="item.couponName"
              @error="onImgError(item.couponId)"
            />
            <span v-else class="thumb-fallback">券</span>
          </div>

          <div class="body">
            <p class="name" :title="item.couponName">{{ item.couponName }}</p>
            <p class="amount">
              <span class="symbol">¥</span>
              <span class="value">{{ money(item.amount) }}</span>
              <span class="threshold">满{{ money(item.minPoint) }}可用</span>
            </p>
            <p class="meta">
              <span>每人限领 {{ item.perLimit }} 张</span>
              <span v-if="item.remainCount > 0">剩余 {{ item.remainCount }}</span>
              <span v-else class="sold-out">已抢光</span>
            </p>
            <button
              class="claim"
              :class="{ disabled: item.status !== 0 }"
              type="button"
              :disabled="item.status !== 0 || receivingId === item.couponId"
              @click="receive(item)"
            >
              {{ receivingId === item.couponId ? '领取中…' : item.statusText }}
            </button>
          </div>
        </li>
      </ul>

      <div v-if="hasMore" class="more">
        <button class="more-btn" type="button" :disabled="loading" @click="loadMore">
          {{ loading ? '加载中…' : '加载更多' }}
        </button>
      </div>
    </div>

    <!-- 轻提示 -->
    <div v-if="notice" class="toast">{{ notice }}</div>
  </div>
</template>

<style scoped>
.coupon-center {
  min-height: 100vh;
  padding-bottom: 40px;
  background: #f4f4f4;
}

.banner {
  padding: 34px 0 30px;
  text-align: center;
  color: #fff;
  background: linear-gradient(90deg, #ff7a18 0%, #e1251b 100%);
}

.banner h1 {
  margin: 0;
  font-size: 34px;
  letter-spacing: 4px;
}

.banner p {
  margin: 10px 0 0;
  font-size: 14px;
  opacity: 0.92;
}

.container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 16px;
}

.tabs {
  display: flex;
  gap: 28px;
  padding: 16px 4px;
  margin-top: 12px;
  background: #fff;
  border-radius: 8px;
  overflow-x: auto;
}

.tab {
  flex: none;
  padding: 6px 2px;
  font-size: 15px;
  color: #333;
  background: none;
  border: none;
  border-bottom: 2px solid transparent;
  cursor: pointer;
}

.tab:hover {
  color: #e1251b;
}

.tab.active {
  font-weight: 600;
  color: #e1251b;
  border-bottom-color: #e1251b;
}

.hint {
  padding: 40px 0;
  text-align: center;
  color: #999;
}

.hint.error {
  color: #e1251b;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 14px;
  padding: 0;
  margin: 14px 0 0;
  list-style: none;
}

.card {
  display: flex;
  gap: 12px;
  padding: 14px;
  background: #fff;
  border-radius: 8px;
  transition: box-shadow 0.2s;
}

.card:hover {
  box-shadow: 0 4px 16px rgba(0, 0, 0, 0.1);
}

.thumb {
  flex: none;
  width: 96px;
  height: 96px;
  overflow: hidden;
  background: #fafafa;
  border-radius: 6px;
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.thumb-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  font-size: 30px;
  color: #ffb199;
}

.body {
  flex: 1;
  min-width: 0;
}

.name {
  margin: 0 0 6px;
  overflow: hidden;
  font-size: 14px;
  color: #333;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.amount {
  display: flex;
  align-items: baseline;
  gap: 2px;
  margin: 0;
  color: #e1251b;
}

.symbol {
  font-size: 16px;
}

.value {
  font-size: 30px;
  font-weight: 700;
  line-height: 1;
}

.threshold {
  margin-left: 6px;
  font-size: 13px;
  color: #e1251b;
}

.meta {
  display: flex;
  gap: 12px;
  margin: 8px 0 10px;
  font-size: 12px;
  color: #999;
}

.sold-out {
  color: #e1251b;
}

.claim {
  min-width: 92px;
  padding: 6px 14px;
  font-size: 13px;
  color: #fff;
  cursor: pointer;
  background: linear-gradient(90deg, #ff7a18, #e1251b);
  border: none;
  border-radius: 14px;
}

.claim.disabled {
  color: #999;
  cursor: not-allowed;
  background: #f2f2f2;
}

.more {
  padding: 24px 0 8px;
  text-align: center;
}

.more-btn {
  padding: 8px 30px;
  font-size: 14px;
  color: #666;
  cursor: pointer;
  background: #fff;
  border: 1px solid #e5e5e5;
  border-radius: 18px;
}

.toast {
  position: fixed;
  top: 50%;
  left: 50%;
  z-index: 99;
  padding: 10px 20px;
  font-size: 14px;
  color: #fff;
  background: rgba(0, 0, 0, 0.75);
  border-radius: 6px;
  transform: translate(-50%, -50%);
}
</style>
