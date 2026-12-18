<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'

import { CATEGORY_MENU_GROUPS, LEVEL1_NAMES } from '@/mock/home'
import { useCategoryStore } from '@/stores/category'
import type { Catalog2 } from '@/types/home'

/**
 * 左侧商品分类菜单 + hover 展开的二级/三级面板
 *
 * 版式参考真京东首页：左侧不是 21 行一一对应，而是把语义相近的一级分类并成一行
 * （手机 / 数码、钟表 / 珠宝 …），一行里多个分类用 " / " 连接。
 *
 * 数据链路：
 *   一级分类 store.level1            <- /api/product/web/index/categories（未实现时由 catalog 推导）
 *   二/三级分类 store.catalogOf(id)  <- /index/catalog.json 或 /mock/catalog.json
 *
 * 关键点：行标签里的文字**全部来自数据库真名**（多 id 用 " / " 拼接），
 * 分组配置 CATEGORY_MENU_GROUPS 里只有 id，不写任何名字，避免"手写分类名写错"。
 */
const store = useCategoryStore()

/** 当前 hover 的行（-1 = 没有） */
const activeIndex = ref(-1)

/** 行数据：id 分组 + 由真名拼出来的标签 */
const rows = computed(() =>
  CATEGORY_MENU_GROUPS.map((ids) => ({
    ids,
    label: ids
      .map((id) => {
        const hit = store.level1.find((cat) => cat.catId === id)
        return hit?.name ?? LEVEL1_NAMES[id] ?? `分类 ${id}`
      })
      .join(' / '),
  })),
)

/** 当前行要展开的二级分类（一行可能对应多个一级分类，取并集） */
const activeGroups = computed<Catalog2[]>(() => {
  const row = rows.value[activeIndex.value]
  if (!row) return []
  return row.ids.flatMap((id) => store.catalogOf(id))
})

onMounted(() => store.load())
</script>

<template>
  <nav class="menu" @mouseleave="activeIndex = -1">
    <ul class="menu__list">
      <li
        v-for="(row, index) in rows"
        :key="row.ids.join('-')"
        class="menu__item"
        :class="{ 'is-active': activeIndex === index }"
        @mouseenter="activeIndex = index"
        @focusin="activeIndex = index"
      >
        <RouterLink
          :to="{ path: '/list.html', query: { catalog1Id: row.ids.join(',') } }"
          class="menu__link"
          :title="row.label"
        >
          <span class="menu__name">{{ row.label }}</span>
          <span class="menu__arrow" aria-hidden="true">›</span>
        </RouterLink>

        <!-- 二级 / 三级面板 -->
        <div v-if="activeIndex === index" class="flyout">
          <div v-if="activeGroups.length" class="flyout__grid">
            <div v-for="group in activeGroups" :key="group.id" class="flyout__group">
              <RouterLink
                class="flyout__title"
                :to="{ path: '/list.html', query: { catalog2Id: group.id } }"
              >
                {{ group.name }} ›
              </RouterLink>
              <div class="flyout__links">
                <RouterLink
                  v-for="leaf in group.catalog3List"
                  :key="leaf.id"
                  class="flyout__link"
                  :to="{ path: '/list.html', query: { catalog3Id: leaf.id } }"
                >
                  {{ leaf.name }}
                </RouterLink>
              </div>
            </div>
          </div>
          <p v-else class="flyout__empty">
            {{ store.loading ? '分类加载中…' : '该类目暂无子分类' }}
          </p>
        </div>
      </li>
    </ul>

    <p v-if="store.error && !store.level1.length" class="menu__status">{{ store.error }}</p>
  </nav>
</template>

<style scoped>
.menu {
  position: relative;
  z-index: 60;
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 6px 0;
  border-radius: var(--radius);
  background: rgba(255, 255, 255, 0.92);
  box-shadow: var(--shadow-sm);
  backdrop-filter: blur(6px);
}

/* 行数不固定，靠 flex 自动均分高度，永远填满 520 的首屏高度 */
.menu__list {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
}

.menu__item {
  position: relative;
  flex: 1 1 0;
  min-height: 0;
}

.menu__link {
  display: flex;
  align-items: center;
  gap: 4px;
  height: 100%;
  padding: 0 12px 0 14px;
  font-size: 13px;
  color: var(--text);
  transition: background 0.15s, color 0.15s;
}

.menu__item.is-active .menu__link {
  background: var(--brand);
  color: #fff;
}

.menu__name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu__arrow {
  flex: 0 0 auto;
  font-size: 13px;
  color: var(--text-3);
}

.menu__item.is-active .menu__arrow {
  color: rgba(255, 255, 255, 0.8);
}

.menu__status {
  padding: 8px 14px;
  font-size: 12px;
  color: var(--brand);
}

/* ---------- 展开面板 ---------- */
.flyout {
  position: absolute;
  top: 0;
  left: 100%;
  z-index: 70;
  width: 990px;
  min-height: 240px;
  padding: 18px 24px;
  border-radius: 0 var(--radius) var(--radius);
  background: var(--white);
  box-shadow: var(--shadow-md);
}

.flyout__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px 28px;
}

.flyout__group {
  min-width: 0;
}

.flyout__title {
  display: inline-block;
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  border-bottom: 2px solid transparent;
}

.flyout__title:hover {
  color: var(--brand);
  border-bottom-color: var(--brand);
}

.flyout__links {
  display: flex;
  flex-wrap: wrap;
  gap: 2px 12px;
}

.flyout__link {
  font-size: 12px;
  color: var(--text-2);
  transition: color 0.15s;
}

.flyout__link:hover {
  color: var(--brand);
}

.flyout__empty {
  padding: 10px 0;
  font-size: 13px;
  color: var(--text-3);
}
</style>
