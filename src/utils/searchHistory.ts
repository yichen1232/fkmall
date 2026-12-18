/**
 * 最近搜索（localStorage）
 *
 * 为什么放本地而不是后端：
 *   - 未登录也要能用（仿京东的"最近搜索"本来就是本地行为）；
 *   - 不涉及隐私和跨端同步，没必要为它加一张表 / 一个接口。
 * 以后真要做"多端同步"，再加 /search/web/history 接口，这里换成读接口即可，调用处不用改。
 *
 * 所有操作都 try/catch：Safari 隐私模式、禁用存储、存储写满时 localStorage 会抛异常，
 * 不能让"记不住历史"把搜索本身搞挂。
 */

/** 和站点其它 storage 保持 fk_ 前缀，方便排查时一次性清掉 */
const STORAGE_KEY = 'fk_search_history'

/** 最多留多少条（图1 那排最多显示 6 条，留 10 条方便以后加"更多"） */
const MAX_ITEMS = 10

export function readHistory(): string[] {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return []

    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) return []

    return parsed
      .filter((item): item is string => typeof item === 'string' && item.trim() !== '')
      .slice(0, MAX_ITEMS)
  } catch {
    return []
  }
}

/** 记一次搜索：去重后放到最前面，返回新列表（直接赋值给 ref 用） */
export function pushHistory(word: string): string[] {
  const value = word.trim()
  if (!value) return readHistory()

  const next = [value, ...readHistory().filter((item) => item !== value)].slice(0, MAX_ITEMS)

  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(next))
  } catch {
    // 写不进去就算了，内存里的列表照样返回
  }

  return next
}

export function clearHistory(): void {
  try {
    window.localStorage.removeItem(STORAGE_KEY)
  } catch {
    // 同上
  }
}
