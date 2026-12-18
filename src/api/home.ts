import http from './http'
import { LEVEL1_NAMES } from '@/mock/home'
import type { Catalog, CategoryLevel1 } from '@/types/home'

/**
 * 首页分类数据
 *
 * 现在的后端（fkmall，Thymeleaf 版本）只提供了：
 *   1) 服务端渲染进 index.html 的 ${Categories}（一级分类，前端拿不到）
 *   2) GET /index/catalog.json        （二 / 三级分类，JSON）
 *
 * 所以这里做成「三级数据源」：
 *   1. /api/product/web/index/catalog   —— 新增的 BFF 接口，还没写
 *   2. /index/catalog.json              —— 老接口，商品服务起来就能用
 *   3. /mock/catalog.json               —— 本地快照（真实数据，离线开发用）
 *
 * 后端加了 WebHomeController 之后，第 1 个来源自动生效，本文件不用改。
 */

/** 依次尝试多个 URL，第一个成功且非空的结果胜出 */
async function tryJson<T>(urls: string[]): Promise<T | null> {
  for (const url of urls) {
    try {
      const { data } = await http.get<T>(url)
      if (data && Object.keys(data as object).length > 0) return data
    } catch {
      // 这个来源不可用，试下一个
    }
  }
  return null
}

/** 拉取分类树：优先新接口，其次是老接口，最后是本地快照 */
export async function getCatalog(): Promise<Catalog> {
  const remote = await tryJson<Catalog>(['/product/web/index/catalog'])
  if (remote) return remote

  // 老接口 /index/catalog.json 不在 /api 前缀下，必须用绝对路径请求，
  // 所以单独 fetch 一次（axios 实例的 baseURL 会把 /api 拼上去）
  try {
    const res = await fetch('/index/catalog.json')
    if (res.ok) return (await res.json()) as Catalog
  } catch {
    // 商品服务没起，继续降级
  }

  try {
    const res = await fetch('/mock/catalog.json')
    if (res.ok) {
      console.info('[home] 使用本地分类快照 /mock/catalog.json')
      return (await res.json()) as Catalog
    }
  } catch {
    // 兜底也失败，返回空对象，页面显示"分类加载失败"而不是白屏
  }
  return {}
}

/**
 * 一级分类
 *
 * 后端未来接口：GET /api/product/web/index/categories
 * 返回 CategoryEntity（catId/name/...），前端只关心 catId + name。
 * 接口没就绪时，用 catalog 的 key（= 一级分类 id，真实数据）+ 本地名字表推导。
 *
 * 顺序说明：后端 getLevel1Categories() / getCatelogJson() 都按 CATEGORY_ORDER 排
 * （sort 升序 → null 排最后 → catId 兜底）。库里 sort 恰好是 cat_id - 1，
 * 所以按 catId 数字升序和按 sort 排完全一致，这里直接用 catId 升序。
 * 以后如果有人调了 sort，这里要跟着后端改（或者等 BFF 接口接手）。
 */
export async function getLevel1Categories(catalog: Catalog): Promise<CategoryLevel1[]> {
  try {
    const { data } = await http.get<CategoryLevel1[]>('/product/web/index/categories')
    if (Array.isArray(data) && data.length > 0) {
      return data.map((item) => ({ catId: String(item.catId), name: item.name }))
    }
  } catch {
    // BFF 接口还没写，走本地推导
  }

  return Object.keys(catalog)
    .sort((a, b) => Number(a) - Number(b))
    .map((catId) => ({ catId, name: LEVEL1_NAMES[catId] ?? `分类 ${catId}` }))
}
