/**
 * 秒杀类型
 *
 * 对齐 Java 侧：
 * - SeckillSkuRedisTo  com.fangkuai.fk.seckill.to.SeckillSkuRedisTo
 * - SkuInfoVo         com.fangkuai.fk.seckill.vo.SkuInfoVo
 */
export interface SeckillSkuInfo {
  skuId: number
  spuId: number
  skuName: string
  skuDefaultImg: string
  skuTitle: string
  skuSubtitle: string
  price: number
  saleCount: number
  /** 三级分类 id（秒杀页按它聚合出"分类"筛选条；后端 SkuInfoVo 里一直有这个字段） */
  catalogId?: number
}

export interface SeckillSku {
  promotionId: number
  promotionSessionId: number
  skuId: number
  seckillPrice: number
  /** 本场次该商品的总投放量 */
  seckillCount: number
  /** 每人限购件数 */
  seckillLimit: number
  seckillSort: number
  startTime: number
  endTime: number
  /** 抢购时要原样回传的随机码 */
  randomCode: string
  skuInfo: SeckillSkuInfo | null
}

/** 一个秒杀场次（对齐 Java 的 SeckillSessionGroupVo） */
export interface SeckillSessionGroup {
  sessionId: number
  /** 毫秒时间戳 */
  startTime: number
  endTime: number
  /** 服务端格式化好的时辰，如 "20:00"（前端不自己格式化，避免时区不一致） */
  label: string
  /** 后端算的状态；页面按本地时钟再算一次，到点自动从"即将开抢"变"进行中" */
  state: 'RUNNING' | 'UPCOMING' | 'ENDED'
  skus: SeckillSku[]
}

/** GET /api/seckill/seckill/web/sessions 的返回 */
export interface SeckillSessionsResult {
  /** 服务端当前时间（毫秒），用来校正客户端时钟偏差 */
  serverTime: number
  sessions: SeckillSessionGroup[]
}
