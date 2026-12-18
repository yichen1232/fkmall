import http from './http'
import type { CouponCenterItem, MyCoupon, PageResult } from '@/types/coupon'

/**
 * 优惠券接口（C 端）
 *
 * 全部走 /api/coupon/** -> 网关 coupon_route -> fkmall-coupon
 * 会员身份由后端从 Redis session（FKMSESSION）里取，前端不传 memberId。
 */

interface CenterBody {
  code?: number
  msg?: string
  page?: PageResult<CouponCenterItem>
}

export interface CenterQuery {
  /** 不传 = 推荐（全部） */
  couponType?: number | null
  page?: number
  limit?: number
}

/** 领券中心列表（未登录也能看，只是不能领） */
export async function fetchCouponCenter(query: CenterQuery = {}): Promise<PageResult<CouponCenterItem>> {
  const { data } = await http.get<CenterBody>('/coupon/coupon/web/center', {
    params: {
      page: query.page ?? 1,
      limit: query.limit ?? 12,
      // 不传 couponType 时不要发空串：后端对空串会当成"筛 0"（MySQL 里 0 = '' 为真）
      couponType: query.couponType ?? undefined,
    },
  })
  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '加载优惠券失败')

  return data.page ?? { list: [], totalCount: 0, currPage: 1, pageSize: 12 }
}

/** 领券：成功无返回体，失败抛 Error（后端把业务校验的 message 直接放在 msg 里） */
export async function receiveCoupon(couponId: number): Promise<void> {
  const { data } = await http.post<{ code?: number; msg?: string }>(
    '/coupon/coupon/web/receive',
    null,
    { params: { couponId } },
  )
  const code = data?.code ?? 0
  if (code === 401) throw new Error('请先登录再领券')
  if (code !== 0) throw new Error(data?.msg || '领取失败')
}

/** 我的优惠券 */
export async function fetchMyCoupons(): Promise<MyCoupon[]> {
  const { data } = await http.get<{ code?: number; msg?: string; list?: MyCoupon[] }>(
    '/coupon/coupon/web/mine',
  )
  const code = data?.code ?? 0
  if (code === 401) throw new Error('请先登录')
  if (code !== 0) throw new Error(data?.msg || '加载我的优惠券失败')

  return data.list ?? []
}
