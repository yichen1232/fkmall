<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import { getCurrentSeckillSkus } from '@/api/seckill'
import type { SeckillSku, SeckillSkuInfo } from '@/types/seckill'

/**
 * 秒杀楼层（对应老页面 .section_second）
 *
 * 数据来源：
 *   GET /api/seckill/getCurrentSeckillSkus（fkmall-seckill 的老接口，本来就返回 JSON）
 *   返回 { data: [{ skuId, seckillPrice, seckillCount, endTime,
 *                   skuInfo: { skuTitle, skuDefaultImg, price } }] }
 *   取的是 Redis 里「当前时间所属场次」的商品，所以没预热过就是空的。
 *
 * 以前接口没数据时会回退到 mock/home.ts 的假商品（id 1001~1010），
 * 点进去全是「商品不存在/已下架」的页面——现在不再用假商品链接兜底：
 * 没数据就显示「当前时段暂无秒杀商品」，商品全部来自真实秒杀场次。
 *
 * 倒计时：优先用真实场次的 endTime；无数据时按「4 小时一场」算到下一个整场次。
 *
 * 交互：5 个商品一页，左右箭头 / 圆点切换。
 */
const PER_PAGE = 5
const SESSION_HOURS = 4

type SeckillSkuWithInfo = SeckillSku & { skuInfo: SeckillSkuInfo }

interface FloorGoods {
  skuId: string
  title: string
  image: string
  seckillPrice: number
  originPrice: number
  /** 进度条宽度（%） */
  barWidth: number
  /** 进度条上的文案 */
  caption: string
}

const page = ref(0)
const remaining = ref(0) // 毫秒
const deadline = ref(0) // 当前场次结束时间戳（ms）
const goods = ref<FloorGoods[]>([])
let timer: number | undefined

const pages = computed(() => Math.max(1, Math.ceil(goods.value.length / PER_PAGE)))

const current = computed(() => {
  const start = page.value * PER_PAGE
  return goods.value.slice(start, start + PER_PAGE)
})

/** 真实场次没给「已售」，这里只展示投放量 / 限购，不编造进度 */
function fromApi(list: SeckillSkuWithInfo[]): FloorGoods[] {
  return list.map((item) => ({
    skuId: String(item.skuId),
    title: item.skuInfo.skuTitle || item.skuInfo.skuName || `SKU ${item.skuId}`,
    image: item.skuInfo.skuDefaultImg,
    seckillPrice: item.seckillPrice,
    originPrice: item.skuInfo.price,
    barWidth: 100,
    caption: `本场 ${item.seckillCount} 件 · 限购 ${item.seckillLimit}`,
  }))
}

/** 距离下一个整场次（0/4/8/12/16/20 点）还有多久 */
function nextSessionAt(): number {
  const now = new Date()
  const nextHour = (Math.floor(now.getHours() / SESSION_HOURS) + 1) * SESSION_HOURS
  return new Date(now.getFullYear(), now.getMonth(), now.getDate(), nextHour, 0, 0, 0).getTime()
}

/** 每秒钟按 deadline 重算剩余时间，过点就换下一场 */
function tick() {
  if (!deadline.value || deadline.value <= Date.now()) {
    deadline.value = nextSessionAt()
  }
  remaining.value = Math.max(0, deadline.value - Date.now())
}

const clock = computed(() => {
  const totalSeconds = Math.floor(remaining.value / 1000)
  const pad = (n: number) => String(n).padStart(2, '0')
  return {
    hours: pad(Math.floor(totalSeconds / 3600)),
    minutes: pad(Math.floor((totalSeconds % 3600) / 60)),
    seconds: pad(totalSeconds % 60),
  }
})

function goPage(target: number) {
  page.value = (target + pages.value) % pages.value
}

async function load() {
  try {
    const list = (await getCurrentSeckillSkus()).filter(
      (item): item is SeckillSkuWithInfo => item.skuInfo !== null,
    )
    if (list.length) {
      goods.value = fromApi(list)
      page.value = 0
      const ends = list.map((item) => item.endTime).filter((t) => t > 0)
      deadline.value = ends.length ? Math.min(...ends) : 0
      tick()
      return
    }
  } catch {
    // 秒杀服务没起 / 代理没通：下面显示空态，不再用假商品链接兜底
  }
  goods.value = []
  deadline.value = 0
  tick()
}

onMounted(() => {
  load()
  timer = window.setInterval(tick, 1000)
})

onBeforeUnmount(() => {
  if (timer !== undefined) window.clearInterval(timer)
})
</script>

<template>
  <section class="seckill container card">
    <header class="seckill__head">
      <div class="seckill__brand">
        <h2 class="seckill__title">方块秒杀</h2>
        <span class="seckill__slogan">限时低价 · 手慢无</span>
      </div>

      <div class="seckill__clock">
        <span class="seckill__clock-label">距本场结束</span>
        <b class="seckill__num">{{ clock.hours }}</b>
        <i>:</i>
        <b class="seckill__num">{{ clock.minutes }}</b>
        <i>:</i>
        <b class="seckill__num seckill__num--sec">{{ clock.seconds }}</b>
      </div>

      <RouterLink to="/seckill" class="seckill__more">查看更多 ›</RouterLink>
    </header>

    <div class="seckill__body">
      <template v-if="goods.length">
        <button
          v-if="pages > 1"
          type="button"
          class="seckill__arrow seckill__arrow--prev"
          aria-label="上一页"
          @click="goPage(page - 1)"
        >
          ‹
        </button>

        <ul class="seckill__list">
          <li v-for="item in current" :key="item.skuId" class="goods">
            <RouterLink :to="`/${item.skuId}.html`" class="goods__link">
              <img :src="item.image" :alt="item.title" class="goods__img" loading="lazy" />
              <p class="goods__title ellipsis-2">{{ item.title }}</p>
              <p class="goods__price">
                <span class="price">¥{{ item.seckillPrice }}</span>
                <s class="price-origin">¥{{ item.originPrice }}</s>
              </p>
              <div class="goods__progress">
                <span class="goods__bar" :style="{ width: `${item.barWidth}%` }"></span>
                <span class="goods__sold">{{ item.caption }}</span>
              </div>
            </RouterLink>
          </li>
        </ul>

        <button
          v-if="pages > 1"
          type="button"
          class="seckill__arrow seckill__arrow--next"
          aria-label="下一页"
          @click="goPage(page + 1)"
        >
          ›
        </button>
      </template>

      <div v-else class="seckill__empty">
        <p>当前时段暂无秒杀商品</p>
        <RouterLink to="/seckill" class="seckill__empty-link">去秒杀频道看看其他场次 ›</RouterLink>
      </div>

      <!-- 右侧两个小广告（和老页面 .section_second_list_right 对应） -->
      <div class="seckill__side">
        <RouterLink to="/list.html?tag=brand" class="seckill__banner">
          <img src="/img/home/side-01.jpg" alt="品牌秒杀" loading="lazy" />
        </RouterLink>
        <RouterLink to="/list.html?tag=flash" class="seckill__banner">
          <img src="/img/home/side-02.png" alt="闪购专场" loading="lazy" />
        </RouterLink>
        <div v-if="pages > 1" class="seckill__dots">
          <button
            v-for="i in pages"
            :key="i"
            type="button"
            class="seckill__dot"
            :class="{ 'is-active': i - 1 === page }"
            :aria-label="`第 ${i} 页`"
            @click="goPage(i - 1)"
          ></button>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.seckill {
  margin-top: 20px;
  padding: 0 16px 16px;
}

/* ---------- 头部 ---------- */
.seckill__head {
  display: flex;
  align-items: center;
  gap: 20px;
  height: 62px;
  border-bottom: 1px solid var(--line);
}

.seckill__brand {
  display: flex;
  align-items: baseline;
  gap: 12px;
}

.seckill__title {
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 1px;
  background: linear-gradient(90deg, #f0453c, var(--brand));
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.seckill__slogan {
  font-size: 13px;
  color: var(--text-3);
}

/* 当前时段没有秒杀场次时的空态 */
.seckill__empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 132px;
  padding: 16px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  color: var(--text-2);
  font-size: 13px;
}

.seckill__empty-link {
  color: var(--brand);
  font-size: 13px;
}

.seckill__clock {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: auto;
  font-size: 13px;
  color: var(--text-2);
}

.seckill__clock-label {
  margin-right: 6px;
}

.seckill__num {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: var(--radius-sm);
  background: #2b2b2e;
  color: #fff;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}

.seckill__num--sec {
  background: var(--brand);
}

.seckill__clock i {
  color: var(--text-3);
  font-style: normal;
}

.seckill__more {
  font-size: 13px;
  color: var(--text-3);
}

.seckill__more:hover {
  color: var(--brand);
}

/* ---------- 主体 ---------- */
.seckill__body {
  position: relative;
  display: flex;
  gap: 12px;
  padding-top: 16px;
}

.seckill__list {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.goods__link {
  display: block;
  padding: 10px;
  border-radius: var(--radius);
  transition: background 0.2s, box-shadow 0.2s, transform 0.2s;
}

.goods__link:hover {
  background: var(--white);
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.goods__img {
  width: 100%;
  aspect-ratio: 1 / 1;
  object-fit: contain;
  background: var(--bg-soft);
  border-radius: var(--radius-sm);
}

.goods__title {
  margin-top: 8px;
  min-height: 36px;
  font-size: 13px;
  line-height: 18px;
  color: var(--text-2);
}

.goods__link:hover .goods__title {
  color: var(--brand);
}

.goods__price {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-top: 6px;
  font-size: 16px;
}

.goods__price .price-origin {
  font-size: 12px;
}

.goods__progress {
  position: relative;
  height: 14px;
  margin-top: 8px;
  border-radius: 7px;
  background: var(--brand-tint);
  overflow: hidden;
}

.goods__bar {
  position: absolute;
  inset: 0 auto 0 0;
  background: linear-gradient(90deg, #ff9a93, var(--brand));
  transition: width 0.4s;
}

.goods__sold {
  position: relative;
  display: block;
  padding-left: 8px;
  font-size: 10px;
  line-height: 14px;
  color: #fff;
  white-space: nowrap;
}

/* 箭头 */
.seckill__arrow {
  position: absolute;
  top: 50%;
  z-index: 2;
  width: 28px;
  height: 42px;
  margin-top: -21px;
  border-radius: var(--radius-sm);
  background: rgba(31, 35, 41, 0.35);
  color: #fff;
  font-size: 22px;
  line-height: 1;
  opacity: 0;
  transition: opacity 0.2s;
}

.seckill__body:hover .seckill__arrow {
  opacity: 1;
}

.seckill__arrow--prev {
  left: -4px;
}

.seckill__arrow--next {
  right: 196px;
}

/* 右侧广告 */
.seckill__side {
  display: flex;
  flex-direction: column;
  gap: 4px;
  flex: 0 0 180px;
}

.seckill__banner {
  display: block;
  height: 112px;
  border-radius: var(--radius-sm);
  overflow: hidden;
  background: var(--bg-soft);
}

.seckill__banner img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.4s;
}

.seckill__banner:hover img {
  transform: scale(1.05);
}

.seckill__dots {
  display: flex;
  justify-content: center;
  gap: 6px;
  margin-top: 4px;
}

.seckill__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--line-strong);
}

.seckill__dot.is-active {
  width: 16px;
  border-radius: 3px;
  background: var(--brand);
}
</style>
