import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import {
  addToCart as addToCartApi,
  checkItem as checkItemApi,
  checkAll as checkAllApi,
  deleteItem,
  getCart,
  getCartCount,
  updateItemCount,
} from '@/api/cart'
import type { Cart } from '@/types/cart'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 购物车 store
 *
 * 目的：顶栏角标、购物车页、详情页"加入购物车"三处共享同一份数据，
 * 避免各组件各自请求、各自维护计数导致角标和列表对不上。
 *
 * 真数据在 cart 服务的 Redis Hash 里，这里只是副本；
 * 每次写操作后都会重新拉一遍，保证以后端为准（勾选合计是后端算的，前端不重算）。
 */
export const useCartStore = defineStore('cart', () => {
  const cart = ref<Cart | null>(null)
  /** 顶栏角标单独存，因为轻量接口只返回件数，不代表拉过整辆车 */
  const headerCount = ref(0)
  const loading = ref(false)
  const error = ref('')

  const items = computed(() => cart.value?.items ?? [])
  const countNum = computed(() => cart.value?.countNum ?? 0)
  const countType = computed(() => cart.value?.countType ?? 0)
  const totalAmount = computed(() => cart.value?.totalAmount ?? 0)
  const isEmpty = computed(() => items.value.length === 0)
  const checkAll = computed(() => cart.value?.checkAll ?? false)

  /** 拉整辆车（购物车页用），顺便同步角标 */
  async function fetchCart() {
    loading.value = true
    error.value = ''
    try {
      cart.value = await getCart()
      headerCount.value = cart.value?.countNum ?? 0
    } catch (e) {
      error.value = friendlyError(e, '购物车加载失败')
      cart.value = null
    } finally {
      loading.value = false
    }
  }

  /** 只刷角标（顶栏用：登录后、加购后调一次，不拉整辆车） */
  async function refreshCount() {
    try {
      const { countNum: num } = await getCartCount()
      headerCount.value = num
    } catch {
      // 角标失败不影响页面
    }
  }

  async function add(skuId: number | string, num = 1) {
    await addToCartApi(skuId, num)
    await fetchCart()
  }

  async function changeCount(skuId: number, num: number) {
    await updateItemCount(skuId, num)
    await fetchCart()
  }

  async function toggleCheck(skuId: number, checked: boolean) {
    await checkItemApi(skuId, checked)
    await fetchCart()
  }

  async function toggleCheckAll(checked: boolean) {
    await checkAllApi(checked)
    await fetchCart()
  }

  async function remove(skuId: number) {
    await deleteItem(skuId)
    await fetchCart()
  }

  return {
    cart,
    headerCount,
    items,
    loading,
    error,
    countNum,
    countType,
    totalAmount,
    isEmpty,
    checkAll,
    fetchCart,
    refreshCount,
    add,
    changeCount,
    toggleCheck,
    toggleCheckAll,
    remove,
  }
})
