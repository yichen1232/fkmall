<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import type { SkuItemSaleAttr } from '@/types/item'

/**
 * 销售属性选择（颜色 / 版本 …）—— 详情页最值得写的一块
 *
 * 后端数据形态（SkuItemSaleAttrVo）：
 *   attrName = "颜色"，attrValues = [{ attrValue: "星河银", skuIds: "1,2" }, { attrValue: "亮黑色", skuIds: "3,4" }]
 *   skuIds 是「包含这个属性值的所有 sku」的逗号串。
 *
 * 选择逻辑（和京东一致）：
 *   1. 每个属性组里选一个值；
 *   2. 把已选值的 skuIds 集合取交集；
 *   3. 交集只剩 1 个 sku -> emit change，让页面跳到那个 sku（换图/换价）；
 *   4. 某个值和当前交集没有交集 -> 置灰不可点（避免选出不存在的组合）。
 */
const props = defineProps<{
  saleAttr: SkuItemSaleAttr[] | null
  currentSkuId: number
}>()

const emit = defineEmits<{ change: [skuId: number] }>()

/** 每个属性组当前选中的值：{ 颜色: '星河银', 版本: '8GB+256GB' } */
const selected = ref<Record<string, string>>({})

/** "1,2" -> Set(['1','2']) */
function toSet(skuIds: string): Set<string> {
  return new Set(
    skuIds
      .split(',')
      .map((id) => id.trim())
      .filter(Boolean),
  )
}

/** 所有 skuId 的并集，作为初始候选（后端没给全量 sku 列表，从属性值反推） */
const allSkuIds = computed(() => {
  const set = new Set<string>()
  for (const group of props.saleAttr ?? []) {
    for (const value of group.attrValues) {
      for (const id of toSet(value.skuIds)) set.add(id)
    }
  }
  return set
})

/** 把 currentSkuId 反查成"哪些属性值包含我"，用于初始化高亮 */
function syncFromSku(skuId: number) {
  const id = String(skuId)
  const next: Record<string, string> = {}
  for (const group of props.saleAttr ?? []) {
    const hit = group.attrValues.find((value) => toSet(value.skuIds).has(id))
    if (hit) next[group.attrName] = hit.attrValue
  }
  selected.value = next
}

watch(() => [props.currentSkuId, props.saleAttr] as const, () => syncFromSku(props.currentSkuId), {
  immediate: true,
})

/** 已选值交出来的候选 sku 集合（没选任何值时为全部） */
const candidateSkuIds = computed<Set<string>>(() => {
  const groups = props.saleAttr ?? []
  let result: Set<string> | null = null

  for (const group of groups) {
    const value = selected.value[group.attrName]
    if (!value) continue
    const hit = group.attrValues.find((item) => item.attrValue === value)
    if (!hit) continue

    const ids = toSet(hit.skuIds)
    if (result === null) {
      result = ids
    } else {
      // 取交集：只有同时出现在已选属性值里的 sku 才可能被下单
      const next = new Set<string>()
      for (const id of result) {
        if (ids.has(id)) next.add(id)
      }
      result = next
    }
  }

  return result ?? allSkuIds.value
})

/** 某个值还能不能点：它的 skuIds 和候选集合有交集 */
function isAvailable(skuIds: string): boolean {
  const ids = toSet(skuIds)
  for (const id of ids) {
    if (candidateSkuIds.value.has(id)) return true
  }
  return false
}

function pick(attrName: string, attrValue: string) {
  selected.value = { ...selected.value, [attrName]: attrValue }
  maybeEmit()
}

/** 组合收敛到唯一 sku 时通知父组件切换 */
function maybeEmit() {
  const candidates = candidateSkuIds.value
  if (candidates.size !== 1) return
  const [only] = candidates
  if (only && Number(only) !== props.currentSkuId) emit('change', Number(only))
}
</script>

<template>
  <div v-if="saleAttr && saleAttr.length" class="sku">
    <div v-for="group in saleAttr" :key="group.attrId" class="sku__group">
      <span class="sku__label">{{ group.attrName }}</span>
      <div class="sku__values">
        <button
          v-for="value in group.attrValues"
          :key="value.attrValue"
          type="button"
          class="sku__value"
          :class="{
            'is-active': selected[group.attrName] === value.attrValue,
            'is-disabled': !isAvailable(value.skuIds),
          }"
          :disabled="!isAvailable(value.skuIds)"
          @click="pick(group.attrName, value.attrValue)"
        >
          {{ value.attrValue }}
        </button>
      </div>
    </div>

    <p class="sku__hint">已选：{{ Object.values(selected).join(' / ') || '请选择规格' }}</p>
  </div>
</template>

<style scoped>
.sku {
  margin-top: 12px;
}

.sku__group {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 6px 0;
}

.sku__label {
  flex: 0 0 56px;
  padding-top: 5px;
  font-size: 12px;
  color: var(--text-3);
}

.sku__values {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.sku__value {
  position: relative;
  padding: 4px 12px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 12px;
  color: var(--text);
  transition: all 0.15s;
}

.sku__value:hover:not(:disabled) {
  border-color: var(--brand);
  color: var(--brand);
}

.sku__value.is-active {
  border-color: var(--brand);
  background: var(--brand-tint);
  color: var(--brand);
  font-weight: 600;
}

.sku__value.is-active::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: 0;
  border: 5px solid var(--brand);
  border-left-color: transparent;
  border-top-color: transparent;
}

.sku__value.is-disabled {
  border-style: dashed;
  color: var(--text-3);
  background: var(--bg-soft);
  cursor: not-allowed;
}

.sku__hint {
  margin-top: 4px;
  padding-left: 66px;
  font-size: 12px;
  color: var(--text-3);
}
</style>
