import http from './http'
import type { SeckillSessionGroup, SeckillSessionsResult, SeckillSku } from '@/types/seckill'

/**
 * 秒杀接口
 *
 * 列表：GET  /api/seckill/getCurrentSeckillSkus
 *   -> Vite 代理剥掉 /api -> fkmall-seckill 的老 SeckillController（本来就返回 JSON）
 *   -> 从 Redis 里取「当前时间所属场次」的商品
 *
 * 场次：GET  /api/seckill/seckill/web/sessions?days=2
 *   -> WebSeckillController.sessions（新加）
 *   -> 把未来 N 天内所有没结束的场次按时间分组返回，秒杀页顶部那排 tab 用它
 *
 * 抢购：POST /api/seckill/seckill/web/kill
 *   -> WebSeckillController.kill（新加的 JSON 包装，老 /kill 返回整页 HTML）
 */
export async function getCurrentSeckillSkus(): Promise<SeckillSku[]> {
  const { data } = await http.get<{ code?: number; data?: SeckillSku[]; msg?: string }>(
    '/seckill/getCurrentSeckillSkus',
  )
  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '获取秒杀商品失败')
  return data.data ?? []
}

export async function seckillKill(killId: string, key: string, num = 1): Promise<string> {  const { data } = await http.post<{ code?: number; msg?: string; orderSn?: string }>(
    '/seckill/seckill/web/kill',
    null,
    { params: { killId, key, num } },
  )
  const code = data?.code ?? 0
  if (code === 401) throw new Error('请先登录再抢购')
  if (code !== 0) throw new Error(data?.msg || '抢购失败')
  return String(data.orderSn ?? '')
}

/**
 * 秒杀场次列表（秒杀页顶部那排 tab）
 *
 * 后端：GET /api/seckill/seckill/web/sessions?days=2
 *   -> 剥掉 /api/seckill 后是 /seckill/web/sessions
 *   -> 数据来自 Redis 的 seckill:session:* + seckill:sku:，不查库
 *
 * 返回的 serverTime 用来校正客户端时钟：页面倒计时以它为准，
 * 否则用户电脑时间不准时，"距结束"会算成负数或者提前显示开抢。
 */
export async function fetchSeckillSessions(days = 2): Promise<SeckillSessionsResult> {
  const { data } = await http.get<{
    code?: number
    msg?: string
    serverTime?: number
    sessions?: SeckillSessionGroup[]
  }>('/seckill/seckill/web/sessions', { params: { days } })

  const code = data?.code ?? 0
  if (code !== 0) throw new Error(data?.msg || '获取秒杀场次失败')

  return {
    serverTime: Number(data.serverTime ?? Date.now()),
    sessions: data.sessions ?? [],
  }
}

/**
 * 手动预热（开发用）
 * 等价于 XXL-Job 的 seckillSkuUploadJobHandler：把未来 3 天的场次和商品写进 Redis。
 * 线上不要暴露给普通用户调用。
 */
export async function warmSeckillCache(): Promise<void> {
  await http.post('/seckill/seckill/web/warm')
}
