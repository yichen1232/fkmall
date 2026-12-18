import http from './http'
import type { SearchResult, SuggestResponse } from '@/types/search'

/**
 * 商品检索
 *
 * 后端接口：GET /api/search/web/list
 *   -> Vite 代理剥掉 /api（开发） -> fkmall-search 的 WebSearchController.list()
 *   -> mallSearchService.search(param)（和老 Thymeleaf 搜索页同一个方法）
 *
 * 参数必须用「重复 key」的形式传：
 *   brandId=1&brandId=2      而不是 brandId[]=1&brandId[]=2
 *   attrs=9_星河银&attrs=12_8GB+256GB
 * axios 默认把数组序列化成 brandId[]=...，Spring 的 List 绑定不认，所以这里手工拼 URLSearchParams。
 */
export async function searchProducts(query: Record<string, unknown>): Promise<SearchResult> {
  const params = new URLSearchParams()

  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === '') continue
    if (Array.isArray(value)) {
      for (const item of value) {
        if (item !== undefined && item !== null && item !== '') params.append(key, String(item))
      }
    } else {
      params.append(key, String(value))
    }
  }

  const { data } = await http.get<SearchResult>('/search/web/list', { params })
  return data
}

/* ======================= 搜索联想 / 热词 ======================= */

/**
 * 搜索联想（搜索框输入时的下拉）
 *
 * 后端：GET /api/search/web/suggest?keyword=手&limit=10
 *   -> fkmall-search 的 WebSearchController.suggest()
 *   -> SearchSuggestService.suggest()（Redis 前缀 ZSet，见 SearchSuggestConstant）
 *
 * 两个刻意的设计：
 *   1. **永远不抛错**：联想是每敲一个字都调的接口，任何异常都降级成空数组，
 *      由调用方决定"没有候选词就把面板关掉"，不能让用户看到报错提示。
 *   2. 空关键词直接返回空数组，不发请求。
 */
export async function fetchSuggest(keyword: string, limit = 10): Promise<string[]> {
  const word = keyword.trim()
  if (!word) return []

  try {
    const { data } = await http.get<SuggestResponse>('/search/web/suggest', {
      params: { keyword: word, limit },
    })
    return data?.list ?? []
  } catch {
    return []
  }
}

/**
 * 热词（搜索框下面那一排的兜底数据源）
 *
 * 后端：GET /api/search/web/hotwords?limit=6
 * 词库空/Redis 不可用时后端会返回内置词，所以这里正常也能拿到 6 个词；
 * 仍然 try/catch 一次，失败交给调用方用前端的兜底常量。
 */
export async function fetchHotWords(limit = 6): Promise<string[]> {
  try {
    const { data } = await http.get<SuggestResponse>('/search/web/hotwords', { params: { limit } })
    return data?.list ?? []
  } catch {
    return []
  }
}
