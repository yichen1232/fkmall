/**
 * 搜索页类型
 *
 * 严格对齐 Java 侧：
 * - SearchResult   com.fangkuai.fk.search.vo.SearchResult（含 4 个内部静态类）
 * - SkuEsModel     com.fangkuai.common.es.SkuEsModel（含内部类 Attrs）
 */

/** ES 里的商品文档 */
export interface SkuEsModel {
  skuId: number
  spuId: number
  /** 命中关键词时会带 <em> 高亮标签，渲染要用 v-html（和老页面 th:utext 一致） */
  skuTitle: string
  skuPrice: number
  skuImg: string
  saleCount: number
  hasStock: boolean
  hotScore: number
  brandId: number
  catalogId: number
  brandName: string
  brandImg: string
  catalogName: string
  attrs: EsAttr[]
}

export interface EsAttr {
  attrId: number
  attrName: string
  attrValue: string
}

export interface SearchBrand {
  brandId: number
  brandName: string
  brandImg: string
}

export interface SearchAttr {
  attrId: number
  attrName: string
  attrValue: string[]
}

export interface SearchCatalog {
  catalogId: number
  catalogName: string
}

/** 已选条件的"面包屑"项 */
export interface SearchNav {
  navName: string
  navValue: string
  link: string
}

/**
 * 联想 / 热词接口的返回
 *
 * 对应后端 WebSearchController（都是 R.ok().put("list", List<String>)）：
 *   GET /search/web/suggest?keyword=手
 *   GET /search/web/hotwords?limit=6
 */
export interface SuggestResponse {
  code?: number
  msg?: string
  list?: string[]
}

/** 最近搜索就是个纯字符串数组（存 localStorage，不落库） */
export type SearchHistory = string[]

export interface SearchResult {
  product: SkuEsModel[] | null
  pageNum: number
  total: number
  totalPages: number
  pageNavs: number[] | null
  brands: SearchBrand[] | null
  attrs: SearchAttr[] | null
  catalogs: SearchCatalog[] | null
  navs: SearchNav[] | null
}
