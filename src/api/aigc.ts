import http from './http'

/**
 * 商品推荐卡片（后端 AigcStreamEvent.products 的结构）
 */
export interface AigcProductCard {
  skuId: number
  title: string
  image?: string | null
  price: number
  hasStock?: boolean | null
  brandName?: string | null
  catalogName?: string | null
}

/**
 * SSE 事件（对应后端 AigcStreamEvent.type）
 */
export type AigcStreamEvent =
  | { type: 'delta'; content?: string }
  | { type: 'cards'; conversationId?: string; products?: AigcProductCard[] }
  | { type: 'done'; conversationId?: string }
  | { type: 'error'; conversationId?: string; content?: string }

const API_BASE = import.meta.env.VITE_API_BASE ?? '/api'

/**
 * 推荐问题（后端 Nacos fkmall.aigc.hot-questions）
 * 接口异常时返回空数组，由组件使用兜底文案
 */
export async function fetchHotQuestions(): Promise<string[]> {
  try {
    const { data } = await http.get<{ code?: number; data?: string[] }>('/aigc/web/hot-questions')
    return Array.isArray(data?.data) ? data.data : []
  } catch {
    return []
  }
}

/**
 * C 端 AI 导购/客服流式对话
 *
 * 后端：POST /api/aigc/web/chat/stream，produces = text/event-stream
 * 事件格式：data:{"type":"delta|cards|done|error", ...}\n\n
 *
 * 用原生 fetch + ReadableStream 解析 SSE（axios 在浏览器里不便于逐块读取）；
 * credentials: 'include' 与 axios 的 withCredentials 一致，后续接登录态时能带上 FKMSESSION。
 */
export async function streamAigcChat(options: {
  message: string
  conversationId?: string
  signal?: AbortSignal
  onEvent: (event: AigcStreamEvent) => void
}): Promise<void> {
  const response = await fetch(`${API_BASE}/aigc/web/chat/stream`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    credentials: 'include',
    body: JSON.stringify({
      message: options.message,
      conversationId: options.conversationId || undefined,
    }),
    signal: options.signal,
  })

  const contentType = response.headers.get('content-type') ?? ''
  // 参数校验失败等场景后端返回普通 JSON（R），不是 SSE
  if (!response.ok || !contentType.includes('text/event-stream')) {
    const text = await response.text()
    let message = `请求失败（HTTP ${response.status}）`
    try {
      const body = JSON.parse(text) as { msg?: string }
      if (body?.msg) message = body.msg
    } catch {
      // 非 JSON 响应，保留默认提示
    }
    throw new Error(message)
  }

  if (!response.body) {
    throw new Error('当前浏览器不支持流式响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const dispatch = (rawEvent: string) => {
    const data = rawEvent
      .split('\n')
      .filter((line) => line.startsWith('data:'))
      .map((line) => line.slice(5).replace(/^ /, ''))
      .join('\n')
    if (!data) return
    try {
      options.onEvent(JSON.parse(data) as AigcStreamEvent)
    } catch (error) {
      console.warn('[aigc] SSE 事件解析失败', data, error)
    }
  }

  while (true) {
    const { value, done } = await reader.read()
    if (done) break
    buffer = (buffer + decoder.decode(value, { stream: true })).replace(/\r\n/g, '\n')
    let boundary = buffer.indexOf('\n\n')
    while (boundary !== -1) {
      const rawEvent = buffer.slice(0, boundary)
      buffer = buffer.slice(boundary + 2)
      dispatch(rawEvent)
      boundary = buffer.indexOf('\n\n')
    }
  }

  // 流结束时处理没有以空行结尾的最后一个事件
  if (buffer.trim()) dispatch(buffer)
}

/* ======================= 登录用户的历史会话记录 ======================= */

export interface AigcSession {
  conversationId: string
  title: string
  updatedAt: number
}

export interface AigcHistoryMessage {
  role: 'user' | 'assistant'
  content: string
  products?: AigcProductCard[] | null
  createTime?: number
}

interface AigcR<T> {
  code?: number
  msg?: string
  data?: T
}

function assertOk(data: AigcR<unknown>) {
  if (data?.code !== 0) {
    throw new Error(data?.msg || '请求失败')
  }
}

/** 当前登录用户的历史会话列表（后端只从 FKMSESSION 取会员，未登录返回 code=401） */
export async function fetchAigcSessions(): Promise<AigcSession[]> {
  const { data } = await http.get<AigcR<AigcSession[]>>('/aigc/web/sessions')
  assertOk(data)
  return Array.isArray(data.data) ? data.data : []
}

/** 某个历史会话的消息列表 */
export async function fetchAigcSessionMessages(conversationId: string): Promise<AigcHistoryMessage[]> {
  const { data } = await http.get<AigcR<AigcHistoryMessage[]>>(
    `/aigc/web/sessions/${encodeURIComponent(conversationId)}/messages`,
  )
  assertOk(data)
  return Array.isArray(data.data) ? data.data : []
}

/** 删除某个历史会话 */
export async function deleteAigcSession(conversationId: string): Promise<void> {
  const { data } = await http.delete<AigcR<string>>(
    `/aigc/web/sessions/${encodeURIComponent(conversationId)}`,
  )
  assertOk(data)
}
