<script setup lang="ts">
import { computed } from 'vue'

/**
 * 配送 / 服务 / 承诺 三行信息
 * 老详情页也是写死的文案，这里先做成组件，等 ware 服务接上库存再换成真数据。
 */
const props = defineProps<{ hasStock: boolean }>()

const stockText = computed(() => (props.hasStock ? '现货，下单后 24 小时内发货' : '暂时无货，正在加急补货'))

const rows = computed(() => [
  { label: '发货', value: '方块自营 · 北京仓' },
  { label: '配送', value: '至 北京 朝阳区 · 免运费' },
  { label: '库存', value: stockText.value },
  { label: '服务', value: '正品保障 · 7 天无理由退货 · 上门取件 · 价格保护' },
])
</script>

<template>
  <ul class="service">
    <li v-for="row in rows" :key="row.label" class="service__row">
      <span class="service__label">{{ row.label }}</span>
      <span class="service__value">{{ row.value }}</span>
    </li>
  </ul>
</template>

<style scoped>
.service {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--line-strong);
}

.service__row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 4px 0;
  font-size: 12px;
}

.service__label {
  flex: 0 0 56px;
  color: var(--text-3);
}

.service__value {
  flex: 1;
  min-width: 0;
  color: var(--text-2);
}
</style>
