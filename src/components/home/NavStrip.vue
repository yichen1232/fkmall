<script setup lang="ts">
import { NAV_LINKS } from '@/mock/home'

/**
 * 主导航（对应老页面 .header_form_nav）
 * 左边"全部商品分类"的宽度必须和下方左侧分类菜单一致（190px），否则视觉断档
 */
</script>

<template>
  <nav class="nav">
    <div class="container nav__inner">
      <!-- 全部分类页入口（原版 html/分类/index.html 那一页；老项目没做，Vue 版补上了） -->
      <RouterLink to="/category.html" class="nav__category">
        <span class="nav__category-icon" aria-hidden="true"><i></i><i></i><i></i></span>
        全部商品分类
      </RouterLink>

      <ul class="nav__links">
        <li v-for="link in NAV_LINKS" :key="link.to">
          <RouterLink :to="link.to" class="nav__link">
            {{ link.label }}
            <sup v-if="link.hot" class="nav__hot">HOT</sup>
          </RouterLink>
        </li>
      </ul>

      <span class="nav__tip">正品低价 · 品质保障</span>
    </div>
  </nav>
</template>

<style scoped>
.nav {
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--white);
  border-bottom: 1px solid var(--line);
}

.nav__inner {
  display: flex;
  align-items: center;
  height: 44px;
}

/* 全部分类入口：占 190px，和下方左侧分类菜单同宽，视觉上不错位 */
.nav__category {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: 0 0 190px;
  height: 44px;
  padding-left: 18px;
  font-size: 15px;
  font-weight: 600;
  color: var(--text);
  transition: color 0.2s;
}

.nav__category:hover {
  color: var(--brand);
}

.nav__category-icon {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.nav__category-icon i {
  display: block;
  width: 14px;
  height: 2px;
  border-radius: 1px;
  background: currentColor;
}

.nav__links {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  overflow: hidden;
}

.nav__link {
  position: relative;
  display: inline-flex;
  align-items: center;
  height: 30px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  font-size: 14px;
  color: var(--text);
  transition: color 0.2s, background 0.2s;
  white-space: nowrap;
}

.nav__link:hover {
  color: var(--brand);
  background: var(--brand-tint);
}

.nav__hot {
  margin-left: 2px;
  color: var(--brand);
  font-size: 9px;
  font-weight: 700;
  transform: translateY(-4px);
}

.nav__tip {
  flex: 0 0 auto;
  font-size: 12px;
  color: var(--text-3);
  letter-spacing: 1px;
}
</style>
