<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import { getSpuComments } from '@/api/item'
import type { AttrGroup, CommentSummary, SpuComment, SpuDesc } from '@/types/item'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 详情页左列的 tab 区（版式对齐京东：买家评价 / 规格参数 / 图文详情 / 售后保障）
 *
 * 数据来源：
 *   评价        <- GET /product/web/comment/list?spuId=&page=&limit=（只给审核通过的）
 *   groupAttrs  <- SkuItemVo.groupAttrs（pms_attr，按属性分组）
 *   desc        <- SkuItemVo.desc.decript，逗号分隔的图片 URL 串
 *                （老模板同款处理：#strings.listSplit(item.desc.decript, ',')）
 *
 * 评价是这一块里唯一需要二次请求的：spuId 一就绪就拉第一页，
 * 这样 tab 上能直接显示"买家评价(12)"，不用点进去才知道有没有。
 */
const props = defineProps<{
  groupAttrs: AttrGroup[] | null
  desc: SpuDesc | null
  /** 评价是按 SPU 维度查的（一个 SPU 下多个 SKU 共用评价） */
  spuId?: number | null
}>()

const tabs = [
  { key: 'comments', label: '买家评价' },
  { key: 'attrs', label: '规格参数' },
  { key: 'detail', label: '图文详情' },
  { key: 'after', label: '售后保障' },
] as const

type TabKey = (typeof tabs)[number]['key']

const active = ref<TabKey>('comments')

const detailImages = computed(() =>
  (props.desc?.decript ?? '')
    .split(',')
    .map((url) => url.trim())
    .filter(Boolean),
)

const attrGroups = computed(() => props.groupAttrs ?? [])

/* ---------------- 评价 ---------------- */

const COMMENT_PAGE_SIZE = 5

const comments = ref<SpuComment[]>([])
const summary = ref<CommentSummary | null>(null)
const commentPage = ref(1)
const totalPages = ref(0)
const commentLoading = ref(false)
const commentError = ref('')

const commentTotal = computed(() => summary.value?.total ?? 0)

async function loadComments(page = 1) {
  const spuId = props.spuId
  if (!spuId) return

  commentLoading.value = true
  commentError.value = ''
  try {
    const result = await getSpuComments(spuId, page, COMMENT_PAGE_SIZE)
    comments.value = result.page.list ?? []
    summary.value = result.summary
    commentPage.value = result.page.currPage || page
    totalPages.value = result.page.totalPage ?? 0
  } catch (e) {
    commentError.value = friendlyError(e, '加载评价失败')
    comments.value = []
  } finally {
    commentLoading.value = false
  }
}

// spuId 是详情接口回来后才有值，所以 immediate 实际上要等父组件传入；换 SKU 时也重新拉
watch(
  () => props.spuId,
  (spuId) => {
    comments.value = []
    summary.value = null
    commentPage.value = 1
    totalPages.value = 0
    if (spuId) loadComments(1)
  },
  { immediate: true },
)

/** resources 是 JSON 串 [{"type":"image","url":"..."}]，解析失败就当没有图 */
function imagesOf(comment: SpuComment): string[] {
  if (!comment.resources) return []
  try {
    const parsed: unknown = JSON.parse(comment.resources)
    if (!Array.isArray(parsed)) return []
    return parsed
      .map((item) => {
        if (typeof item === 'string') return item
        if (item && typeof item === 'object' && 'url' in item) {
          const url = (item as { url?: unknown }).url
          return typeof url === 'string' ? url : ''
        }
        return ''
      })
      .filter(Boolean)
  } catch {
    return []
  }
}

/** "2026-12-07 12:00:00" -> "2026-12-07" */
function dateOf(value: string): string {
  return (value ?? '').slice(0, 10)
}

function starsOf(star: number): string {
  const full = Math.min(5, Math.max(0, star || 0))
  return '★'.repeat(full)
}
</script>

<template>
  <section class="tabs card">
    <div class="tabs__head">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        type="button"
        class="tabs__tab"
        :class="{ 'is-active': active === tab.key }"
        @click="active = tab.key"
      >
        {{ tab.label }}
        <span v-if="tab.key === 'comments' && commentTotal > 0" class="tabs__count">
          ({{ commentTotal }})
        </span>
      </button>
    </div>

    <div class="tabs__body">
      <!-- 买家评价 -->
      <template v-if="active === 'comments'">
        <div class="comments">
          <div class="comments__summary">
            <template v-if="summary && summary.total > 0">
              <span class="comments__rate">{{ summary.goodRate }}<i>%</i></span>
              <span class="comments__rate-label">好评率</span>
              <span class="comments__total">共 {{ summary.total }} 条评价</span>
            </template>
            <span v-else class="comments__total">还没有人评价这件商品</span>
          </div>

          <p v-if="commentLoading" class="tabs__empty">评价加载中…</p>
          <p v-else-if="commentError" class="tabs__empty">{{ commentError }}</p>

          <ul v-else-if="comments.length > 0" class="comment-list">
            <li v-for="comment in comments" :key="comment.id" class="comment">
              <img
                class="comment__avatar"
                :src="comment.memberIcon || '/img/home/avatar.png'"
                alt=""
                loading="lazy"
              />

              <div class="comment__body">
                <p class="comment__who">
                  <span class="comment__name">{{ comment.memberNickName || '匿名用户' }}</span>
                  <span class="comment__stars" aria-hidden="true">{{ starsOf(comment.star) }}</span>
                </p>

                <p class="comment__content">{{ comment.content }}</p>

                <div v-if="imagesOf(comment).length > 0" class="comment__imgs">
                  <img
                    v-for="(url, index) in imagesOf(comment)"
                    :key="index"
                    :src="url"
                    alt="买家晒图"
                    loading="lazy"
                  />
                </div>

                <p class="comment__meta">
                  <span v-if="comment.spuAttributes">{{ comment.spuAttributes }}</span>
                  <span>{{ dateOf(comment.createTime) }}</span>
                </p>
              </div>
            </li>
          </ul>

          <p v-else class="tabs__empty">还没有人评价这件商品</p>

          <div v-if="totalPages > 1" class="comments__pager">
            <button
              type="button"
              class="comments__pager-btn"
              :disabled="commentLoading || commentPage <= 1"
              @click="loadComments(commentPage - 1)"
            >
              上一页
            </button>
            <span class="comments__pager-info">{{ commentPage }} / {{ totalPages }}</span>
            <button
              type="button"
              class="comments__pager-btn"
              :disabled="commentLoading || commentPage >= totalPages"
              @click="loadComments(commentPage + 1)"
            >
              下一页
            </button>
          </div>
        </div>
      </template>

      <!-- 规格参数 -->
      <template v-else-if="active === 'attrs'">
        <div v-if="attrGroups.length" class="attrs">
          <div v-for="group in attrGroups" :key="group.groupName" class="attrs__group">
            <h3 class="attrs__title">{{ group.groupName }}</h3>
            <ul class="attrs__list">
              <li v-for="attr in group.attrs" :key="attr.attrId" class="attrs__item">
                <span class="attrs__name">{{ attr.attrName }}</span>
                <span class="attrs__value">{{ attr.attrValue || '—' }}</span>
              </li>
            </ul>
          </div>
        </div>
        <p v-else class="tabs__empty">这个商品还没有录入规格参数</p>
      </template>

      <!-- 图文详情 -->
      <template v-else-if="active === 'detail'">
        <div v-if="detailImages.length" class="detail-imgs">
          <img v-for="(url, index) in detailImages" :key="index" :src="url" alt="商品详情图" loading="lazy" />
        </div>
        <p v-else class="tabs__empty">这个商品还没有上传详情图</p>
      </template>

      <!-- 售后保障 -->
      <template v-else>
        <div class="after">
          <p class="after__item"><b>7 天无理由退货</b>：签收后 7 天内，商品完好可申请退货，运费按责任方承担。</p>
          <p class="after__item"><b>正品保障</b>：自营商品均由品牌方或一级代理直供，支持专柜验货。</p>
          <p class="after__item"><b>价格保护</b>：下单后 7 天内同商品降价，可申请差价补偿。</p>
          <p class="after__item"><b>上门取件</b>：退换货运费可上门取件，无需自行寄回。</p>
        </div>
      </template>
    </div>
  </section>
</template>

<style scoped>
.tabs {
  margin-top: 20px;
}

.tabs__head {
  display: flex;
  gap: 4px;
  padding: 0 16px;
  border-bottom: 1px solid var(--line);
  overflow-x: auto;
}

.tabs__tab {
  position: relative;
  height: 46px;
  padding: 0 18px;
  font-size: 14px;
  color: var(--text-2);
  white-space: nowrap;
  transition: color 0.2s;
}

.tabs__tab:hover {
  color: var(--brand);
}

.tabs__tab.is-active {
  color: var(--brand);
  font-weight: 600;
}

.tabs__count {
  margin-left: 2px;
  color: var(--text-3);
  font-size: 12px;
  font-weight: 400;
}

.tabs__tab.is-active::after {
  content: '';
  position: absolute;
  left: 16px;
  right: 16px;
  bottom: -1px;
  height: 2px;
  background: var(--brand);
}

.tabs__body {
  padding: 20px 16px 28px;
}

.tabs__empty {
  padding: 30px 0;
  text-align: center;
  font-size: 13px;
  color: var(--text-3);
}

/* ---------------- 买家评价 ---------------- */
.comments__summary {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 4px 0 14px;
  border-bottom: 1px dashed var(--line);
}

.comments__rate {
  font-size: 26px;
  font-weight: 700;
  color: var(--brand);
  line-height: 1;
}

.comments__rate i {
  font-size: 14px;
  font-style: normal;
}

.comments__rate-label {
  font-size: 13px;
  color: var(--text-2);
}

.comments__total {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.comment-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.comment {
  display: flex;
  gap: 10px;
  padding: 16px 0;
  border-bottom: 1px dashed var(--line);
}

.comment:last-child {
  border-bottom: 0;
}

.comment__avatar {
  flex: 0 0 auto;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
  background: var(--bg-soft);
}

.comment__body {
  flex: 1;
  min-width: 0;
}

.comment__who {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}

.comment__name {
  color: var(--text-2);
}

.comment__stars {
  color: var(--orange);
  letter-spacing: 1px;
}

.comment__content {
  margin-top: 6px;
  font-size: 13px;
  line-height: 1.8;
  color: var(--text);
  word-break: break-word;
}

.comment__imgs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 8px;
}

.comment__imgs img {
  width: 64px;
  height: 64px;
  object-fit: cover;
  border-radius: var(--radius-sm);
  border: 1px solid var(--line);
}

.comment__meta {
  display: flex;
  gap: 12px;
  margin-top: 8px;
  font-size: 11px;
  color: var(--text-3);
}

.comments__pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 14px 0 4px;
  font-size: 12px;
  color: var(--text-2);
}

.comments__pager-btn {
  padding: 6px 14px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  color: var(--text-2);
  font-size: 12px;
  transition: color 0.2s, border-color 0.2s;
}

.comments__pager-btn:hover:not(:disabled) {
  color: var(--brand);
  border-color: var(--brand);
}

.comments__pager-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.comments__pager-info {
  color: var(--text-3);
}

/* ---------------- 规格参数 ---------------- */
.attrs__group + .attrs__group {
  margin-top: 18px;
}

.attrs__title {
  margin-bottom: 8px;
  padding-left: 8px;
  border-left: 3px solid var(--brand);
  font-size: 14px;
  font-weight: 600;
}

.attrs__list {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 1px;
  background: var(--line);
  border: 1px solid var(--line);
}

.attrs__item {
  display: flex;
  gap: 6px;
  padding: 8px 12px;
  background: var(--white);
  font-size: 12px;
}

.attrs__name {
  flex: 0 0 88px;
  color: var(--text-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.attrs__value {
  flex: 1;
  min-width: 0;
  color: var(--text);
  word-break: break-all;
}

/* ---------------- 图文详情 ---------------- */
.detail-imgs {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}

.detail-imgs img {
  max-width: 790px;
  width: 100%;
}

/* ---------------- 售后 ---------------- */
.after__item {
  padding: 6px 0;
  font-size: 13px;
  color: var(--text-2);
  line-height: 1.9;
}

.after__item b {
  color: var(--text);
}
</style>
