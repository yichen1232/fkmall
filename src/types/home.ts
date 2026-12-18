/**
 * 首页相关类型
 *
 * 这里的字段名和 Java 侧严格对齐，方便对照：
 * - CategoryLevel1 <- com.fangkuai.fk.product.entity.CategoryEntity（只取前端要用的字段）
 * - Catalog2 / Catalog3 <- com.fangkuai.fk.product.vo.Catelog2Vo / Catelog2Vo.Category3Vo
 * 改后端 VO 时这里必须同步，否则 TS 编译期发现不了（跨语言没有类型共享）
 */

/** 一级分类 */
export interface CategoryLevel1 {
  /** 对应 CategoryEntity.catId，后端序列化成 String（catalog.json 的 key） */
  catId: string
  name: string
}

/** 三级分类 */
export interface Catalog3 {
  /** 父级（二级）id */
  catalog2Id: string
  id: string
  name: string
}

/** 二级分类 */
export interface Catalog2 {
  /** 一级分类 id */
  catalog1Id: string
  id: string
  name: string
  catalog3List: Catalog3[]
}

/** 整个分类树：key 是一级分类 id */
export type Catalog = Record<string, Catalog2[]>

/** 轮播 */
export interface CarouselSlide {
  id: string
  image: string
  title: string
  link: string
}

/** 小广告位 */
export interface PromoItem {
  id: string
  image: string
  title: string
  link: string
}

/** 商品卡（首页楼层用，后续接搜索/商品服务时字段会更多） */
export interface GoodsCard {
  id: string
  title: string
  image: string
  price: number
  originPrice?: number
}

/** 秒杀商品：比普通商品多一个场次价 + 已售进度 */
export interface SeckillGoods extends GoodsCard {
  seckillPrice: number
  originPrice: number
  /** 已售百分比 0-100 */
  soldPercent: number
}

/** 快报/公告 */
export interface NewsItem {
  id: string
  text: string
  time: string
}

/** 服务宫格 */
export interface ServiceEntry {
  id: string
  label: string
  /** 圆形图标里的短字，1~2 个字 */
  short: string
  color: string
}

/** 信任/服务保障条 */
export interface TrustItem {
  id: string
  title: string
  desc: string
  short: string
}

/** 顶部导航链接 */
export interface NavLink {
  label: string
  to: string
  hot?: boolean
}

/** 频道广场卡片 */
export interface ChannelCard {
  id: string
  title: string
  sub: string
  image: string
  link: string
  /** 卡片主色调，决定左上角标题块的渐变 */
  tone: 'coral' | 'rose' | 'blue' | 'violet'
}
