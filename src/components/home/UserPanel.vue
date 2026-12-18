<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchMyCoupons } from '@/api/coupon'
import { listMyOrders } from '@/api/order'
import { useUserStore } from '@/stores/user'
import type { MyCoupon } from '@/types/coupon'

/**
 * 首屏右侧：用户面板（仿京东那个会员卡）
 *
 * 版式（对齐京东）：
 *   ① 头像 + 昵称 + 切换账号/退出
 *   ② 四个数字：优惠券 / 积分 / 成长值 / 待付款
 *   ③ 横幅：N 张优惠券待使用  -> 领券中心
 *   ④ 四个图标入口：我的订单 / 购物车 / 领券中心 / 秒杀
 *
 * 和京东的差别（故意的）：京东是「优惠券 / 京豆 / 红包 / 京东E卡」，
 * 我们项目里没有红包和 E 卡这两块业务，所以换成真实存在的指标，
 * 不摆一个永远显示 0 的假格子。数字全部来自真实接口，登录后才拉：
 *   优惠券数 -> GET /coupon/coupon/web/mine（数一下返回的 list）
 *   待付款   -> GET /order/order/listWithItem?status=0（取 totalCount，只查 1 条）
 *   积分/成长值 -> 登录时 /auth/web/me 已经带回 member.integration / member.growth
 *
 * 未登录：显示登录/注册入口，数字保持 0（和京东一样），不请求接口。
 */
const router = useRouter()
const user = useUserStore()

const couponCount = ref(0)
const unpaidCount = ref(0)

const integration = computed(() => user.member?.integration ?? 0)
const growth = computed(() => user.member?.growth ?? 0)

/** 昵称太长要省略，hover 看全名（用户面板只有 190px 宽） */
const name = computed(() => user.displayName || '方块会员')

const bannerText = computed(() => {
  if (!user.isLogin) return '登录后查看我的优惠券'
  return couponCount.value > 0
    ? `${couponCount.value} 张优惠券待使用`
    : '暂无可用优惠券，去领一张'
})

/**
 * 拉登录后的数字。
 * 任一接口失败都只是显示 0 —— 首页右栏不能因为优惠券服务挂了就整块空掉。
 */
async function loadStats() {
  if (!user.isLogin) {
    couponCount.value = 0
    unpaidCount.value = 0
    return
  }

  const [coupons, page] = await Promise.all([
    fetchMyCoupons().catch(() => [] as MyCoupon[]),
    listMyOrders(1, 1, 0).catch(() => null),
  ])

  couponCount.value = coupons.length
  unpaidCount.value = page?.totalCount ?? 0
}

// isLogin 由 DefaultLayout 启动时的 fetchMe() 决定，登录/退出都会变，跟着重新拉
watch(() => user.isLogin, loadStats, { immediate: true })

async function doLogout() {
  await user.logout()
  // member 置空后 watch 会把数字清零，不用手动刷页面
}

async function switchAccount() {
  await user.logout()
  router.push({ path: '/login.html' })
}
</script>

<template>
  <div class="user card">
    <!-- ① 头像 + 昵称 + 账号操作 -->
    <div class="user__head">
      <img class="user__avatar" :src="user.avatar" alt="用户头像" loading="lazy" />

      <div class="user__id">
        <template v-if="user.isLogin">
          <p class="user__name" :title="name">{{ name }}</p>
          <p class="user__ops">
            <button type="button" class="user__op" @click="switchAccount">切换账号</button>
            <span class="user__sep">|</span>
            <button type="button" class="user__op" @click="doLogout">退出</button>
          </p>
        </template>

        <template v-else>
          <p class="user__name">Hi，欢迎来到方块商城</p>
          <p class="user__ops">
            <RouterLink to="/login.html" class="user__op user__op--brand">登录</RouterLink>
            <span class="user__sep">|</span>
            <RouterLink to="/reg.html" class="user__op">免费注册</RouterLink>
          </p>
        </template>
      </div>
    </div>

    <!-- ② 四个数字 -->
    <ul class="user__stats">
      <li class="stat">
        <RouterLink to="/coupon" class="stat__link">
          <b class="stat__num">{{ couponCount }}</b>
          <span class="stat__label">优惠券</span>
        </RouterLink>
      </li>
      <li class="stat">
        <RouterLink to="/order" class="stat__link">
          <b class="stat__num">{{ unpaidCount }}</b>
          <span class="stat__label">待付款</span>
        </RouterLink>
      </li>
      <li class="stat">
        <RouterLink to="/plus" class="stat__link">
          <b class="stat__num">{{ integration }}</b>
          <span class="stat__label">积分</span>
        </RouterLink>
      </li>
      <li class="stat">
        <RouterLink to="/plus" class="stat__link">
          <b class="stat__num">{{ growth }}</b>
          <span class="stat__label">成长值</span>
        </RouterLink>
      </li>
    </ul>

    <!-- ③ 优惠券横幅 -->
    <RouterLink to="/coupon" class="user__banner">
      <svg class="user__banner-icon" viewBox="0 0 20 20" aria-hidden="true">
        <rect
          x="1.6"
          y="4.8"
          width="16.8"
          height="10.4"
          rx="1.6"
          fill="none"
          stroke="currentColor"
          stroke-width="1.4"
        />
        <path d="M10 6.4v7.2" stroke="currentColor" stroke-width="1.4" stroke-dasharray="1.8 1.6" />
      </svg>
      <span class="user__banner-text">{{ bannerText }}</span>
      <span class="user__banner-arrow">›</span>
    </RouterLink>

    <!-- ④ 四个入口（都是真实页面，不放"浏览记录/店铺关注"这种还没做的） -->
    <ul class="user__entries">
      <li>
        <RouterLink to="/order" class="entry">
          <svg class="entry__icon" viewBox="0 0 20 20" aria-hidden="true">
            <rect
              x="3.2"
              y="2.2"
              width="13.6"
              height="15.6"
              rx="1.6"
              fill="none"
              stroke="currentColor"
              stroke-width="1.4"
            />
            <path d="M6.2 6.4h7.6M6.2 10h7.6M6.2 13.6h4.6" stroke="currentColor" stroke-width="1.4" />
          </svg>
          <span class="entry__label">我的订单</span>
        </RouterLink>
      </li>
      <li>
        <RouterLink to="/cart" class="entry">
          <svg class="entry__icon" viewBox="0 0 20 20" aria-hidden="true">
            <path
              d="M2 2.5h1.8l.5 2.4h12.4l-1.6 6.6H6.2L4.6 2.5H2zm4.9 12.4a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8zm7.4 0a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8z"
            />
          </svg>
          <span class="entry__label">购物车</span>
        </RouterLink>
      </li>
      <li>
        <RouterLink to="/coupon" class="entry">
          <svg class="entry__icon" viewBox="0 0 20 20" aria-hidden="true">
            <path
              d="M2.4 6.2h15.2v3a1.9 1.9 0 0 0 0 3.6v3H2.4v-3a1.9 1.9 0 0 0 0-3.6v-3z"
              fill="none"
              stroke="currentColor"
              stroke-width="1.4"
            />
          </svg>
          <span class="entry__label">领券</span>
        </RouterLink>
      </li>
      <li>
        <RouterLink to="/seckill" class="entry">
          <svg class="entry__icon" viewBox="0 0 20 20" aria-hidden="true">
            <path d="M11.4 1.4 4.2 11.9h4.3L8 18.6l7.4-10.8h-4.4z" />
          </svg>
          <span class="entry__label">秒杀</span>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.user {
  flex: 0 0 auto;
  padding: 12px;
  /* 京东那块是淡粉渐变，只染上半部分，下半部分回到白色 */
  background: linear-gradient(180deg, #fff2ee 0%, #fff 46%);
}

/* ---------- ① 头部 ---------- */
.user__head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user__avatar {
  flex: 0 0 auto;
  width: 42px;
  height: 42px;
  border-radius: 50%;
  object-fit: cover;
  background: var(--bg-soft);
}

.user__id {
  min-width: 0;
}

.user__name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user__ops {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  font-size: 11px;
  color: var(--text-3);
}

.user__op {
  color: var(--text-3);
  transition: color 0.2s;
}

.user__op:hover {
  color: var(--brand);
}

.user__op--brand {
  color: var(--brand);
  font-weight: 600;
}

.user__sep {
  color: var(--line-strong);
}

/* ---------- ② 四个数字 ---------- */
.user__stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  margin: 12px 0 0;
  padding: 10px 0 0;
  border-top: 1px dashed var(--line);
  list-style: none;
}

.stat__link {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}

.stat__num {
  font-size: 14px;
  font-weight: 700;
  color: var(--text);
  font-variant-numeric: tabular-nums;
}

.stat__label {
  font-size: 11px;
  color: var(--text-3);
}

.stat__link:hover .stat__num,
.stat__link:hover .stat__label {
  color: var(--brand);
}

/* ---------- ③ 优惠券横幅 ---------- */
.user__banner {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
  padding: 6px 8px;
  border-radius: var(--radius-sm);
  background: var(--brand-tint);
  color: var(--brand);
  transition: background 0.2s;
}

.user__banner:hover {
  background: #ffe4e0;
}

.user__banner-icon {
  flex: 0 0 auto;
  width: 14px;
  height: 14px;
}

.user__banner-text {
  flex: 1;
  min-width: 0;
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user__banner-arrow {
  flex: 0 0 auto;
  font-size: 13px;
  line-height: 1;
}

/* ---------- ④ 四个入口 ---------- */
.user__entries {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  margin: 12px 0 0;
  padding: 0;
  list-style: none;
}

.entry {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: var(--text-2);
  transition: color 0.2s;
}

.entry:hover {
  color: var(--brand);
}

.entry__icon {
  width: 18px;
  height: 18px;
  fill: currentColor;
}

/* 说明：四个图标的描边/填充样式写在各自 path 的 stroke/fill 属性上，
   这里只给「没有 fill 属性」的 path（购物车、闪电）一个继承用的 fill: currentColor。
   不要在这里按 nth-child 改 fill —— .entry 是每个 li 的唯一子元素，
   nth-child(1) 会命中全部四个图标，把实心的也改成描边。 */

.entry__label {
  font-size: 11px;
  white-space: nowrap;
}
</style>
