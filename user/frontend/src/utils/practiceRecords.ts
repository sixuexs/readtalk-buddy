import type { SessionSummary } from '@/types/simulation'

/**
 * 实操复盘记录：用户在真实社交后录一段音，经 SenseVoiceSmall 转写，
 * 整理成一条社交记录，保存在本机 storage，并合并展示在社交记录页。
 */
export interface PracticeRecord {
  session: SessionSummary
  /** 语音转写 / 手动输入的对话实录全文 */
  transcript: string
  createdAt: number
}

export const PRACTICE_RECORDS_KEY = 'social:practice-records'
export const ASR_API_KEY_STORAGE = 'ai:siliconflow-key'

/** 读取本机保存的实操记录（最新在前） */
export function loadPracticeRecords(): PracticeRecord[] {
  try {
    const raw = uni.getStorageSync(PRACTICE_RECORDS_KEY)
    if (!raw) return []
    const parsed: unknown = typeof raw === 'string' ? JSON.parse(raw) : raw
    return Array.isArray(parsed) ? (parsed as PracticeRecord[]) : []
  } catch {
    return []
  }
}

export function savePracticeRecords(records: PracticeRecord[]) {
  try {
    uni.setStorageSync(PRACTICE_RECORDS_KEY, JSON.stringify(records))
  } catch {
    // 忽略存储异常
  }
}

/** 追加一条实操记录（放到最前），返回最新列表 */
export function appendPracticeRecord(record: PracticeRecord): PracticeRecord[] {
  const list = [record, ...loadPracticeRecords()]
  savePracticeRecords(list)
  return list
}

export function findPracticeRecord(sessionId: string): PracticeRecord | null {
  return loadPracticeRecords().find((r) => r.session.sessionId === sessionId) ?? null
}

/* ==================== 语音识别 API Key（仅本机保存） ==================== */

export function getAsrApiKey(): string {
  try {
    return String(uni.getStorageSync(ASR_API_KEY_STORAGE) || '')
  } catch {
    return ''
  }
}

export function setAsrApiKey(key: string) {
  try {
    if (key) uni.setStorageSync(ASR_API_KEY_STORAGE, key)
    else uni.removeStorageSync(ASR_API_KEY_STORAGE)
  } catch {
    // 忽略存储异常
  }
}

/* ==================== 本地启发式估算（演示版不接 LLM 总结） ==================== */

const WARM_WORDS = [
  '谢谢',
  '理解',
  '抱歉',
  '没关系',
  '辛苦',
  '开心',
  '喜欢',
  '很好',
  '不错',
  '厉害',
  '加油',
  '哈哈',
  '好的',
  '当然',
  '可以',
]

/** 根据表达充实度、积极用词、互动提问估算表现分（60-95） */
export function estimateScore(text: string): number {
  const clean = text.replace(/\s/g, '')
  let score = 66
  score += Math.min(12, Math.round(clean.length / 25))
  const warmHits = WARM_WORDS.filter((w) => text.includes(w)).length
  score += Math.min(10, warmHits * 2)
  const questions = (text.match(/[？?]/g) || []).length
  score += Math.min(6, questions * 2)
  if (clean.length > 400) score -= 3
  return Math.max(60, Math.min(95, score))
}

/** 按句子切分估算消息条数（2-20） */
export function estimateMessageCount(text: string): number {
  const parts = text.split(/[。！？!?.\n]+/).filter((s) => s.trim().length > 0)
  return Math.max(2, Math.min(20, parts.length))
}

/* ==================== 转写文本分析（主题 / 标签 / 维度 / 评语） ==================== */

export interface PracticeAnalysis {
  theme: string
  personality: string
  score: number
  messageCount: number
  /** 表达力 58-98 */
  expression: number
  /** 亲和力 58-98 */
  warmth: number
  /** 逻辑性 58-98 */
  logic: number
  comment: string
  positives: string[]
  suggestions: string[]
}

const THEME_RULES: Array<{ theme: string; words: string[] }> = [
  { theme: '面试演练', words: ['面试', '简历', '岗位', '录用', '自我介绍', '面试官'] },
  { theme: '读书交流', words: ['看书', '读书', '小说', '作者', '读后感', '阅读', '这本书', '章节'] },
  { theme: '职场沟通', words: ['项目', '同事', '汇报', '方案', '加班', '领导', '会议', '工作'] },
  { theme: '冲突化解', words: ['误会', '生气', '抱歉', '对不起', '争执', '意见不同', '分歧', '冲突'] },
  { theme: '初次见面', words: ['第一次', '初次', '很高兴认识', '认识你', '怎么称呼'] },
]

const STRUCTURE_WORDS = ['首先', '然后', '其次', '最后', '因为', '所以', '不过', '其实']

/** 根据转写文本推断主题、标签与表现评分（本地启发式） */
export function analyzeTranscript(text: string): PracticeAnalysis {
  const source = text.trim()
  const clean = source.replace(/\s/g, '')
  const score = estimateScore(source)
  const messageCount = estimateMessageCount(source)
  const warmHits = WARM_WORDS.filter((w) => source.includes(w)).length
  const questionCount = (source.match(/[？?]/g) || []).length
  const structureHits = STRUCTURE_WORDS.filter((w) => source.includes(w)).length

  let theme = '日常闲聊'
  let bestHits = 0
  for (const rule of THEME_RULES) {
    const hits = rule.words.filter((w) => source.includes(w)).length
    if (hits > bestHits) {
      bestHits = hits
      theme = rule.theme
    }
  }

  let personality = '自然随和'
  if (warmHits >= 3) personality = '真诚温暖'
  else if (questionCount >= 2) personality = '积极互动'
  else if (clean.length >= 150) personality = '表达充实'
  else if (warmHits >= 1) personality = '友善亲切'

  const clamp = (v: number) => Math.max(58, Math.min(98, Math.round(v)))
  const expression = clamp(score + (clean.length >= 120 ? 4 : 0) + Math.min(4, structureHits * 2))
  const warmth = clamp(62 + warmHits * 5 + Math.min(8, questionCount * 3) + (score - 70) * 0.35)
  const logic = clamp(score - 2 + structureHits * 3 + Math.min(4, Math.floor(clean.length / 120)))

  const positives: string[] = []
  if (warmHits >= 1) positives.push('友善用词')
  if (questionCount >= 1) positives.push('会主动提问')
  if (clean.length >= 100) positives.push('表达充实')
  if (structureHits >= 1) positives.push('条理清晰')
  if (!positives.length) positives.push('真诚表达')
  if (positives.length > 3) positives.length = 3

  const suggestions: string[] = []
  if (questionCount === 0) suggestions.push('多向对方提问')
  if (warmHits === 0) suggestions.push('多一点回应与肯定')
  if (clean.length < 60) suggestions.push('可以再多聊一点细节')
  if (structureHits === 0 && clean.length >= 120) suggestions.push('试着分点表达')
  if (!suggestions.length) suggestions.push('保持自然节奏')
  if (suggestions.length > 2) suggestions.length = 2

  const commentParts: string[] = []
  commentParts.push(
    clean.length >= 100
      ? '这次实操中你的表达很充实，细节丰富。'
      : '这次实操中你迈出了开口的第一步，很值得肯定。',
  )
  if (warmHits >= 1) commentParts.push('用词友善，能让对方感到被尊重与回应。')
  if (questionCount >= 1) commentParts.push('会主动提问，让对话自然延续下去。')
  commentParts.push(`小建议：${suggestions[0]}，下次可以试试看。`)

  return {
    theme,
    personality,
    score,
    messageCount,
    expression,
    warmth,
    logic,
    comment: commentParts.join(''),
    positives,
    suggestions,
  }
}

/** 把一段对话实录整理成待保存的实操记录 */
export function buildPracticeRecord(rawText: string): PracticeRecord {
  const transcript = rawText.trim()
  const analysis = analyzeTranscript(transcript)
  const now = Date.now()
  const session: SessionSummary = {
    sessionId: `practice-${now.toString(36)}-${Math.floor(Math.random() * 1296).toString(36)}`,
    theme: analysis.theme,
    personality: analysis.personality,
    score: analysis.score,
    messageCount: analysis.messageCount,
    lastActivity: now,
  }
  return { session, transcript, createdAt: now }
}

export function isPracticeSessionId(sessionId: string): boolean {
  return sessionId.startsWith('practice-')
}

/** 删除一条实操记录，返回最新列表 */
export function deletePracticeRecord(sessionId: string): PracticeRecord[] {
  const list = loadPracticeRecords().filter((r) => r.session.sessionId !== sessionId)
  savePracticeRecords(list)
  return list
}

/* ==================== 语音识别（硅基流动 SenseVoiceSmall） ==================== */

export const ASR_MODEL = 'FunAudioLLM/SenseVoiceSmall'
export const ASR_ENDPOINT = 'https://api.siliconflow.cn/v1/audio/transcriptions'

/** 去掉 SenseVoice 输出中的 <|zh|><|NEUTRAL|> 等控制标签 */
export function cleanAsrText(raw: string): string {
  return raw
    .replace(/<\|[^|]*\|>/g, '')
    .replace(/[ \t]+/g, ' ')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
}

/** 调用 SenseVoiceSmall 把录音转写成文字（API Key 仅本机使用） */
export async function transcribeAudio(audio: Blob, apiKey: string): Promise<string> {
  const form = new FormData()
  const ext = audio.type.includes('mp4') ? 'm4a' : audio.type.includes('wav') ? 'wav' : 'webm'
  form.append('file', audio, `practice.${ext}`)
  form.append('model', ASR_MODEL)
  const res = await fetch(ASR_ENDPOINT, {
    method: 'POST',
    headers: { Authorization: `Bearer ${apiKey}` },
    body: form,
  })
  if (!res.ok) {
    let detail = ''
    try {
      const data = await res.json()
      detail = String(data?.message ?? data?.error ?? '')
    } catch {
      // 忽略解析异常
    }
    throw new Error(detail || `识别服务返回 ${res.status}`)
  }
  const data = await res.json()
  const text = typeof data?.text === 'string' ? data.text : ''
  return cleanAsrText(text)
}

