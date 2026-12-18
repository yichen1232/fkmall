/**
 * 购物车类型
 *
 * 对齐 Java 侧：
 * - CartVo      com.fangkuai.fk.cart.vo.CartVo
 *   注意 countNum / countType / totalAmount / reduce / checkAll 都是**计算出来的 getter**，
 *   没有对应字段，但 Jackson 会按 getter 输出，所以 JSON 里有；反序列化时不用管。
 * - CartItemVo  com.fangkuai.fk.cart.vo.CartItemVo
 */
export interface CartItem {
  skuId: number
  /** 是否勾选（勾选的才计入合计） */
  check: boolean
  title: string
  image: string
  /** 销售属性，如 ["星河银","8GB+256GB"] */
  skuAttrValues: string[] | null
  price: number
  count: number
  /** 小计 = price * count，后端算好给的 */
  totalPrice: number
}

export interface Cart {
  items: CartItem[] | null
  /** 商品总件数（所有 item 的 count 之和） */
  countNum: number
  /** 商品种类数 */
  countType: number
  /** 已勾选商品合计（减掉优惠） */
  totalAmount: number
  /** 优惠金额 */
  reduce: number
  /** 是否全选（后端 isCheckAll） */
  checkAll: boolean
}
