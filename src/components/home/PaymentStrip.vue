<script setup lang="ts">
/**
 * 国际支付条（对应真京东右侧「国际支付 VISA / MasterCard / 银联」那一块）
 *
 * 为什么做成纯文本徽标而不是图片：
 *   项目里没有这几家的 logo 素材，硬套图片要么是抓别人的图（版权），要么是模糊拉伸。
 *   用带边框的文字徽标反而干净，也不占请求。
 */
const brands = ['VISA', 'MasterCard', '银联', 'JCB', 'AmEx']
</script>

<template>
  <div class="payment card">
    <p class="payment__title">国际支付</p>
    <div class="payment__brands">
      <span v-for="brand in brands" :key="brand" class="payment__brand">{{ brand }}</span>
    </div>
    <RouterLink to="/service" class="payment__more">支付中心 ›</RouterLink>
  </div>
</template>

<style scoped>
.payment {
  flex: 0 0 56px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  padding: 6px 12px;
}

.payment__title {
  flex: 0 0 100%;
  font-size: 12px;
  font-weight: 600;
  color: var(--text);
  margin-bottom: 2px;
}

.payment__brands {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  gap: 4px;
}

.payment__brand {
  padding: 1px 5px;
  border: 1px solid var(--line-strong);
  border-radius: 2px;
  font-size: 9px;
  line-height: 12px;
  color: var(--text-2);
  letter-spacing: 0.2px;
}

.payment__more {
  font-size: 11px;
  color: var(--text-3);
}

.payment__more:hover {
  color: var(--brand);
}
</style>
