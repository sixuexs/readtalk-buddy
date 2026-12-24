import type { RelationContact } from '@/types/relation'

const BASE_URL = 'http://localhost:8081'

/** 顾问弹窗里的一轮对话 */
export interface CoachTurn {
  role: 'user' | 'assistant'
  content: string
}

export interface CoachAdviceItem {
  title: string
  content: string
}

export interface CoachAdviceData {
  contactName: string
  summary: string
  advice: CoachAdviceItem[]
  opener: string
  mode: string
  model: string
  /** true = 未配置 Key / 调用失败，走了本地规则 */
  degraded: boolean
}

export interface CoachAskData {
  reply: string
  mode: string
  model: string
  degraded: boolean
}

interface CoachResponse<T> {
  code: number
  message: string
  data: T
}

function contactPayload(contact: RelationContact) {
  return {
    id: contact.id,
    name: contact.name,
    relationType: contact.relationType,
    intimacy: contact.intimacy,
    personality: contact.personality ?? '',
    interests: contact.interests ?? [],
    labels: contact.labels ?? [],
    lastContactDays: contact.lastContactDays,
    note: contact.note ?? '',
  }
}

// 打开弹窗时拉取：现状 + 维护建议 + 开场话术
export function getRelationAdvice(contact: RelationContact): Promise<CoachResponse<CoachAdviceData>> {
  return new Promise((resolve, reject) => {
    uni.request({
      url: `${BASE_URL}/api/coach/relation/advice`,
      method: 'POST',
      data: contactPayload(contact),
      success: (res) => resolve(res.data as CoachResponse<CoachAdviceData>),
      fail: reject,
    })
  })
}

// 弹窗内追问：带联系人档案 + 上下文
export function askRelationCoach(
  contact: RelationContact,
  question: string,
  history: CoachTurn[],
): Promise<CoachResponse<CoachAskData>> {
  return new Promise((resolve, reject) => {
    uni.request({
      url: `${BASE_URL}/api/coach/relation/ask`,
      method: 'POST',
      data: {
        ...contactPayload(contact),
        question,
        history,
      },
      success: (res) => resolve(res.data as CoachResponse<CoachAskData>),
      fail: reject,
    })
  })
}

/** 流式建议的增量回调：每收到一段就更新界面，不用等整段生成完 */
export interface CoachStreamHandlers {
  onMeta?: (meta: Partial<CoachAdviceData> & { cached?: boolean }) => void
  onSummary?: (text: string) => void
  onAdvice?: (item: CoachAdviceItem) => void
  onOpener?: (text: string) => void
  onDone?: (data: CoachAdviceData) => void
  onDegraded?: (data: CoachAdviceData) => void
}

/**
 * 流式拉取建议：POST /advice/stream（SSE）。
 * 浏览器 fetch 不支持 EventSource 带 POST body，所以这里用 ReadableStream 手动解事件。
 * 流式不可用（非 H5 / 网络异常）时自动退回一次性接口，保证功能不丢。
 */
export async function streamRelationAdvice(
  contact: RelationContact,
  handlers: CoachStreamHandlers,
): Promise<void> {
  // #ifdef H5
  let finished = false
  try {
    const res = await fetch(`${BASE_URL}/api/coach/relation/advice/stream`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
      body: JSON.stringify(contactPayload(contact)),
    })
    if (!res.ok || !res.body) {
      throw new Error(`stream ${res.status}`)
    }
    const reader = res.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''
    while (!finished) {
      const { value, done } = await reader.read()
      if (done) break
      // 不同服务端可能用 \n 或 \r\n 分隔事件，统一成 \n 后再按空行切
      buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n')
      let sep = buffer.indexOf('\n\n')
      while (sep >= 0) {
        const chunk = buffer.slice(0, sep)
        buffer = buffer.slice(sep + 2)
        dispatchSseChunk(chunk, handlers, () => {
          finished = true
        })
        sep = buffer.indexOf('\n\n')
      }
    }
    if (!finished) {
      throw new Error('stream ended')
    }
    return
  } catch {
    // 流式中断时退回一次性接口
  }
  // #endif
  const res = await getRelationAdvice(contact)
  if (res.code === 0 && res.data) {
    const data = res.data
    handlers.onMeta?.(data)
    handlers.onSummary?.(data.summary)
    ;(data.advice ?? []).forEach((item) => handlers.onAdvice?.(item))
    if (data.opener) handlers.onOpener?.(data.opener)
    handlers.onDone?.(data)
    return
  }
  throw new Error(res.message || 'advice failed')
}

/** 解析单个 SSE 片段：event: xxx / data: {...} */
function dispatchSseChunk(
  chunk: string,
  handlers: CoachStreamHandlers,
  markDone: () => void,
) {
  let event = 'message'
  const dataLines: string[] = []
  chunk.split('\n').forEach((line) => {
    if (line.startsWith('event:')) {
      event = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trim())
    }
  })
  if (!dataLines.length) return
  const raw = dataLines.join('\n')
  let payload: unknown = raw
  try {
    payload = JSON.parse(raw)
  } catch {
    payload = raw
  }
  switch (event) {
    case 'meta':
      handlers.onMeta?.(payload as Partial<CoachAdviceData> & { cached?: boolean })
      break
    case 'summary':
      handlers.onSummary?.(String(payload ?? ''))
      break
    case 'advice':
      handlers.onAdvice?.(payload as CoachAdviceItem)
      break
    case 'opener':
      handlers.onOpener?.(String(payload ?? ''))
      break
    case 'done':
      handlers.onDone?.(payload as CoachAdviceData)
      markDone()
      break
    case 'degraded':
      handlers.onDegraded?.(payload as CoachAdviceData)
      markDone()
      break
    default:
      break
  }
}
