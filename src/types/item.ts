/**
 * 商品详情页类型
 *
 * 严格对齐 Java 侧（改后端 VO 时必须同步改这里，跨语言没有类型共享）：
 * - SkuItemVo          com.fangkuai.fk.product.vo.SkuItemVo
 * - SkuInfoEntity      com.fangkuai.fk.product.entity.SkuInfoEntity
 * - SkuImagesEntity    com.fangkuai.fk.product.entity.SkuImagesEntity
 * - SkuItemSaleAttrVo  com.fangkuai.fk.product.vo.SkuItemSaleAttrVo
 * - AttrValueWithSkuIdVo / SpuItemAttrGroupVo / Attr / SpuInfoDescEntity / SeckillSkuVo
 */

/** pms_sku_info */
export interface SkuInfo {
  skuId: number
  spuId: number
  skuName: string
  skuDesc: string
  catalogId: number
  brandId: number
  skuDefaultImg: string
  skuTitle: string
  skuSubtitle: string
  /** BigDecimal 序列化成数字 */
  price: number
  saleCount: number
}

/** pms_sku_images */
export interface SkuImage {
  id: number
  skuId: number
  imgUrl: string
  imgSort: number
  /** 1 = 默认图 */
  defaultImg: number
}

/** 一个销售属性值 + 它出现在哪些 sku 里（逗号分隔的 skuId 串） */
export interface AttrValueWithSkuId {
  attrValue: string
  skuIds: string
}

/** 销售属性组：颜色 / 版本 … */
export interface SkuItemSaleAttr {
  attrId: number
  attrName: string
  attrValues: AttrValueWithSkuId[]
}

/** 规格参数的一项 */
export interface AttrItem {
  attrId: number
  attrName: string
  attrValue: string
}

/** 规格参数分组 */
export interface AttrGroup {
  groupName: string
  attrs: AttrItem[]
}

/** 图文详情：decript 是逗号分隔的图片 URL 串（和老模板 listSplit(decript, ',') 一致） */
export interface SpuDesc {
  spuId: number
  decript: string
}

/** 秒杀信息（秒杀服务没起时为 null） */
export interface SeckillInfo {
  promotionId: number
  promotionSessionId: number
  skuId: number
  seckillPrice: number
  seckillCount: number
  seckillLimit: number
  seckillSort: number
  startTime: number
  endTime: number
  randomCode: string
}

/** 详情页一把梭的 VO */
export interface SkuItemVo {
  info: SkuInfo | null
  hasStock: boolean
  images: SkuImage[] | null
  saleAttr: SkuItemSaleAttr[] | null
  desc: SpuDesc | null
  groupAttrs: AttrGroup[] | null
  seckillSkuVo: SeckillInfo | null
}

/**
 * 商品评价（pms_spu_comment，对齐 Java 的 SpuCommentEntity）
 *
 * 只包含 C 端展示字段：会员 IP 后端已经置空，showStatus 也只在后端用。
 */
export interface SpuComment {
  id: number
  skuId: number
  spuId: number
  spuName: string
  memberNickName: string
  /** 星级 1~5 */
  star: number
  createTime: string
  /** 购买时选的规格，如 "星河银 8GB+256GB" */
  spuAttributes: string | null
  likesCount: number
  replyCount: number
  /** JSON 串：[{"type":"image","url":"..."}]，前端要解析，不能直接当图片地址用 */
  resources: string | null
  content: string
  memberIcon: string | null
  commentType: number
}

/** 评价分页（PageUtils 那套） */
export interface CommentPage {
  list: SpuComment[]
  totalCount: number
  totalPage: number
  currPage: number
  pageSize: number
}

/** 评价汇总：好评率 + 1~5 星各多少条 */
export interface CommentSummary {
  total: number
  /** 好评率（star >= 4 的占比），0~100 的整数 */
  goodRate: number
  starCounts: Record<string, number>
}
