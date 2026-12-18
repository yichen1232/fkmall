<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

import type { CarouselSlide } from '@/types/home'

/**
 * 轮播（老页面用 jQuery 版 swiper-3.4.2，这里自己写一个）
 * 为什么不再引 swiper：只有"淡入淡出 + 自动播放 + 圆点"三个需求，
 * 自己写不到 40 行，省一个依赖，也不用处理 swiper 版本 API 差异。
 */
const props = defineProps<{ slides: CarouselSlide[] }>()

const AUTOPLAY_MS = 4000

const index = ref(0)
let timer: number | undefined

function go(target: number) {
  const total = props.slides.length
  if (total === 0) return
  index.value = (target + total) % total
}

function next() {
  go(index.value + 1)
}

function prev() {
  go(index.value - 1)
}

function play() {
  stop()
  timer = window.setInterval(next, AUTOPLAY_MS)
}

function stop() {
  if (timer !== undefined) {
    window.clearInterval(timer)
    timer = undefined
  }
}

onMounted(play)
onBeforeUnmount(stop)
</script>

<template>
  <div class="swiper" @mouseenter="stop" @mouseleave="play">
    <RouterLink
      v-for="(slide, i) in slides"
      :key="slide.id"
      :to="slide.link"
      class="swiper__slide"
      :class="{ 'is-active': i === index }"
      :aria-hidden="i !== index"
    >
      <img :src="slide.image" :alt="slide.title" class="swiper__img" loading="lazy" />
      <span class="swiper__caption">{{ slide.title }}</span>
    </RouterLink>

    <button class="swiper__arrow swiper__arrow--prev" type="button" aria-label="上一张" @click="prev">
      ‹
    </button>
    <button class="swiper__arrow swiper__arrow--next" type="button" aria-label="下一张" @click="next">
      ›
    </button>

    <div class="swiper__dots">
      <button
        v-for="(slide, i) in slides"
        :key="slide.id"
        type="button"
        class="swiper__dot"
        :class="{ 'is-active': i === index }"
        :aria-label="`第 ${i + 1} 张`"
        @click="go(i)"
      ></button>
    </div>
  </div>
</template>

<style scoped>
.swiper {
  position: relative;
  height: 380px;
  border-radius: var(--radius);
  overflow: hidden;
  background: #d9dde3;
}

.swiper__slide {
  position: absolute;
  inset: 0;
  opacity: 0;
  transition: opacity 0.5s ease;
  pointer-events: none;
}

.swiper__slide.is-active {
  opacity: 1;
  pointer-events: auto;
}

.swiper__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.swiper__caption {
  position: absolute;
  left: 0;
  bottom: 0;
  right: 0;
  padding: 10px 16px;
  color: #fff;
  font-size: 13px;
  background: linear-gradient(transparent, rgba(0, 0, 0, 0.45));
}

.swiper__arrow {
  position: absolute;
  top: 50%;
  z-index: 3;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 46px;
  margin-top: -23px;
  background: rgba(0, 0, 0, 0.22);
  color: #fff;
  font-size: 24px;
  line-height: 1;
  opacity: 0;
  transition: opacity 0.2s, background 0.2s;
}

.swiper:hover .swiper__arrow {
  opacity: 1;
}

.swiper__arrow:hover {
  background: rgba(0, 0, 0, 0.45);
}

.swiper__arrow--prev {
  left: 0;
  border-radius: 0 4px 4px 0;
}

.swiper__arrow--next {
  right: 0;
  border-radius: 4px 0 0 4px;
}

.swiper__dots {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 12px;
  z-index: 3;
  display: flex;
  justify-content: center;
  gap: 8px;
}

.swiper__dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.55);
  transition: width 0.25s, background 0.25s;
}

.swiper__dot.is-active {
  width: 20px;
  border-radius: 4px;
  background: #fff;
}
</style>
