<script setup lang="ts">
import { computed } from 'vue'

/**
 * 分页条
 * 页码来自后端 SearchResult.pageNavs/totalPages（EsConstant.PRODUCT_PAGE_SIZE = 16 一页），
 * 这里只做"窗口化"显示：当前页前后各 2 页，其余省略成 …
 */
const props = defineProps<{
  pageNum: number
  totalPages: number
}>()

const emit = defineEmits<{ go: [page: number] }>()

const pages = computed<(number | '...')[]>(() => {
  const total = props.totalPages
  const current = props.pageNum
  if (total <= 1) return []

  const window = new Set<number>([1, total])
  for (let i = current - 2; i <= current + 2; i += 1) {
    if (i >= 1 && i <= total) window.add(i)
  }

  const sorted = [...window].sort((a, b) => a - b)
  const result: (number | '...')[] = []
  sorted.forEach((page, index) => {
    const prev = sorted[index - 1]
    if (index > 0 && prev !== undefined && page - prev > 1) result.push('...')
    result.push(page)
  })
  return result
})

function go(page: number) {
  if (page < 1 || page > props.totalPages || page === props.pageNum) return
  emit('go', page)
}
</script>

<template>
  <nav v-if="totalPages > 1" class="pager" aria-label="分页">
    <button type="button" class="pager__btn" :disabled="pageNum <= 1" @click="go(pageNum - 1)">
      上一页
    </button>

    <template v-for="(page, index) in pages" :key="`${page}-${index}`">
      <span v-if="page === '...'" class="pager__ellipsis">…</span>
      <button
        v-else
        type="button"
        class="pager__btn pager__btn--num"
        :class="{ 'is-active': page === pageNum }"
        @click="go(page)"
      >
        {{ page }}
      </button>
    </template>

    <button
      type="button"
      class="pager__btn"
      :disabled="pageNum >= totalPages"
      @click="go(pageNum + 1)"
    >
      下一页
    </button>

    <span class="pager__info">第 {{ pageNum }} / {{ totalPages }} 页</span>
  </nav>
</template>

<style scoped>
.pager {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin-top: 20px;
}

.pager__btn {
  min-width: 34px;
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 12px;
  color: var(--text-2);
  transition: all 0.15s;
}

.pager__btn:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.pager__btn.is-active {
  border-color: var(--brand);
  background: var(--brand);
  color: #fff;
  font-weight: 600;
}

.pager__btn:disabled {
  color: var(--text-3);
  border-color: var(--line);
  cursor: not-allowed;
}

.pager__ellipsis {
  padding: 0 4px;
  color: var(--text-3);
}

.pager__info {
  margin-left: 8px;
  font-size: 12px;
  color: var(--text-3);
}
</style>
