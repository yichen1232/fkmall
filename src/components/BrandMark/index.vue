<template>
  <span class="brand-mark" :style="markStyle" :title="title || undefined">
    {{ text }}
  </span>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 方块商城品牌标记：红色渐变圆角方块 + 白色汉字
 *
 * 视觉和商城前台 fk-vue/src/components/home/SiteHeader.vue 里的 .logo__mark 保持一致，
 * 品牌色沿用前台的 --brand: #e1251b（渐变起点 #f0453c）。
 * 以后想换品牌视觉，只改这个文件即可，侧边栏 / 登录页 / 注册页都会跟着变。
 */
const props = defineProps({
  /** 边长（px），字号、圆角、投影都按它等比缩放 */
  size: { type: Number, default: 32 },
  /** 方块里的字，一般两个字 */
  text: { type: String, default: '方块' },
  /** 是否带红色投影，登录页和侧边栏用得上 */
  shadow: { type: Boolean, default: true },
  title: { type: String, default: '' }
})

const markStyle = computed(() => {
  const size = props.size
  const shadowY = Math.max(2, Math.round(size * 0.13))
  const shadowBlur = Math.max(6, Math.round(size * 0.3))
  return {
    width: `${size}px`,
    height: `${size}px`,
    borderRadius: `${Math.round(size * 0.26)}px`,
    fontSize: `${Math.round(size * 0.326 * 10) / 10}px`,
    letterSpacing: `${Math.round(size * 0.022 * 10) / 10}px`,
    boxShadow: props.shadow
      ? `0 ${shadowY}px ${shadowBlur}px rgba(225, 37, 27, 0.28)`
      : 'none'
  }
})
</script>

<style scoped>
.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  background: linear-gradient(135deg, #f0453c 0%, #e1251b 100%);
  color: #fff;
  font-weight: 700;
  line-height: 1;
  user-select: none;
}
</style>
