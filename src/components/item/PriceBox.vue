<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import type { SeckillInfo } from '@/types/item'

/**
 * 价格区
 *
 * 两种形态：
 *   1) 参加秒杀（seckill 不为 null）：红色秒杀价 + 划线原价 + 距结束倒计时 + 已抢件数
 *   2) 普通商品：方块价 + 划线市场价（价格 * 1.15 只是展示，不参与任何计算）
 *
 * 秒杀信息只由后端给（seckill 服务没起时 SkuInfoServiceImpl 会 try-catch 降级为 null），
 * 前端不做任何"猜秒杀"的逻辑。
 */
const props = defineProps<{
  price: number
  seckill: SeckillInfo | null
}>()

const now = ref(Date.now())
let timer: number | undefined

const remainText = computed(() => {
  const end = props.seckill?.endTime
  if (!end) return ''
  const diff = Math.max(0, end - now.value)
  const totalSeconds = Math.floor(diff / 1000)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${pad(Math.floor(totalSeconds / 3600))}:${pad(Math.floor((totalSeconds % 3600) / 60))}:${pad(totalSeconds % 60)}`
})

/** 划线价：参加秒杀时就是 sku 原价（info.price），普通商品按 1.15 展示一个"市场价" */
const marketPrice = computed(() => (props.seckill ? props.price : props.price * 1.15))

const finalPrice = computed(() => props.seckill?.seckillPrice ?? props.price)

onMounted(() => {
  timer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer !== undefined) window.clearInterval(timer)
})
</script>

<template>
  <div class="price-box" :class="{ 'price-box--seckill': !!seckill }">
    <div class="price-box__row">
      <span class="price-box__label">{{ seckill ? '秒杀价' : '方块价' }}</span>
      <span class="price-box__now">
        <i class="price-box__unit">¥</i>{{ finalPrice.toFixed(2) }}
      </span>
      <s v-if="marketPrice" class="price-box__origin">¥{{ marketPrice.toFixed(2) }}</s>
      <span v-if="seckill" class="price-box__countdown">距结束 {{ remainText }}</span>
    </div>

    <div class="price-box__row price-box__row--sub">
      <span class="price-box__label">促销</span>
      <span class="price-box__tags">
        <span class="price-box__tag">满 199 减 30</span>
        <span class="price-box__tag">包邮</span>
        <span class="price-box__tag price-box__tag--plus">PLUS 会员价更低</span>
      </span>
    </div>

    <div class="price-box__row price-box__row--sub">
      <span class="price-box__label">累计销量</span>
      <span class="price-box__value">{{ seckill ? `${seckill.seckillCount} 件(秒杀)` : '热销中' }}</span>
    </div>
  </div>
</template>

<style scoped>
.price-box {
  padding: 14px 16px;
  border-radius: var(--radius);
  background: linear-gradient(180deg, #fff7f6, #ffffff 60%);
  border: 1px solid var(--line);
}

.price-box--seckill {
  background: linear-gradient(180deg, #fff1f0, #ffffff 65%);
  border-color: #ffd3cf;
}

.price-box__row {
  display: flex;
  align-items: baseline;
  /* 详情页右栏只有 360px 宽：秒杀价 + 划线价 + 倒计时放不下时让它换行，别溢出 */
  flex-wrap: wrap;
  gap: 10px;
}

.price-box__row + .price-box__row {
  margin-top: 8px;
}

.price-box__label {
  flex: 0 0 56px;
  font-size: 12px;
  color: var(--text-3);
}

.price-box__now {
  color: var(--brand);
  font-size: 30px;
  font-weight: 700;
  line-height: 1;
}

.price-box__unit {
  font-size: 16px;
  font-style: normal;
  font-weight: 600;
  margin-right: 2px;
}

.price-box__origin {
  color: var(--text-3);
  font-size: 13px;
}

.price-box__countdown {
  padding: 2px 8px;
  border-radius: 10px;
  background: var(--brand);
  color: #fff;
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.price-box__row--sub {
  align-items: center;
}

.price-box__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.price-box__tag {
  padding: 1px 6px;
  border: 1px solid #ffd3cf;
  border-radius: 2px;
  color: var(--brand);
  background: #fff;
  font-size: 11px;
}

.price-box__tag--plus {
  border-color: var(--gold);
  color: #a9791f;
}

.price-box__value {
  font-size: 12px;
  color: var(--text-2);
}
</style>
