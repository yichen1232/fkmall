<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { fetchHotWords, fetchSuggest } from '@/api/search'
import SearchSuggest from '@/components/home/SearchSuggest.vue'
import { useCartStore } from '@/stores/cart'
import { clearHistory, pushHistory, readHistory } from '@/utils/searchHistory'

/**
 * 头部：logo + 定位城市 + 搜索 + 购物车
 * 对应老页面的 .header_head（logo/地址/登录）+ .header_form（搜索框）+ .header_gw（购物车）
 *
 * 搜索框的三种形态（仿京东）：
 *   ① 聚焦且没输入   -> 面板显示「最近搜索」（有历史）/「热门搜索」（没历史）
 *   ② 输入 >= 1 个字 -> 面板显示下拉联想（GET /search/web/suggest）
 *   ③ 回车 / 点选    -> 跳 /list.html?keyword=xxx，并把该词写进最近搜索
 * 没聚焦时，搜索框下面那一排显示最近搜索（没历史则显示热词），也就是图1 的效果。
 */
const router = useRouter()
const cartStore = useCartStore()

/** 热词兜底：后端没起 / 词库还空时，首页那排词不能凭空消失 */
const FALLBACK_HOT_WORDS = ['纸尿裤', '华为手机', '洗衣液', '红酒', '游戏本', '电动牙刷']
/** 联想防抖（毫秒） */
const SUGGEST_DEBOUNCE = 300
/** 搜索框下面那排最多显示几个（图1 是 6 个） */
const INLINE_LIMIT = 6

const keyword = ref('')
const city = ref('北京')
const cityOpen = ref(false)

/** 整个搜索区的 DOM，用来做"点外部关闭" */
const searchRef = ref<HTMLElement | null>(null)
/** 下拉面板是否展开 */
const panelOpen = ref(false)
/** 键盘/鼠标选中的下标，-1 = 没选中 */
const activeIndex = ref(-1)
/** 最近搜索（localStorage，不落库） */
const history = ref<string[]>([])
/** 热词（接口优先，失败用 FALLBACK_HOT_WORDS） */
const hotWords = ref<string[]>([...FALLBACK_HOT_WORDS])
/** 联想候选 */
const suggestList = ref<string[]>([])

/** 中文输入法组字中：这段时间不发联想请求（拼音 "shou" 不该被当成关键词） */
let composing = false
/** 防抖定时器 */
let debounceTimer: ReturnType<typeof setTimeout> | null = null
/** 请求序号：只认最后一次的结果，避免慢请求后到覆盖新结果 */
let suggestSeq = 0

/**
 * 定位城市候选（4 列网格，浮层可滚动）
 *
 * 这里只放「常用城市」，不是全国省市区三级数据：
 *   首页定位目前只影响顶部展示，不参与搜索/运费计算，没必要拉 3000+ 行政区。
 *   真要做省市区三级联动（收货地址那种），用 `tools/region/gen-china-area.mjs`
 *   生成 china-area.json 再接，不要把全量数据硬编码在这里。
 *
 * 顺序：直辖市/一线 → 新一线 → 其余省会 → 计划单列市/强二线
 */
const cities = [
  // 直辖市 / 一线
  '北京', '上海', '广州', '深圳',
  // 新一线
  '杭州', '成都', '武汉', '西安',
  '南京', '重庆', '苏州', '天津',
  '长沙', '郑州', '青岛', '合肥',
  // 省会
  '济南', '福州', '昆明', '哈尔滨',
  '长春', '石家庄', '南昌', '贵阳',
  '太原', '南宁', '兰州', '海口',
  '乌鲁木齐', '呼和浩特', '西宁', '银川',
  '拉萨',
  // 计划单列市 / 强二线
  '沈阳', '大连', '宁波', '厦门',
  '无锡', '东莞', '佛山',
]

/* ---------------- 面板内容 ---------------- */

const hasKeyword = computed(() => keyword.value.trim() !== '')

const panelTitle = computed(() => {
  if (hasKeyword.value) return '搜索联想'
  return history.value.length > 0 ? '最近搜索' : '热门搜索'
})

const panelItems = computed(() => {
  if (hasKeyword.value) return suggestList.value
  return history.value.length > 0 ? history.value : hotWords.value
})

const panelVisible = computed(() => panelOpen.value && panelItems.value.length > 0)

/** 搜索框下面那一排：有历史显示最近搜索，没有则显示热词（图1） */
const inlineWords = computed(() => {
  const source = history.value.length > 0 ? history.value : hotWords.value
  return source.slice(0, INLINE_LIMIT)
})

/* ---------------- 交互 ---------------- */

function search(word?: string) {
  const value = (word ?? keyword.value).trim()

  // 先关面板，再改 keyword：改 keyword 会触发 watch，但 watch 里不再打开面板，
  // 所以点选/回车之后不会出现"面板又自己弹回来"的闪动（靠 @input 才重新打开）
  closePanel()
  if (word) keyword.value = value
  if (value) history.value = pushHistory(value)

  router.push(value ? { path: '/list.html', query: { keyword: value } } : { path: '/list.html' })
}

function onSubmit() {
  // 键盘上下选中的那一项，优先于"把输入框里的字直接搜出去"
  const picked = panelItems.value[activeIndex.value]
  if (activeIndex.value >= 0 && picked) {
    search(picked)
    return
  }
  search()
}

function pickSuggest(word: string) {
  search(word)
}

function clearSearchHistory() {
  clearHistory()
  history.value = []
}

function closePanel() {
  panelOpen.value = false
  activeIndex.value = -1
}

function onFocus() {
  panelOpen.value = true
  activeIndex.value = -1
}

/** 只有「真实敲键盘」才重新打开面板：程序里改 keyword（点选联想词）不该把面板弹回来 */
function onInput() {
  panelOpen.value = true
  activeIndex.value = -1
}

function onBlur(event: FocusEvent) {
  // 焦点仍在搜索区里（比如 Tab 到联想项上）就不关；点到外面由 document click 兜底
  const root = searchRef.value
  const next = event.relatedTarget
  if (root && next instanceof Node && root.contains(next)) return

  closePanel()
}

function onKeydown(event: KeyboardEvent) {
  const items = panelItems.value

  if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (!panelOpen.value) {
      panelOpen.value = true
      return
    }
    if (items.length === 0) return
    activeIndex.value = (activeIndex.value + 1) % items.length
    return
  }

  if (event.key === 'ArrowUp') {
    event.preventDefault()
    if (items.length === 0) return
    activeIndex.value = activeIndex.value <= 0 ? items.length - 1 : activeIndex.value - 1
    return
  }

  if (event.key === 'Escape') {
    closePanel()
  }
}

function onCompositionStart() {
  composing = true
}

function onCompositionEnd() {
  composing = false
  // 组字结束补一次：Vue 的 v-model 在 composition 期间不更新，watch 不一定会再触发
  scheduleSuggest()
}

/* ---------------- 联想请求 ---------------- */

function scheduleSuggest() {
  if (debounceTimer) clearTimeout(debounceTimer)

  const word = keyword.value.trim()
  if (!word) {
    suggestList.value = []
    return
  }
  if (composing) return
  // 面板已经关掉（Esc / 点外部）就不用再查了，省一次请求
  if (!panelOpen.value) return

  debounceTimer = setTimeout(() => {
    requestSuggest(word)
  }, SUGGEST_DEBOUNCE)
}

function requestSuggest(word: string) {
  const seq = ++suggestSeq

  fetchSuggest(word).then((list) => {
    // 慢请求后到时丢掉：只认最后一次请求的结果
    if (seq !== suggestSeq) return
    suggestList.value = list
    activeIndex.value = -1
  })
}

watch(keyword, () => {
  activeIndex.value = -1
  scheduleSuggest()
})

/* ---------------- 点外部关闭 ---------------- */

function onDocumentClick(event: MouseEvent) {
  const root = searchRef.value
  if (root && event.target instanceof Node && root.contains(event.target)) return

  closePanel()
}

onMounted(() => {
  history.value = readHistory()
  document.addEventListener('click', onDocumentClick)

  fetchHotWords(INLINE_LIMIT).then((list) => {
    if (list.length > 0) hotWords.value = list
  })
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  if (debounceTimer) clearTimeout(debounceTimer)
})

function pickCity(item: string) {
  city.value = item
  cityOpen.value = false
}
</script>

<template>
  <header class="header">
    <div class="container header__inner">
      <!-- logo：不依赖图片，纯 CSS 拼的，后面想换图只改这里 -->
      <RouterLink to="/" class="logo">
        <span class="logo__mark">方块</span>
        <span class="logo__text">
          方块商城
          <small>FKMALL</small>
        </span>
      </RouterLink>

      <!-- 城市 -->
      <div class="city" @mouseenter="cityOpen = true" @mouseleave="cityOpen = false">
        <button class="city__trigger" type="button">
          <svg class="city__icon" viewBox="0 0 16 16" aria-hidden="true">
            <path
              d="M8 1.5c-2.5 0-4.5 2-4.5 4.5 0 3.4 4.5 8.5 4.5 8.5s4.5-5.1 4.5-8.5c0-2.5-2-4.5-4.5-4.5zm0 6.2a1.7 1.7 0 1 1 0-3.4 1.7 1.7 0 0 1 0 3.4z"
            />
          </svg>
          {{ city }}
          <span class="city__caret">▾</span>
        </button>

        <ul v-show="cityOpen" class="city__panel">
          <li v-for="item in cities" :key="item">
            <button
              type="button"
              class="city__item"
              :class="{ 'is-active': item === city }"
              @click="pickCity(item)"
            >
              {{ item }}
            </button>
          </li>
        </ul>
      </div>

      <!-- 搜索 -->
      <div ref="searchRef" class="search">
        <form class="search__form" @submit.prevent="onSubmit">
          <input
            v-model="keyword"
            class="search__input"
            type="text"
            placeholder="搜索商品，例如：纸尿裤"
            aria-label="搜索商品"
            autocomplete="off"
            @focus="onFocus"
            @blur="onBlur"
            @input="onInput"
            @keydown="onKeydown"
            @compositionstart="onCompositionStart"
            @compositionend="onCompositionEnd"
          />
          <button class="search__btn" type="submit">搜索</button>
        </form>

        <!-- 下拉：输入中是联想，没输入是最近搜索/热门搜索 -->
        <SearchSuggest
          v-if="panelVisible"
          :items="panelItems"
          :keyword="hasKeyword ? keyword : ''"
          :active-index="activeIndex"
          :title="panelTitle"
          :show-clear="!hasKeyword && history.length > 0"
          @pick="pickSuggest"
          @clear="clearSearchHistory"
          @hover="activeIndex = $event"
        />

        <div class="search__hots">
          <button
            v-for="(word, index) in inlineWords"
            :key="word"
            type="button"
            class="search__hot"
            :class="{ 'is-first': index === 0 }"
            @click="search(word)"
          >
            {{ word }}
          </button>
        </div>
      </div>

      <!-- 购物车 -->
      <RouterLink to="/cart.html" class="cart">
        <svg class="cart__icon" viewBox="0 0 20 20" aria-hidden="true">
          <path
            d="M2 2.5h1.8l.5 2.4h12.4l-1.6 6.6H6.2L4.6 2.5H2zm4.9 12.4a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8zm7.4 0a1.4 1.4 0 1 0 0 2.8 1.4 1.4 0 0 0 0-2.8z"
          />
        </svg>
        我的购物车
        <span class="cart__badge">{{ cartStore.headerCount }}</span>
      </RouterLink>
    </div>
  </header>
</template>

<style scoped>
.header {
  /*
   * 搜索联想面板是 .header 里的绝对定位元素，而 NavStrip 的 .nav 是
   * position: sticky + z-index: 100。两者都在根层叠上下文里比较，
   * 所以必须让 header 整体高于 nav，否则面板会被下面那条吸附导航压住
   * （现象：面板里的词被导航文字穿透、第一项被整块盖掉）。
   * 以后若再调整 NavStrip 的 z-index，这个值要跟着往上走。
   */
  position: relative;
  z-index: 110;
  background: var(--white);
}

.header__inner {
  display: flex;
  align-items: center;
  gap: 22px;
  height: 96px;
}

/* ---------- logo ---------- */
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 0 0 auto;
}

.logo__mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 46px;
  height: 46px;
  border-radius: 12px;
  background: linear-gradient(135deg, #f0453c, var(--brand));
  color: #fff;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 1px;
  box-shadow: 0 6px 14px rgba(225, 37, 27, 0.28);
}

.logo__text {
  display: flex;
  flex-direction: column;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--brand);
  line-height: 1.1;
}

.logo__text small {
  font-size: 10px;
  font-weight: 500;
  letter-spacing: 3px;
  color: var(--text-3);
}

/* ---------- 城市 ---------- */
.city {
  position: relative;
  flex: 0 0 auto;
}

.city__trigger {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  color: var(--text-2);
  transition: background 0.2s, color 0.2s;
}

.city__trigger:hover {
  background: var(--bg-soft);
  color: var(--brand);
}

.city__icon {
  width: 14px;
  height: 14px;
  fill: currentColor;
}

.city__caret {
  font-size: 10px;
}

.city__panel {
  position: absolute;
  top: 100%;
  left: 0;
  z-index: 20;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 2px;
  /* 城市从 12 个补到 40 个，宽度给到 4 个字（呼和浩特/乌鲁木齐）也放得下 */
  width: 300px;
  /* 超过 10 行就滚动，别把下面的导航全盖住 */
  max-height: 300px;
  overflow-y: auto;
  padding: 10px;
  border-radius: var(--radius);
  background: var(--white);
  box-shadow: var(--shadow-md);
  scrollbar-width: thin;
}

.city__item {
  width: 100%;
  padding: 6px 0;
  border-radius: var(--radius-sm);
  color: var(--text-2);
  font-size: 13px;
}

.city__item:hover {
  background: var(--brand-tint);
  color: var(--brand);
}

.city__item.is-active {
  color: var(--brand);
  font-weight: 600;
}

/* ---------- 搜索 ---------- */
.search {
  /* 联想面板是 absolute，必须相对这里定位 */
  position: relative;
  flex: 1 1 auto;
  max-width: 590px;
}

.search__form {
  display: flex;
  height: 38px;
  border: 2px solid var(--brand);
  border-radius: 6px;
  overflow: hidden;
  background: var(--white);
  transition: box-shadow 0.2s;
}

.search__form:focus-within {
  box-shadow: 0 0 0 4px rgba(225, 37, 27, 0.1);
}

.search__input {
  flex: 1;
  min-width: 0;
  padding: 0 14px;
  border: 0;
  outline: none;
  font-size: 14px;
}

.search__input::placeholder {
  color: var(--text-3);
}

.search__btn {
  width: 82px;
  background: var(--brand);
  color: #fff;
  font-size: 15px;
  letter-spacing: 2px;
  transition: background 0.2s;
}

.search__btn:hover {
  background: var(--brand-dark);
}

.search__hots {
  display: flex;
  gap: 12px;
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-3);
  overflow: hidden;
}

.search__hot {
  font-size: 12px;
  color: var(--text-3);
  transition: color 0.2s;
}

.search__hot:hover {
  color: var(--brand);
}

.search__hot.is-first {
  color: var(--brand);
}

/* ---------- 购物车 ---------- */
.cart {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 0 0 auto;
  height: 38px;
  padding: 0 16px;
  border: 1px solid var(--line-strong);
  border-radius: 6px;
  color: var(--brand);
  background: var(--white);
  transition: border-color 0.2s, box-shadow 0.2s;
}

.cart:hover {
  border-color: var(--brand);
  box-shadow: 0 4px 12px rgba(225, 37, 27, 0.12);
}

.cart__icon {
  width: 16px;
  height: 16px;
  fill: currentColor;
}

.cart__badge {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background: var(--brand);
  color: #fff;
  font-size: 11px;
  line-height: 18px;
  text-align: center;
}
</style>
