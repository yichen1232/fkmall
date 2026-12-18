<script setup lang="ts">
import { CHANNELS } from '@/mock/home'

/**
 * 频道广场（真京东首页首屏下面那排「新品首发 / 超级排行榜 / 电脑数码 / 京东京造」）
 * 纯展示楼层：4 张卡，左上角一个标题块，背景用商品图 + 渐变遮罩。
 * 等后台有了广告位接口，把 CHANNELS 换成 api 调用即可。
 */
</script>

<template>
  <section class="plaza container">
    <header class="plaza__head">
      <span class="plaza__rule" aria-hidden="true"></span>
      <h2 class="plaza__title">频道广场</h2>
      <span class="plaza__rule" aria-hidden="true"></span>
    </header>

    <ul class="plaza__grid">
      <li v-for="channel in CHANNELS" :key="channel.id" class="channel" :class="`channel--${channel.tone}`">
        <RouterLink :to="channel.link" class="channel__link">
          <img :src="channel.image" :alt="channel.title" class="channel__img" loading="lazy" />
          <div class="channel__mask"></div>
          <div class="channel__text">
            <p class="channel__title">{{ channel.title }}</p>
            <p class="channel__sub">{{ channel.sub }}</p>
          </div>
        </RouterLink>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.plaza {
  margin-top: 24px;
}

.plaza__head {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-bottom: 14px;
}

.plaza__title {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 2px;
  color: var(--brand);
}

/* 标题两侧的红色小横线，模仿京东那种装饰 */
.plaza__rule {
  position: relative;
  width: 42px;
  height: 1px;
  background: linear-gradient(90deg, transparent, var(--brand));
}

.plaza__rule:last-child {
  background: linear-gradient(90deg, var(--brand), transparent);
}

.plaza__grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.channel {
  border-radius: var(--radius);
  overflow: hidden;
  background: var(--white);
  box-shadow: var(--shadow-sm);
}

.channel__link {
  position: relative;
  display: block;
  height: 132px;
  overflow: hidden;
}

.channel__img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.5s ease;
}

.channel:hover .channel__img {
  transform: scale(1.06);
}

/* 左侧压一层渐变，保证左上的文字看得清 */
.channel__mask {
  position: absolute;
  inset: 0;
  background: linear-gradient(100deg, rgba(0, 0, 0, 0.62) 0%, rgba(0, 0, 0, 0.18) 55%, transparent 100%);
}

.channel__text {
  position: absolute;
  left: 18px;
  top: 22px;
  color: #fff;
}

.channel__title {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: 1px;
  text-shadow: 0 2px 6px rgba(0, 0, 0, 0.35);
}

.channel__sub {
  margin-top: 6px;
  font-size: 12px;
  opacity: 0.86;
}

/* 不同频道用不同色相，避免四张卡看起来一样 */
.channel--coral .channel__mask {
  background: linear-gradient(100deg, rgba(240, 69, 60, 0.85) 0%, rgba(240, 69, 60, 0.25) 60%, transparent 100%);
}

.channel--rose .channel__mask {
  background: linear-gradient(100deg, rgba(214, 51, 108, 0.85) 0%, rgba(214, 51, 108, 0.25) 60%, transparent 100%);
}

.channel--blue .channel__mask {
  background: linear-gradient(100deg, rgba(29, 111, 214, 0.85) 0%, rgba(29, 111, 214, 0.25) 60%, transparent 100%);
}

.channel--violet .channel__mask {
  background: linear-gradient(100deg, rgba(108, 76, 214, 0.85) 0%, rgba(108, 76, 214, 0.25) 60%, transparent 100%);
}
</style>
