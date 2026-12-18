import http from './http'
import type { RegionNode } from '@/types/region'

/**
 * 省 / 市 / 区三级数据
 *
 * 走后端 fkmall-third-party 的高德行政区划接口：
 *   GET /api/thirdparty/amap/district?keywords=江苏省&subdistrict=2
 *   -> 网关 third_party_route 剥掉 /api/thirdparty -> /amap/district
 *   -> AmapController.district() -> { code:0, data:[...] }
 *
 * 为什么不用本地 china-area.json：
 *   仓库里没有这个文件（tools/region/gen-china-area.mjs 需要高德 key 才能生成），
 *   而且 admin 的仓库地址页也是直接调高德接口。等高德配额成问题再考虑落地到本地文件。
 *
 * 缓存：省列表全国通用只拉一次；每个省的下级也按省名缓存，
 * 反复打开「选择新地址」不会重复打高德（每天的配额是有限的）。
 */
const cache = new Map<string, RegionNode[]>()

function cacheKey(keywords: string, subdistrict: number): string {
  return `${subdistrict}:${keywords}`
}

interface DistrictResponse {
  code?: number
  msg?: string
  data?: RegionNode[]
}

/**
 * keywords 为空 = 全国省列表；传省名/市名 = 下一级列表
 * subdistrict=2 时，返回的「市」节点里直接带 children（区），少一次请求
 */
export async function fetchDistricts(keywords = '', subdistrict = 1): Promise<RegionNode[]> {
  const key = cacheKey(keywords, subdistrict)
  const hit = cache.get(key)
  if (hit) return hit

  const params: Record<string, unknown> = { subdistrict }
  if (keywords) params.keywords = keywords

  const { data } = await http.get<DistrictResponse>('/thirdparty/amap/district', { params })

  const code = data?.code ?? 0
  if (code !== 0) {
    throw new Error(data?.msg || '省市区数据加载失败')
  }

  const list = data?.data ?? []
  cache.set(key, list)
  return list
}

/** 全国省列表（关键词默认「中国」，返回它的下一级） */
export function getProvinces(): Promise<RegionNode[]> {
  return fetchDistricts('', 1)
}

/**
 * 某个省下面的「市」（每个市带着它的 children = 区）
 *
 * 直辖市（北京/上海/天津/重庆）在高德里的结构是 省 -> 一个「XX城区」的市 -> 区，
 * 所以返回的 still 是「市」这一层，直接选即可，不用特殊处理。
 */
export async function getCities(province: string): Promise<RegionNode[]> {
  const list = await fetchDistricts(province, 2)
  const first = list[0]
  if (first && first.level === 'district') {
    // 港澳特别行政区：省下面直接就是区，中间垫一个同名「市」，让三级结构一致
    return [{ name: province, adcode: first.adcode, level: 'city', children: list }]
  }
  return list
}

/** 某个市下面的区/县：优先用 getCities 里已经带回来的 children */
export async function getDistricts(city: RegionNode): Promise<RegionNode[]> {
  if (city.children && city.children.length > 0) return city.children
  return fetchDistricts(city.name, 1)
}
