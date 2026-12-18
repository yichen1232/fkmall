<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import type { SkuImage } from '@/types/item'

/**
 * 主图区：大图 + 缩略图
 *
 * 数据来自 SkuItemVo.images（pms_sku_images），
 * 没有图时回退到 SkuInfoEntity.skuDefaultImg —— 老模板也是这个兜底逻辑。
 */
const props = defineProps<{
  images: SkuImage[] | null
  fallback: string
}>()

const active = ref(0)

/**
 * 缩略图列表
 *
 * 坑：pms_sku_images 里有"空 URL 的行"（实测 skuId=1 的 10 条里有 6 条 imgUrl 是空串），
 * 直接渲染会出现一片空白缩略图。所以先过滤空串，全空才回退到 skuDefaultImg。
 */
const list = computed<SkuImage[]>(() => {
  const images = (props.images ?? []).filter((image) => image.imgUrl && image.imgUrl.trim() !== '')
  if (images.length > 0) return images
  return [{ id: 0, skuId: 0, imgUrl: props.fallback, imgSort: 0, defaultImg: 1 }]
})

const current = computed(() => list.value[active.value]?.imgUrl ?? props.fallback)

// 切换 sku 时图片列表会变，选中项要回到第一张
watch(
  () => props.images,
  () => {
    active.value = 0
  },
)
</script>

<template>
  <div class="gallery">
    <div class="gallery__stage">
      <img :src="current" alt="商品主图" class="gallery__main" />
    </div>

    <div class="gallery__thumbs">
      <button
        v-for="(image, index) in list"
        :key="image.id || index"
        type="button"
        class="gallery__thumb"
        :class="{ 'is-active': index === active }"
        @mouseenter="active = index"
        @click="active = index"
      >
        <img :src="image.imgUrl" alt="" loading="lazy" />
      </button>
    </div>

    <div class="gallery__actions">
      <button type="button" class="gallery__action">☆ 收藏</button>
      <span class="gallery__divider">|</span>
      <button type="button" class="gallery__action">分享</button>
    </div>
  </div>
</template>

<style scoped>
.gallery {
  /* 详情页改成两列布局后，图库在左列里占满宽度（原来固定 420px 是给横向并排用的） */
  width: 100%;
}

.gallery__stage {
  display: flex;
  align-items: center;
  justify-content: center;
  /* 左列有 810px 宽，图片用 contain 居中，别把小图拉变形 */
  height: 460px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--white);
  overflow: hidden;
}

.gallery__main {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}

.gallery__thumbs {
  display: flex;
  gap: 8px;
  margin-top: 10px;
  overflow-x: auto;
  padding-bottom: 2px;
}

.gallery__thumb {
  flex: 0 0 auto;
  width: 56px;
  height: 56px;
  border: 2px solid transparent;
  border-radius: var(--radius-sm);
  background: var(--white);
  overflow: hidden;
  transition: border-color 0.2s;
}

.gallery__thumb img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.gallery__thumb:hover {
  border-color: var(--line-strong);
}

.gallery__thumb.is-active {
  border-color: var(--brand);
}

.gallery__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-3);
}

.gallery__action:hover {
  color: var(--brand);
}

.gallery__divider {
  color: var(--line-strong);
}
</style>
