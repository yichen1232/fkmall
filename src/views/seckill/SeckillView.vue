<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchSeckillSessions, seckillKill, warmSeckillCache } from '@/api/seckill'
import { useCategoryStore } from '@/stores/category'
import { useUserStore } from '@/stores/user'
import type { SeckillSessionGroup, SeckillSku } from '@/types/seckill'

/**
 * 秒杀页（版式对齐京东：场次 tab 条 + 分类胶囊 + 商品格）
 *
 * 数据链路：
 *   场次 GET /api/seckill/seckill/web/sessions?days=2
 *     -> WebSeckillController.sessions -> SeckillServiceImpl.listSessionGroups
 *     -> 读 Redis 的 seckill:session:<start>_<end>（场次）+ seckill:sku:（商品 hash）
 *     -> 返回 [{ sessionId, startTime, endTime, label:"20:00", state, skus:[...] }]
 *     没预热过 Redis 时这里是空数组 —— 页面显示"手动预热"，不再是之前那种"当前没有场次"的死胡同。
 *
 *   抢购 POST /api/seckill/seckill/web/kill?killId=<场次id>_<skuId>&key=<randomCode>
 *     -> 后端校验场次/随机码/限购/一人一单/信号量扣减，发 MQ 削峰，返回 orderSn
 *
 * 时间以服务端为准：接口返回的 serverTime 算出 clockOffset，
 * 页面所有倒计时都用 `now = Date.now() + clockOffset`，避免用户改系统时间就能提前抢。
 */
const router = useRouter()
const user = useUserStore()
const categoryStore = useCategoryStore()

const loading = ref(true)
const error = ref('')
const sessions = ref<SeckillSessionGroup[]>([])
/** 当前选中的场次，key = sessionId_startTime（同一场次不同天是两个 tab） */
const activeKey = ref('')
/** 当前选中的分类胶囊，'' = 推荐（全部） */
const activeChip = ref('')

const killingSkuId = ref<number | null>(null)
const notice = ref('')
let noticeTimer: number | undefined

/** 服务端时间 - 本地时间（毫秒），可以为负 */
const clockOffset = ref(0)
const now = ref(Date.now())
let timer: number | undefined

/* ---------------- 场次与状态 ---------------- */

function keyOf(session: SeckillSessionGroup): string {
  return `${session.sessionId}_${session.startTime}`
}

/**
 * 用校正后的时间实时算状态。
 * 不直接用后端给的 state：用户停在页面上时，场次会从"即将开抢"自然变成"进行中"，
 * 到点要能立刻抢，不能等他手动刷新。
 */
function stateOf(session: SeckillSessionGroup): 'RUNNING' | 'UPCOMING' | 'ENDED' {
  if (now.value < session.startTime) return 'UPCOMING'
  if (now.value >= session.endTime) return 'ENDED'
  return 'RUNNING'
}

const activeSession = computed(
  () => sessions.value.find((session) => keyOf(session) === activeKey.value) ?? null,
)

const activeState = computed(() => (activeSession.value ? stateOf(activeSession.value) : 'ENDED'))

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

/** tab 上的倒计时：进行中算到结束，即将开抢算到开始，已结束不显示 */
/** 把倒计时拆成 时/分/秒：京东那排 tab 是三个独立色块，中间夹冒号 */
function countdownParts(
  session: SeckillSessionGroup,
): { hours: string; minutes: string; seconds: string } | null {
  const state = stateOf(session)
  if (state === 'ENDED') return null

  const target = state === 'UPCOMING' ? session.startTime : session.endTime
  if (!target) return null

  const total = Math.floor(Math.max(0, target - now.value) / 1000)
  return {
    hours: pad(Math.floor(total / 3600)),
    minutes: pad(Math.floor((total % 3600) / 60)),
    seconds: pad(total % 60),
  }
}

/**
 * 每个场次一份倒计时。
 * 依赖 now，所以每秒 tick 会让它失效 -> tab 上的数字跟着走，不用手动刷新。
 */
const countdowns = computed(() => {
  const map: Record<string, { hours: string; minutes: string; seconds: string }> = {}

  for (const session of sessions.value) {
    const parts = countdownParts(session)
    if (parts) map[keyOf(session)] = parts
  }

  return map
})

/** 标题条右侧的整串倒计时（"00:58:31"） */
const activeCountdown = computed(() => {
  const session = activeSession.value
  if (!session) return ''

  const parts = countdowns.value[keyOf(session)]
  return parts ? `${parts.hours}:${parts.minutes}:${parts.seconds}` : ''
})

/** tab 上的时间文案：进行中写"16点场"（京东那种写法），没开始/已结束写 "18:00" */
function sessionTitle(session: SeckillSessionGroup): string {
  if (stateOf(session) !== 'RUNNING') return session.label

  const hour = new Date(session.startTime).getHours()
  return `${hour}点场`
}

/** "20:00 - 21:00" */
const activeRange = computed(() => {
  const session = activeSession.value
  if (!session) return ''

  const format = (ts: number) => {
    const date = new Date(ts)
    return `${pad(date.getHours())}:${pad(date.getMinutes())}`
  }

  return `${format(session.startTime)} - ${format(session.endTime)}`
})

/* ---------------- 分类胶囊 ---------------- */

/**
 * catalogId -> 三级分类名。
 * 秒杀商品里只带 catalogId（SkuInfoVo 的字段），分类名从前端已有的分类树缓存里取
 * （stores/category 全站只请求一次，这里复用，不额外打接口）。
 */
const catalogNameMap = computed<Record<string, string>>(() => {
  const map: Record<string, string> = {}

  for (const level2List of Object.values(categoryStore.catalog)) {
    for (const level2 of level2List) {
      for (const level3 of level2.catalog3List ?? []) {
        map[String(level3.id)] = level3.name
      }
    }
  }

  return map
})

function catalogNameOf(sku: SeckillSku): string {
  const catalogId = sku.skuInfo?.catalogId
  if (catalogId === undefined || catalogId === null) return ''

  return catalogNameMap.value[String(catalogId)] ?? ''
}

/** 分类胶囊：按当前场次商品实际出现的分类聚合（出现多的排前面），对应图3 那一排 */
const chips = computed(() => {
  const session = activeSession.value
  if (!session) return []

  const counter = new Map<string, number>()
  for (const sku of session.skus) {
    const name = catalogNameOf(sku)
    if (!name) continue
    counter.set(name, (counter.get(name) ?? 0) + 1)
  }

  return [...counter.entries()]
    .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]))
    .slice(0, 12)
    .map(([name]) => name)
})

const visibleSkus = computed(() => {
  const session = activeSession.value
  if (!session) return []
  if (!activeChip.value) return session.skus

  return session.skus.filter((sku) => catalogNameOf(sku) === activeChip.value)
})

/* ---------------- 交互 ---------------- */

function toast(text: string) {
  notice.value = text
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, 3000)
}

function imgOf(item: SeckillSku): string {
  return item.skuInfo?.skuDefaultImg ?? ''
}

function titleOf(item: SeckillSku): string {
  return item.skuInfo?.skuTitle || item.skuInfo?.skuName || `SKU ${item.skuId}`
}

function originPriceOf(item: SeckillSku): number | null {
  const price = item.skuInfo?.price
  return price === undefined || price === null ? null : Number(price)
}

function selectSession(session: SeckillSessionGroup) {
  activeKey.value = keyOf(session)
  activeChip.value = ''
}

async function load() {
  loading.value = true
  error.value = ''

  try {
    const result = await fetchSeckillSessions(2)
    sessions.value = result.sessions

    // 校正时钟：之后所有倒计时都用 now = Date.now() + clockOffset
    clockOffset.value = result.serverTime - Date.now()
    now.value = Date.now() + clockOffset.value

    // 默认选中：进行中的第一场 > 即将开始的第一场 > 第一场
    const running = sessions.value.find((session) => stateOf(session) === 'RUNNING')
    const upcoming = sessions.value.find((session) => stateOf(session) === 'UPCOMING')
    const preferred = running ?? upcoming ?? sessions.value[0]

    if (preferred && !sessions.value.some((session) => keyOf(session) === activeKey.value)) {
      activeKey.value = keyOf(preferred)
      activeChip.value = ''
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : '加载失败'
  } finally {
    loading.value = false
  }
}

/** 抢购：killId = 场次id_skuId，key = 随机码（都由场次接口给出） */
async function kill(item: SeckillSku) {
  if (killingSkuId.value !== null) return

  if (activeState.value !== 'RUNNING') {
    toast(activeState.value === 'UPCOMING' ? '本场还没开始' : '本场已结束')
    return
  }

  if (!user.isLogin) {
    router.push({ path: '/login.html', query: { redirect: '/seckill' } })
    return
  }

  killingSkuId.value = item.skuId
  try {
    const orderSn = await seckillKill(
      `${item.promotionSessionId}_${item.skuId}`,
      item.randomCode,
      1,
    )
    // 异步建单，拿到 orderSn 就交给结果页
    if (orderSn) {
      router.push({ path: '/seckillSuccess.html', query: { orderSn } })
      return
    }
    toast('抢购成功，但没拿到订单号，去「我的订单」看一下')
  } catch (e) {
    toast(e instanceof Error ? e.message : '抢购失败')
  } finally {
    killingSkuId.value = null
  }
}

async function warm() {
  try {
    await warmSeckillCache()
    await load()
    toast('已触发预热')
  } catch (e) {
    toast(e instanceof Error ? e.message : '预热失败')
  }
}

watch(activeKey, () => {
  activeChip.value = ''
})

onMounted(() => {
  load()
  // 分类名只用来做胶囊文案，失败了不影响秒杀功能
  categoryStore.load().catch(() => undefined)
  timer = window.setInterval(() => {
    now.value = Date.now() + clockOffset.value
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer !== undefined) window.clearInterval(timer)
  if (noticeTimer !== undefined) window.clearTimeout(noticeTimer)
})
</script>

<template>
  <div class="seckill container">
    <!-- 标题条：左侧标题 + 右侧本场倒计时 -->
    <header class="head card">
      <div class="head__left">
        <h1 class="head__title">方块秒杀</h1>
        <span class="head__slogan">限时秒杀 · 不止 5 折</span>
        <span v-if="activeSession" class="head__range">
          本场 {{ activeRange }} · 共 {{ activeSession.skus.length }} 件
        </span>
      </div>

      <div class="head__right">
        <span v-if="activeCountdown" class="head__clock">
          {{ activeState === 'RUNNING' ? '距本场结束' : '距本场开抢' }}
          <b>{{ activeCountdown }}</b>
        </span>
        <button type="button" class="head__refresh" @click="load()">刷新</button>
      </div>
    </header>

    <!-- 场次 tab + 分类胶囊 -->
    <div v-if="sessions.length > 0" class="sessions card">
      <div class="sessions__scroll">
        <button
          v-for="session in sessions"
          :key="keyOf(session)"
          type="button"
          class="session"
          :class="[
            `session--${stateOf(session).toLowerCase()}`,
            { 'is-active': keyOf(session) === activeKey },
          ]"
          @click="selectSession(session)"
        >
          <!-- 进行中：16点场 + 三个红块倒计时（仿京东） -->
          <template v-if="stateOf(session) === 'RUNNING'">
            <span class="session__title">{{ sessionTitle(session) }}</span>
            <span class="session__countdown">
              <span class="session__num">{{ countdowns[keyOf(session)]?.hours }}</span>
              <span class="session__colon">:</span>
              <span class="session__num">{{ countdowns[keyOf(session)]?.minutes }}</span>
              <span class="session__colon">:</span>
              <span class="session__num">{{ countdowns[keyOf(session)]?.seconds }}</span>
            </span>
          </template>

          <!-- 未开始 / 已结束：上面时辰，下面状态 -->
          <template v-else>
            <span class="session__title">{{ sessionTitle(session) }}</span>
            <span class="session__hint">
              {{ stateOf(session) === 'UPCOMING' ? '即将开抢' : '已结束' }}
            </span>
          </template>
        </button>
      </div>

      <div v-if="chips.length > 0" class="chips">
        <button
          type="button"
          class="chip"
          :class="{ 'is-active': activeChip === '' }"
          @click="activeChip = ''"
        >
          推荐
        </button>
        <button
          v-for="name in chips"
          :key="name"
          type="button"
          class="chip"
          :class="{ 'is-active': activeChip === name }"
          @click="activeChip = name"
        >
          {{ name }}
        </button>
      </div>
    </div>

    <!-- 状态区 -->
    <div v-if="loading" class="panel card">
      <p>正在加载秒杀场次…</p>
    </div>

    <div v-else-if="error" class="panel card">
      <p class="panel__title">加载失败</p>
      <p class="panel__text">{{ error }}</p>
      <button type="button" class="btn-brand" @click="load()">重试</button>
    </div>

    <!-- 一场都没有：通常是 Redis 没预热（开发环境常态） -->
    <div v-else-if="sessions.length === 0" class="panel card">
      <p class="panel__title">当前没有秒杀场次</p>
      <p class="panel__text">
        秒杀数据平时由 XXL-Job 定时写进 Redis；开发时可以手动触发一次预热再看。<br />
        预热完成后，这里会按照「今天剩余场次 + 明天」列出上图那样的场次 tab。
      </p>
      <button type="button" class="btn-brand" @click="warm()">手动预热</button>
    </div>

    <!-- 商品格 -->
    <template v-else>
      <div v-if="visibleSkus.length === 0" class="panel card">
        <p class="panel__text">该分类下本场暂无商品，换个分类看看。</p>
      </div>

      <ul v-else class="grid">
        <li
          v-for="item in visibleSkus"
          :key="`${item.promotionSessionId}_${item.skuId}`"
          class="cell card"
        >
          <RouterLink :to="`/${item.skuId}.html`" class="cell__thumb">
            <img :src="imgOf(item)" :alt="titleOf(item)" loading="lazy" />
            <span v-if="activeState === 'UPCOMING'" class="cell__mask">即将开抢</span>
          </RouterLink>

          <p class="cell__title ellipsis-2">{{ titleOf(item) }}</p>

          <p class="cell__price">
            <span class="cell__yen">¥</span>{{ Number(item.seckillPrice).toFixed(2) }}
            <s v-if="originPriceOf(item)" class="cell__origin">
              ¥{{ Number(originPriceOf(item)).toFixed(2) }}
            </s>
          </p>

          <p class="cell__meta">
            <span>限量 {{ item.seckillCount }} 件</span>
            <span>限购 {{ item.seckillLimit }} 件</span>
          </p>

          <button
            type="button"
            class="cell__btn"
            :class="{ 'cell__btn--ghost': activeState !== 'RUNNING' }"
            :disabled="activeState !== 'RUNNING' || killingSkuId !== null"
            @click="kill(item)"
          >
            <template v-if="activeState === 'RUNNING'">
              {{ killingSkuId === item.skuId ? '抢购中…' : '立即抢购' }}
            </template>
            <template v-else-if="activeState === 'UPCOMING'">即将开抢</template>
            <template v-else>已结束</template>
          </button>
        </li>
      </ul>
    </template>

    <Transition name="toast">
      <div v-if="notice" class="toast">{{ notice }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.seckill {
  padding-top: 12px;
  padding-bottom: 36px;
}

/* ---------- 标题条 ---------- */
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
}

.head__left {
  display: flex;
  align-items: baseline;
  gap: 12px;
  min-width: 0;
  flex-wrap: wrap;
}

.head__title {
  font-size: 20px;
  font-weight: 700;
  color: var(--brand);
}

.head__slogan {
  font-size: 13px;
  color: var(--text-3);
}

.head__range {
  font-size: 12px;
  color: var(--text-3);
}

.head__right {
  display: flex;
  align-items: center;
  gap: 14px;
  flex: 0 0 auto;
}

.head__clock {
  font-size: 13px;
  color: var(--text-2);
}

.head__clock b {
  display: inline-block;
  margin-left: 6px;
  padding: 2px 10px;
  border-radius: var(--radius-sm);
  background: #2b2b2e;
  color: #fff;
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.head__refresh {
  font-size: 12px;
  color: var(--text-3);
  transition: color 0.2s;
}

.head__refresh:hover {
  color: var(--brand);
}

/* ---------- 场次 tab（仿京东：进行中"16点场" + 三个红块倒计时；未开始 时辰 / 即将开抢） ---------- */
.sessions {
  margin-top: 12px;
  /* tab 条要铺满卡片宽度，所以卡片本身不留内边距，内边距交给内部元素 */
  overflow: hidden;
}

.sessions__scroll {
  display: flex;
  align-items: stretch;
  overflow-x: auto;
  border-bottom: 1px solid var(--line);
  scrollbar-width: thin;
}

.session {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  /* 未开始的场次均分剩余宽度；进行中的由内容撑开（京东那条就是这个效果） */
  flex: 1 1 0;
  min-width: 132px;
  padding: 16px 12px;
  /* 竖分隔线：除第一个外每格左边一条 */
  border-left: 1px solid var(--line);
  color: var(--text);
  white-space: nowrap;
  transition: background 0.2s, color 0.2s;
}

.session:first-child {
  border-left: 0;
}

/* 进行中：一行排布（时间 + 倒计时），浅红底 */
.session--running {
  flex: 0 0 auto;
  gap: 10px;
  background: var(--brand-tint);
}

/* 未开始 / 已结束：上下两行 */
.session--upcoming,
.session--ended {
  flex-direction: column;
  gap: 5px;
}

.session--ended {
  opacity: 0.5;
}

.session__title {
  font-size: 18px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.session--running .session__title {
  color: var(--brand);
  font-weight: 700;
}

.session__hint {
  font-size: 12px;
  color: var(--text-3);
}

.session--upcoming:hover {
  background: var(--bg-soft);
}

.session--upcoming:hover .session__hint {
  color: var(--brand);
}

/* 倒计时：三个红底白字方块，中间夹冒号 */
.session__countdown {
  display: flex;
  align-items: center;
  gap: 2px;
}

.session__num {
  min-width: 26px;
  padding: 2px 4px;
  border-radius: 3px;
  background: var(--brand);
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  font-variant-numeric: tabular-nums;
}

.session__colon {
  color: var(--brand);
  font-size: 13px;
  font-weight: 700;
}

/* 当前正在看的那一场：底部一条红线 */
.session.is-active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  background: var(--brand);
}

.session.is-active .session__title {
  color: var(--brand);
}

/* ---------- 分类胶囊 ---------- */
.chips {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  /* tab 条现在铺满宽度，左右内边距挪到这里 */
  padding: 14px 20px;
}

.chip {
  padding: 5px 14px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--text);
  background: var(--white);
  transition: color 0.2s, border-color 0.2s;
}

.chip:hover {
  color: var(--brand);
  border-color: var(--brand);
}

.chip.is-active {
  border-color: var(--brand);
  color: var(--brand);
  font-weight: 600;
}

/* ---------- 商品格 ---------- */
.grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-top: 12px;
}

.cell {
  padding: 14px;
  transition: box-shadow 0.2s, transform 0.2s;
}

.cell:hover {
  box-shadow: var(--shadow-md);
  transform: translateY(-2px);
}

.cell__thumb {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 180px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  overflow: hidden;
}

.cell__thumb img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

/* 未开场：图片上盖一层"即将开抢" */
.cell__mask {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  padding: 4px 0;
  background: rgba(31, 35, 41, 0.72);
  color: #fff;
  font-size: 12px;
  text-align: center;
}

.cell__title {
  margin-top: 10px;
  min-height: 40px;
  font-size: 13px;
  line-height: 20px;
  color: var(--text-2);
}

.cell__thumb:hover + .cell__title {
  color: var(--brand);
}

.cell__price {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-top: 6px;
  font-size: 20px;
  font-weight: 700;
  color: var(--brand);
}

.cell__yen {
  font-size: 13px;
}

.cell__origin {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-3);
}

.cell__meta {
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 11px;
  color: var(--text-3);
}

.cell__btn {
  width: 100%;
  height: 36px;
  margin-top: 12px;
  border-radius: var(--radius-sm);
  background: var(--brand);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  transition: background 0.2s;
}

.cell__btn:hover:not(:disabled) {
  background: var(--brand-dark);
}

.cell__btn:disabled {
  cursor: not-allowed;
  opacity: 0.6;
}

/* 未开场/已结束的按钮：灰色，不抢眼 */
.cell__btn--ghost {
  background: var(--bg-soft);
  color: var(--text-2);
}

/* ---------- 状态块 ---------- */
.panel {
  margin-top: 12px;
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

/* ---------- 轻提示 ---------- */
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
