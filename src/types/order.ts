/**
 * 订单相关类型
 *
 * 对齐 Java 侧：
 * - OrderConfirmVo  com.fangkuai.fk.order.vo.OrderConfirmVo
 *   注意 count / total / payPrice 是**计算属性**（getter 里算的），JSON 里会带，反序列化不用管。
 * - OrderItemVo     com.fangkuai.fk.order.vo.OrderItemVo
 * - MemberAddressVo com.fangkuai.fk.order.vo.MemberAddressVo（和 member 模块的
 *   MemberReceiveAddressEntity 字段一致，会员地址列表也用这个结构）
 */
export interface OrderItem {
  skuId: number
  check: boolean
  title: string
  image: string
  skuAttrValues: string[] | null
  price: number
  count: number
  totalPrice: number
  /** 重量（kg），运费计算用，目前页面还没用上 */
  weight: number
}

export interface MemberAddress {
  id: number
  memberId: number
  name: string
  phone: string
  postCode: string | null
  province: string
  city: string
  region: string
  detailAddress: string
  areacode: string | null
  /** 1 = 默认地址 */
  defaultStatus: number | null
}

/** 结算页数据（OrderConfirmVo） */
export interface OrderConfirm {
  memberAddressVos: MemberAddress[] | null
  items: OrderItem[] | null
  /** skuId -> 是否有货 */
  stocks: Record<string, boolean> | null
  /** 可用积分（抵扣用，这一版不参与计算） */
  integration: number | null
  /** 防重复提交令牌（提交订单时要原样传回） */
  orderToken: string | null
  count: number
  total: number
  payPrice: number
  /** 购物车里的商品是否全部包邮：true 时运费由商家承担，页面显示 0 */
  allFreeShipping: boolean | null
}

/* ======================= 我的订单 ======================= */

/** 订单项（oms_order_item） */
export interface OrderItemRecord {
  id: number
  orderSn: string
  spuId: number | null
  spuName: string | null
  spuPic: string | null
  skuId: number
  skuName: string
  skuPic: string
  skuPrice: number
  skuQuantity: number
  /** 销售属性，形如 "8GB+256GB;星河银" */
  skuAttrsVals: string | null
  realAmount: number
}

/** 订单（oms_order，列表里带 orderItemEntityList） */
export interface OrderRecord {
  id: number
  orderSn: string
  memberId: number
  memberUsername: string | null
  /** 0 待付款 / 1 已付款 / 2 已发货 / 3 已完成 / 4 已取消 / 5 售后中 / 6 售后完成 */
  status: number
  totalAmount: number
  payAmount: number
  freightAmount: number
  /** 优惠拆项（都是 oms_order 上的字段，可能为 null） */
  couponAmount: number | null
  promotionAmount: number | null
  integrationAmount: number | null
  discountAmount: number | null
  payType: number | null
  createTime: string | null
  paymentTime: string | null
  deliveryTime: string | null
  receiverName: string | null
  receiverPhone: string | null
  receiverProvince: string | null
  receiverCity: string | null
  receiverRegion: string | null
  receiverDetailAddress: string | null
  note: string | null
  orderItemEntityList: OrderItemRecord[] | null
}
