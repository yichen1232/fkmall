<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useCategoryStore } from '@/stores/category'

/**
 * 全部分类页（参考原版 html/分类/index.html 的版式）
 *
 * 原版这一页（京东「全部商品分类」）在老项目里没做过（老项目只有首页左栏的 hover 菜单），
 * 所以这里按原版结构补上：左侧一级分类竖排，右侧该一级分类下的二级分组 + 三级链接。
 *
 * 数据来源（和首页左栏同一份，全部来自数据库）：
 *   一级分类           GET /api/product/web/index/categories（没有则由 catalog 的 key 推导）
 *   二级 / 三级分类    GET /api/product/web/index/catalog（老接口 /index/catalog.json 兜底）
 * 所以分类名不需要手写，改库就跟着变。
 *
 * 交互：
 *   - 左侧点一级分类 → 右侧换内容，同时把 ?catalog1Id= 写进地址（可收藏 / 可前进后退）
 *   - 右侧点二级标题或三级链接 → 搜索页 /list.html?catalog2Id= / ?catalog3Id=
 */
const route = useRoute()
const router = useRouter()
const store = useCategoryStore()

/** 当前选中的一级分类 id */
const activeId = ref('')

const activeName = computed(
  () => store.level1.find((cat) => cat.catId === activeId.value)?.name ?? '全部商品分类',
)

/** 当前一级分类下的二级分组（每个分组带三级列表） */
const groups = computed(() => store.catalogOf(activeId.value))

const leafCount = computed(() =>
  groups.value.reduce((sum, group) => sum + group.catalog3List.length, 0),
)

const queryId = computed(() => {
  const raw = route.query.catalog1Id
  const value = Array.isArray(raw) ? raw[0] : raw
  return typeof value === 'string' ? value.trim() : ''
})

function select(catId: string) {
  if (activeId.value === catId) return
  activeId.value = catId
  // 只换 query，不新增历史（左侧来回点不会把浏览器后退栈塞满）
  router.replace({ path: route.path, query: { ...route.query, catalog1Id: catId } })
}

watch(queryId, (id) => {
  if (id && id !== activeId.value) activeId.value = id
})

onMounted(async () => {
  await store.load()
  const first = store.level1[0]?.catId ?? ''
  activeId.value = queryId.value || first
})
</script>

<template>
  <div class="category container">
    <header class="category__head">
      <h1 class="category__title">全部商品分类</h1>
      <p class="category__sub">
        共 {{ store.level1.length }} 个一级分类<template v-if="groups.length">
          · 当前「{{ activeName }}」有 {{ groups.length }} 个二级分类 / {{ leafCount }} 个三级分类</template>
      </p>
    </header>

    <div v-if="store.loading && !store.level1.length" class="panel card">
      <p class="panel__text">正在加载分类…</p>
    </div>

    <div v-else-if="store.error && !store.level1.length" class="panel card">
      <p class="panel__title">分类加载失败</p>
      <p class="panel__text">{{ store.error }}</p>
      <button type="button" class="btn-brand" @click="store.load()">重试</button>
    </div>

    <div v-else class="layout">
      <!-- 左侧一级分类 -->
      <aside class="side card">
        <p class="side__head">一级分类</p>
        <ul class="side__list">
          <li v-for="cat in store.level1" :key="cat.catId">
            <button
              type="button"
              class="side__item"
              :class="{ 'is-active': cat.catId === activeId }"
              @click="select(cat.catId)"
            >
              <span class="side__name">{{ cat.name }}</span>
              <span class="side__arrow" aria-hidden="true">›</span>
            </button>
          </li>
        </ul>
      </aside>

      <!-- 右侧二级 / 三级 -->
      <section class="main card">
        <header class="main__head">
          <h2 class="main__title">{{ activeName }}</h2>
          <RouterLink
            :to="{ path: '/list.html', query: { catalog1Id: activeId } }"
            class="main__all"
          >
            查看该分类下全部商品 ›
          </RouterLink>
        </header>

        <div v-if="groups.length" class="groups">
          <article v-for="group in groups" :key="group.id" class="group">
            <RouterLink
              class="group__title"
              :to="{ path: '/list.html', query: { catalog2Id: group.id } }"
            >
              {{ group.name }} ›
            </RouterLink>

            <p v-if="!group.catalog3List.length" class="group__empty">暂无三级分类</p>
            <div v-else class="group__links">
              <RouterLink
                v-for="leaf in group.catalog3List"
                :key="leaf.id"
                class="group__link"
                :to="{ path: '/list.html', query: { catalog3Id: leaf.id } }"
              >
                {{ leaf.name }}
              </RouterLink>
            </div>
          </article>
        </div>

        <p v-else class="main__empty">这个一级分类下暂时没有二级分类。</p>
      </section>
    </div>
  </div>
</template>

<style scoped>
.category {
  padding-top: 14px;
  padding-bottom: 40px;
}

.category__head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  height: 44px;
}

.category__title {
  font-size: 20px;
  font-weight: 700;
}

.category__sub {
  font-size: 12px;
  color: var(--text-3);
}

.layout {
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr);
  gap: 12px;
  margin-top: 10px;
}

/* 左侧一级分类 */
.side {
  align-self: start;
  overflow: hidden;
}

.side__head {
  padding: 12px 14px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
  background: var(--bg-soft);
  border-bottom: 1px solid var(--line);
}

.side__item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  height: 34px;
  padding: 0 14px;
  font-size: 13px;
  color: var(--text-2);
  text-align: left;
  background: transparent;
  cursor: pointer;
}

.side__item:hover {
  color: var(--brand);
  background: var(--brand-tint);
}

.side__item.is-active {
  color: var(--brand);
  font-weight: 600;
  background: var(--brand-tint);
  box-shadow: inset 3px 0 0 var(--brand);
}

.side__arrow {
  font-size: 12px;
  color: var(--text-3);
}

.side__item.is-active .side__arrow {
  color: var(--brand);
}

/* 右侧面板 */
.main {
  padding: 16px 20px 20px;
  min-height: 320px;
}

.main__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.main__title {
  font-size: 17px;
  font-weight: 700;
}

.main__all {
  font-size: 12px;
  color: var(--text-3);
}

.main__all:hover {
  color: var(--brand);
}

.groups {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 4px 24px;
  margin-top: 6px;
}

.group {
  padding: 12px 0;
  border-bottom: 1px dashed var(--line);
}

.group__title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}

.group__title:hover {
  color: var(--brand);
}

.group__links {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin-top: 8px;
}

.group__link {
  font-size: 12px;
  color: var(--text-3);
}

.group__link:hover {
  color: var(--brand);
}

.group__empty {
  margin-top: 8px;
  font-size: 12px;
  color: var(--text-3);
}

.main__empty {
  padding: 40px 0;
  font-size: 13px;
  color: var(--text-3);
  text-align: center;
}

/* 状态块 */
.panel {
  margin-top: 10px;
  padding: 48px 24px;
  text-align: center;
}

.panel__title {
  margin-bottom: 10px;
  font-size: 16px;
  font-weight: 600;
}

.panel__text {
  margin-bottom: 16px;
  font-size: 13px;
  color: var(--text-2);
}
</style>
