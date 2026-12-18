<script setup lang="ts">
import { computed } from 'vue'

/**
 * 搜索框下拉面板
 *
 * 两种形态共用这一个组件：
 *   1. 输入中 -> 搜索联想（后端 /search/web/suggest）
 *   2. 没输入 -> 最近搜索 / 热门搜索（本地历史 + /search/web/hotwords）
 * 差别只有标题、有没有"清空"按钮、以及词要不要按关键词标红。
 *
 * 键盘上下选由父组件持有 activeIndex，这里只负责展示和高亮；
 * 鼠标移上去时 emit hover，父组件同步 activeIndex，回车就能直接选中。
 */
const props = withDefaults(
  defineProps<{
    items: string[]
    /** 当前输入的关键词，用来标红命中部分；空串表示不标红 */
    keyword?: string
    /** 键盘/鼠标选中的下标，-1 表示没选中 */
    activeIndex?: number
    /** 面板标题：搜索联想 / 最近搜索 / 热门搜索 */
    title?: string
    /** 是否显示"清空"（只有最近搜索才给） */
    showClear?: boolean
  }>(),
  { keyword: '', activeIndex: -1, title: '', showClear: false },
)

const emit = defineEmits<{
  (e: 'pick', word: string): void
  (e: 'clear'): void
  (e: 'hover', index: number): void
}>()

/**
 * 把词按关键词切成「前 / 命中 / 后」三段，命中段标红。
 *
 * 刻意不用 v-html：关键词是用户输入，直接拼进 innerHTML 就是 XSS。
 * 切三段交给模板渲染，天然安全。
 */
function split(word: string, keyword: string): [string, string, string] {
  const kw = keyword.trim()
  if (!kw) return [word, '', '']

  const index = word.toLowerCase().indexOf(kw.toLowerCase())
  if (index < 0) return [word, '', '']

  return [word.slice(0, index), word.slice(index, index + kw.length), word.slice(index + kw.length)]
}

const rows = computed(() =>
  props.items.map((word) => ({ word, parts: split(word, props.keyword) })),
)
</script>

<template>
  <!--
    @mousedown.prevent 是必须的：
    input 的 blur 比 click 先触发，不阻止默认行为的话，点联想词会先让面板消失、
    这次 click 就落空了（经典的下拉选不中问题）。
  -->
  <div class="suggest" @mousedown.prevent>
    <div v-if="title" class="suggest__head">
      <span class="suggest__title">{{ title }}</span>
      <button v-if="showClear" class="suggest__clear" type="button" @click="emit('clear')">
        清空
      </button>
    </div>

    <ul class="suggest__list">
      <li v-for="(row, index) in rows" :key="row.word">
        <button
          type="button"
          class="suggest__item"
          :class="{ 'is-active': index === activeIndex }"
          @click="emit('pick', row.word)"
          @mouseenter="emit('hover', index)"
        >
          <svg class="suggest__icon" viewBox="0 0 16 16" aria-hidden="true">
            <path
              d="M11.35 10.28a5.6 5.6 0 1 0-1.07 1.07l3.05 3.05 1.07-1.07-3.05-3.05zM6.6 10.6a4 4 0 1 1 0-8 4 4 0 0 1 0 8z"
            />
          </svg>
          <span class="suggest__text">
            <span>{{ row.parts[0] }}</span><span class="suggest__hit">{{ row.parts[1] }}</span><span>{{ row.parts[2] }}</span>
          </span>
        </button>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.suggest {
  position: absolute;
  /* 38px 输入框 + 6px 间距：正好盖住下面那一排热词 */
  top: 44px;
  left: 0;
  right: 0;
  z-index: 30;
  max-height: 420px;
  overflow-y: auto;
  padding: 6px 0;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--white);
  box-shadow: var(--shadow-md);
}

.suggest__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 14px 6px;
}

.suggest__title {
  font-size: 12px;
  color: var(--text-3);
}

.suggest__clear {
  font-size: 12px;
  color: var(--text-3);
  transition: color 0.2s;
}

.suggest__clear:hover {
  color: var(--brand);
}

.suggest__list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.suggest__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 7px 14px;
  text-align: left;
  font-size: 13px;
  color: var(--text);
  transition: background 0.15s, color 0.15s;
}

.suggest__item:hover,
.suggest__item.is-active {
  background: var(--brand-tint);
}

.suggest__icon {
  flex: 0 0 auto;
  width: 13px;
  height: 13px;
  fill: var(--text-3);
}

.suggest__text {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

/* 命中关键词的那一段 */
.suggest__hit {
  color: var(--brand);
  font-weight: 600;
}
</style>
