import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { getCatalog, getLevel1Categories } from '@/api/home'
import type { Catalog, Catalog2, CategoryLevel1 } from '@/types/home'

/**
 * 分类 store
 *
 * 为什么放 store 而不是每个组件各拉一次：
 *   1. 左侧菜单要一级分类，hover 面板要二/三级分类，两个组件共享同一份数据；
 *   2. catalog 全量约 75KB，只应该请求一次；
 *   3. hover 时按 catalog1Id 取值必须是 O(1)，不能每次都发请求。
 */
export const useCategoryStore = defineStore('category', () => {
  const catalog = ref<Catalog>({})
  const level1 = ref<CategoryLevel1[]>([])
  const loading = ref(false)
  const loaded = ref(false)
  const error = ref('')

  /** 全量加载（幂等：并发调用只会真的请求一次） */
  async function load() {
    if (loaded.value || loading.value) return
    loading.value = true
    error.value = ''
    try {
      catalog.value = await getCatalog()
      level1.value = await getLevel1Categories(catalog.value)
      loaded.value = level1.value.length > 0
      if (!loaded.value) {
        error.value = '分类数据为空，请检查商品服务或 /mock/catalog.json'
      }
    } catch (e) {
      error.value = e instanceof Error ? e.message : '分类加载失败'
    } finally {
      loading.value = false
    }
  }

  /** 取某个一级分类下的二级分类（hover 面板用） */
  function catalogOf(catId: string): Catalog2[] {
    return catalog.value[catId] ?? []
  }

  /** 分类总数，用于"全部商品分类"角标、调试信息 */
  const level2Count = computed(() =>
    Object.values(catalog.value).reduce((sum, list) => sum + list.length, 0),
  )

  return { catalog, level1, loading, loaded, error, load, catalogOf, level2Count }
})
