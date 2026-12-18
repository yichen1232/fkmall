/** 领券中心的一张券（对应后端 CouponCenterVo） */
export interface CouponCenterItem {
  couponId: number
  couponName: string
  couponImg: string | null
  /** 0 全场赠券 / 1 会员赠券 / 2 购物赠券 / 3 注册赠券 */
  couponType: number | null
  /** 面额 */
  amount: number | null
  /** 使用门槛：满多少可用 */
  minPoint: number | null
  perLimit: number | null
  publishCount: number | null
  receiveCount: number | null
  /** 剩余可领 */
  remainCount: number
  /** 我已领张数 */
  myReceived: number
  memberLevel: number | null
  /** 可以领取的时间窗（后端返回 ISO 字符串） */
  enableStartTime: string | null
  enableEndTime: string | null
  /** 券的生效时间 */
  startTime: string | null
  endTime: string | null
  /** 0 可领 / 1 未开始 / 2 已抢光 / 3 已达本人限领 */
  status: number
  statusText: string
}

/** 我的优惠券（对应后端 MyCouponVo） */
export interface MyCoupon {
  historyId: number
  couponId: number
  couponName: string | null
  couponImg: string | null
  amount: number | null
  minPoint: number | null
  getType: number | null
  /** 0 未使用 / 1 已使用 / 2 已过期 */
  useType: number | null
  createTime: string | null
  useTime: string | null
  startTime: string | null
  endTime: string | null
  memberLevel: number | null
}

/** 后端 PageUtils 的形状 */
export interface PageResult<T> {
  list: T[]
  totalCount: number
  currPage: number
  pageSize: number
}
