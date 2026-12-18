import http from './http'
import type { MemberAddress, OrderConfirm, OrderItemRecord, OrderRecord } from '@/types/order'

/**
 * 订单确认页接口
 *
 * 路径：/api/order/web/confirm -> Vite 代理剥掉 /api -> fkmall-order 的 WebOrderController
 *
 * 能不能拿到数据取决于三个服务：
 *   cart(已勾选商品) + member(收货地址) + ware(库存)
 * 另外它要求已登录（order 的 LoginUserInterceptor 在 /** 上，未登录会 302 到登录页）。
 */
export async function getOrderConfirm(): Promise<OrderConfirm> {
  const { data } = await http.get<OrderConfirm>('/order/web/confirm')
  return data
}

/* ======================= 我的订单 ======================= */

/**
 * 我的订单列表
 *
 * 直接复用订单服务已有的老接口，**没有新增后端代码**：
 *   GET /order/order/listWithItem?page=1&limit=10
 *   -> OrderController.listWithItem -> orderService.queryPageWithItem(params)
 *   -> 按 ThreadLocal 里的登录会员过滤（member_id = 当前登录用户），并给每单塞了 orderItemEntityList
 *
 * 参数名是 renren 那套分页约定：page / limit（不是 pageNum / pageSize）。
 */
export interface MyOrderPage {
  list: OrderRecord[]
  totalCount: number
  totalPage: number
  currPage: number
  pageSize: number
}

export async function listMyOrders(pageNum = 1, pageSize = 5, status?: number): Promise<MyOrderPage> {
  const { data } = await http.get<{
    code?: number
    msg?: string
    page?: MyOrderPage
  }>('/order/order/listWithItem', {
    // 参数名是 renren 那套分页约定：page / limit；
    // status 是后端 queryPageWithItem 里可选的状态筛选（0 待付款 / 1 已付款 / 4 已取消）
    params: { page: pageNum, limit: pageSize, status },
  })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '获取订单失败')

  const page = data.page
  return {
    list: page?.list ?? [],
    totalCount: Number(page?.totalCount ?? 0),
    totalPage: Number(page?.totalPage ?? 0),
    currPage: Number(page?.currPage ?? pageNum),
    pageSize: Number(page?.pageSize ?? pageSize),
  }
}

/**
 * 订单详情（订单 + 订单项）
 *
 * 后端会校验归属（order.memberId == 登录会员 id），不是本人的订单返回 403。
 * 老的后台接口 `/order/order/info/{id}` 按主键查、没有归属校验，C 端不能用。
 */
export async function getOrderDetail(orderSn: string): Promise<{ order: OrderRecord; items: OrderItemRecord[] }> {
  const { data } = await http.get<{
    code?: number
    msg?: string
    order?: OrderRecord
    items?: OrderItemRecord[]
  }>(`/order/web/detail/${orderSn}`)

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '获取订单详情失败')
  if (!data.order) throw new Error('订单不存在')

  return { order: data.order, items: data.items ?? [] }
}

/**
 * 取消订单（C 端）
 *
 * 后端：POST /api/order/web/cancel?orderSn=xxx
 *   -> WebOrderController.cancel -> OrderService.cancelByMember
 *   -> 只能取消自己的「待付款(0)」订单；成功后状态变 4（已取消）并发 MQ 释放锁定库存
 *
 * 失败码：401 未登录 / 404 订单不存在 / 403 不是本人 / 409 状态不允许 —— 后端 msg 里已经是人话，直接抛给页面。
 */
export async function cancelOrder(orderSn: string): Promise<void> {
  const { data } = await http.post<{ code?: number; msg?: string }>('/order/web/cancel', null, {
    params: { orderSn },
  })
  const code = data?.code ?? 0
  if (code === 401) throw new Error('请先登录')
  if (code !== 0) throw new Error(data?.msg || '取消订单失败')
}

/* ======================= 运费 / 提交订单 ======================= */

/**
 * 查运费（ware 服务算：手机号最后一位）
 *
 * 为什么前端要自己查：订单服务提交时校验 `payPrice == 商品总额 + 运费`，
 * 而 confirm 返回的 payPrice 只含商品总额。不查运费 → 只要运费非 0 就必然价格校验失败。
 */
export async function getFare(addrId: number): Promise<number> {
  try {
    const { data } = await http.get<{ code?: number; data?: { fare?: number } }>(
      '/ware/wareinfo/fare',
      { params: { addrId } },
    )
    if ((data?.code ?? 0) !== 0) return 0
    return Number(data.data?.fare ?? 0)
  } catch {
    // 运费查不到就按 0 处理，后面 submit 会因为金额不符而报错，报错信息会提示刷新
    return 0
  }
}

export interface SubmitOrderPayload {
  addrId: number
  /** 必须等于 商品总额 + 运费，后端会校验 */
  payPrice: number
  orderToken: string
  payType?: number
  remarks?: string
}

export interface SubmitOrderResult {
  orderSn: string
  payAmount: number
  totalAmount: number
  freightAmount: number
}

/** 提交订单：成功返回订单号；失败按后端 code 抛错（1 令牌失效 / 2 价格不符 / 3 库存不足 / 4 无地址） */
export async function submitOrder(payload: SubmitOrderPayload): Promise<SubmitOrderResult> {
  const { data } = await http.post<{
    code?: number
    msg?: string
    orderSn?: string
    payAmount?: number
    totalAmount?: number
    freightAmount?: number
  }>('/order/web/submit', null, {
    params: {
      addrId: payload.addrId,
      payPrice: payload.payPrice,
      orderToken: payload.orderToken,
      payType: payload.payType ?? 1,
      remarks: payload.remarks,
    },
  })

  const code = data?.code ?? 0
  if (code !== 0) {
    throw new Error(data?.msg || `下单失败（code=${code}）`)
  }

  return {
    orderSn: String(data.orderSn ?? ''),
    payAmount: Number(data.payAmount ?? 0),
    totalAmount: Number(data.totalAmount ?? 0),
    freightAmount: Number(data.freightAmount ?? 0),
  }
}

/* ======================= 收货地址 ======================= */

interface AddressResponse {
  code?: number
  msg?: string
  addresses?: MemberAddress[]
}

function ensureOk(payload: AddressResponse, fallback: string): MemberAddress[] {
  const code = payload?.code ?? 0
  if (code === 401) throw new Error('请先登录')
  if (code !== 0) throw new Error(payload?.msg || fallback)
  return payload.addresses ?? []
}

export async function listAddresses(): Promise<MemberAddress[]> {
  const { data } = await http.get<AddressResponse>('/member/web/address/list')
  return ensureOk(data, '获取收货地址失败')
}

export interface AddressPayload {
  name: string
  phone: string
  province: string
  city: string
  region: string
  detailAddress: string
  /** 区县 adcode（省市区选择器给的），存 ums_member_receive_address.areacode */
  areacode?: string
  defaultStatus?: number
}

export async function addAddress(payload: AddressPayload): Promise<MemberAddress[]> {
  const { data } = await http.post<AddressResponse>('/member/web/address/add', payload)
  return ensureOk(data, '保存地址失败')
}

/* ======================= 支付（模拟） ======================= */

export interface PayInfo {
  orderSn: string
  payAmount: number
  /** 0=待付款 1=已付款 4=已取消 */
  status: number
  paid: boolean
  createTime: string | null
}

export async function getPayInfo(orderSn: string): Promise<PayInfo> {
  const { data } = await http.get<{
    code?: number
    msg?: string
    orderSn?: string
    payAmount?: number
    status?: number
    paid?: boolean
    createTime?: string
  }>(`/order/web/pay/${orderSn}`)

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '查询支付信息失败')

  return {
    orderSn: String(data.orderSn ?? orderSn),
    payAmount: Number(data.payAmount ?? 0),
    status: Number(data.status ?? 0),
    paid: Boolean(data.paid),
    createTime: data.createTime ?? null,
  }
}

/**
 * 模拟支付成功
 *
 * 后端拿到 orderSn 后构造一个和支付宝异步通知同构的 PayAsyncVo，
 * 走 orderService.handlePayResult(...)：写 oms_payment_info 流水 + 把订单改成"已付款"。
 * 所以这里验证的是真实回调那段业务逻辑，等接了支付宝沙箱只要换"谁来喂这个 PayAsyncVo"。
 */
export async function mockPay(orderSn: string): Promise<{ orderSn: string; tradeNo: string; status: number }> {
  const { data } = await http.post<{
    code?: number
    msg?: string
    orderSn?: string
    tradeNo?: string
    status?: number
  }>('/order/web/pay/mock', null, { params: { orderSn } })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '支付失败')

  return {
    orderSn: String(data.orderSn ?? orderSn),
    tradeNo: String(data.tradeNo ?? ''),
    status: Number(data.status ?? 0),
  }
}

/* ======================= 支付结果（支付宝同步跳回） ======================= */

export interface PayResult {
  orderSn: string
  paid: boolean
  status: number | null
  payAmount: number | null
  tradeNo: string | null
  tip: string | null
}

/**
 * 查询支付结果
 *
 * 支付宝付完款同步跳回只带参数（out_trade_no / trade_no / total_amount），
 * 而异步 notify 又到不了 127.0.0.1，所以由后端主动查一次支付宝
 * （alipay.trade.query）并顺手把订单改成已付款；前端只负责展示。
 */
export async function getPayResult(orderSn: string): Promise<PayResult> {
  const { data } = await http.get<{
    code?: number
    msg?: string
    orderSn?: string
    paid?: boolean
    status?: number | null
    payAmount?: number | null
    tradeNo?: string | null
    tip?: string | null
  }>('/order/web/payResult', { params: { out_trade_no: orderSn } })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '查询支付结果失败')

  // 未登录时后端拦截器会返回登录页 HTML（不是 JSON），axios 拿到的就是字符串
  if (typeof (data as unknown) === 'string') {
    throw new Error('登录状态已失效，请重新登录后再查看支付结果')
  }

  return {
    orderSn: String(data.orderSn ?? orderSn),
    paid: Boolean(data.paid),
    status: data.status ?? null,
    payAmount: data.payAmount ?? null,
    tradeNo: data.tradeNo ?? null,
    tip: data.tip ?? null,
  }
}
