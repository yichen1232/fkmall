import http from './http'
import type { Cart, CartItem } from '@/types/cart'

/**
 * 购物车接口
 *
 * 路径：/api/cart/web/** -> Vite 代理剥掉 /api -> fkmall-cart 的 WebCartController
 *
 * 认人方式：FKMSESSION（登录用户）/ user-key Cookie（游客），
 * 所以代理里同样开了 cookieDomainRewrite，否则浏览器不会存后端下发的 Cookie。
 *
 * 写操作统一用 POST + params（后端是 @RequestParam），避免再定义一堆请求体 DTO。
 */
interface R {
  code?: number
  msg?: string
  item?: unknown
  countNum?: unknown
  countType?: unknown
}

function ensureOk(payload: R, fallback: string): R {
  const code = payload?.code ?? 0
  if (code !== 0) throw new Error(payload?.msg || fallback)
  return payload
}

export async function getCart(): Promise<Cart> {
  const { data } = await http.get<Cart>('/cart/web/list')
  return data
}

export async function getCartCount(): Promise<{ countNum: number; countType: number }> {
  const { data } = await http.get<R>('/cart/web/count')
  ensureOk(data, '查询购物车失败')
  return {
    countNum: Number(data.countNum ?? 0),
    countType: Number(data.countType ?? 0),
  }
}

export async function addToCart(skuId: number | string, num = 1): Promise<void> {
  const { data } = await http.post<R>('/cart/web/add', null, { params: { skuId, num } })
  ensureOk(data, '加入购物车失败')
}

export async function checkItem(skuId: number, checked: boolean): Promise<void> {
  const { data } = await http.post<R>('/cart/web/check', null, {
    params: { skuId, checked: checked ? 1 : 0 },
  })
  ensureOk(data, '勾选失败')
}

export async function checkAll(checked: boolean): Promise<void> {
  const { data } = await http.post<R>('/cart/web/checkAll', null, {
    params: { checked: checked ? 1 : 0 },
  })
  ensureOk(data, '全选失败')
}

export async function updateItemCount(skuId: number, num: number): Promise<void> {
  const { data } = await http.post<R>('/cart/web/count', null, { params: { skuId, num } })
  ensureOk(data, '修改数量失败')
}

export async function deleteItem(skuId: number): Promise<void> {
  const { data } = await http.post<R>('/cart/web/delete', null, { params: { skuId } })
  ensureOk(data, '删除失败')
}
