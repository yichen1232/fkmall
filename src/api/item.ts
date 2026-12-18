import http from './http'
import type { CommentPage, CommentSummary, SkuItemVo } from '@/types/item'

/**
 * 商品详情
 *
 * 后端接口：GET /api/product/web/item/{skuId}
 *   -> Vite 代理剥掉 /api（开发） / 网关剥掉 /api（线上）
 *   -> fkmall-product 的 WebItemController.item()
 *   -> skuInfoService.item(skuId)（和老 Thymeleaf 详情页同一个方法）
 */
export async function getSkuItem(skuId: string | number): Promise<SkuItemVo> {
  const { data } = await http.get<SkuItemVo>(`/product/web/item/${skuId}`)
  return data
}

/**
 * 商品评价列表 + 汇总（详情页左列「买家评价」用）
 *
 * 后端接口：GET /api/product/web/comment/list?spuId=1&page=1&limit=5&star=5
 *   -> WebSpuCommentController.list()
 *   -> 只返回 show_status=1（审核通过）的评价，按时间倒序
 *   -> 返回 { code:0, page:{...}, summary:{total, goodRate, starCounts} }
 */
export async function getSpuComments(
  spuId: number | string,
  page = 1,
  limit = 5,
  star?: number,
): Promise<{ page: CommentPage; summary: CommentSummary }> {
  const params: Record<string, unknown> = { spuId, page, limit }
  if (star) params.star = star

  const { data } = await http.get<{
    code?: number
    msg?: string
    page?: CommentPage
    summary?: CommentSummary
  }>('/product/web/comment/list', { params })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '加载评价失败')

  return {
    page: data.page ?? { list: [], totalCount: 0, totalPage: 0, currPage: page, pageSize: limit },
    summary: data.summary ?? { total: 0, goodRate: 0, starCounts: {} },
  }
}
