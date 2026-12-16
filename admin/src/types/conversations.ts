/**
 * 会话管理相关类型与展示词典。
 *
 * 字段契约与后端 AdminConversationController 严格对应；
 * 子技能词典镜像自 backend SubSkillConstants（16 项，短名 snake_case 冻结）。
 */

/** 五维短名（后端 SubSkillConstants.DIM_*；评分对象里共情维度为驼峰 empathyListening） */
export type DimensionKey =
  | 'clarity'
  | 'logicality'
  | 'empathy_listening'
  | 'interactivity'
  | 'relaxation'

/** 五维展示顺序 */
export const DIMENSION_ORDER: readonly DimensionKey[] = [
  'clarity',
  'logicality',
  'empathy_listening',
  'interactivity',
  'relaxation'
]

/** 五维中文名（同时兼容 snake_case 与驼峰 key，全部后端口径都能落表） */
export const DIMENSION_LABELS: Record<string, string> = {
  clarity: '表达清晰度',
  logicality: '逻辑思辨力',
  empathy_listening: '共情与倾听',
  empathyListening: '共情与倾听',
  interactivity: '互动积极性',
  relaxation: '情绪松弛度'
}

export function dimensionLabel(key: string | null | undefined): string {
  if (!key) return '—'
  return DIMENSION_LABELS[key] ?? key
}

export interface SubSkillDef {
  key: string
  cnName: string
  dimension: DimensionKey
}

/** 16 项子技能（顺序与后端 SubSkillConstants.ALL 一致） */
export const SUB_SKILLS: readonly SubSkillDef[] = [
  { key: 'filler_control', cnName: '填充词控制', dimension: 'clarity' },
  { key: 'point_first', cnName: '观点先行', dimension: 'clarity' },
  { key: 'concrete_wording', cnName: '用词具体', dimension: 'clarity' },
  { key: 'claim_evidence', cnName: '观点-论据配对', dimension: 'logicality' },
  { key: 'structure_linking', cnName: '结构连接', dimension: 'logicality' },
  { key: 'self_consistency', cnName: '前后自洽', dimension: 'logicality' },
  { key: 'emotion_naming', cnName: '情绪命名', dimension: 'empathy_listening' },
  { key: 'paraphrase', cnName: '复述确认', dimension: 'empathy_listening' },
  { key: 'empathic_followup', cnName: '共情追问', dimension: 'empathy_listening' },
  { key: 'active_questioning', cnName: '主动提问', dimension: 'interactivity' },
  { key: 'topic_driving', cnName: '话题推动', dimension: 'interactivity' },
  { key: 'turn_giving', cnName: '发言权让渡', dimension: 'interactivity' },
  { key: 'silence_handling', cnName: '冷场处理', dimension: 'interactivity' },
  { key: 'less_hedging', cnName: '减少道歉退缩词', dimension: 'relaxation' },
  { key: 'self_disclosure', cnName: '敢于自我表露', dimension: 'relaxation' },
  { key: 'non_defensive', cnName: '被质疑不防御', dimension: 'relaxation' }
]

/** 子技能短名 → 中文名 */
export const SUB_SKILL_CN: Record<string, string> = SUB_SKILLS.reduce<Record<string, string>>(
  (acc, skill) => {
    acc[skill.key] = skill.cnName
    return acc
  },
  {}
)

/** 子技能中文名；未知短名原样返回，空值返回 — */
export function subSkillLabel(key: string | null | undefined): string {
  if (!key) return '—'
  return SUB_SKILL_CN[key] ?? key
}

/** 会话来源（旧文档 origin 可能为 null，按情景模拟容错展示） */
export type ConversationOrigin = 'simulation' | 'offline'

export const ORIGIN_LABELS: Record<string, string> = {
  simulation: '情景模拟',
  offline: '线下复盘'
}

/** 旧文档 origin 为 null 时按 simulation 容错（与后端列表口径一致） */
export function originLabel(origin: string | null | undefined): string {
  if (!origin) return ORIGIN_LABELS.simulation
  return ORIGIN_LABELS[origin] ?? origin
}

export function originTagType(origin: string | null | undefined): 'primary' | 'info' | 'warning' {
  if (!origin || origin === 'simulation') return 'primary'
  if (origin === 'offline') return 'info'
  return 'warning'
}

/** 证据链条目（0~4 条原话证据） */
export interface ConversationEvaluationEvidence {
  subSkill: string
  messageOrder: number | null
  quote: string
  issue: string | null
  rewrite: string | null
  /** negative | positive */
  polarity: string
}

/** 评分详情 */
export interface ConversationEvaluation {
  clarity: number
  logicality: number
  empathyListening: number
  interactivity: number
  relaxation: number
  comment: string
  /** 旧文档可能缺省，按空数组容错 */
  strengths?: string[] | null
  suggestions?: string[] | null
  /** 子技能短名 → 0-100；null 表示本场无观察机会 */
  subScores?: Record<string, number | null> | null
  evidence?: ConversationEvaluationEvidence[] | null
}

/** 会话内消息 */
export interface ChatMessage {
  messageOrder: number
  role: 'self' | 'other'
  avatar: string
  content: string
  timestamp: number
}

/** 列表行：ConversationAdminSummary */
export interface ConversationAdminSummary {
  id: string
  theme: string
  personality: string
  /** simulation | offline */
  origin: string
  score: number | null
  messageCount: number
  relatedContactId: string | null
  relatedContactName: string | null
  focusSubSkill: string | null
  createdAt: string
  /** 最近活动时间（epoch 毫秒） */
  lastActivity: number
}

/** 详情：ConversationDocument 全字段 + relatedContactName */
export interface ConversationDetail {
  id: string
  theme: string
  personality: string
  systemPrompt: string
  score: number | null
  relatedContactId: string | null
  relatedContactName: string | null
  /** simulation | offline | null（旧文档） */
  origin: string | null
  userId: number | null
  evaluation: ConversationEvaluation | null
  selfState: string | null
  selfComment: string | null
  focusSubSkill: string | null
  focusBaseline: number | null
  prescriptionTaskId: string | null
  messages: ChatMessage[]
  createdAt: string
  updatedAt: string
}

/** 重评分返回的专项练习进展（自由训练时为 undefined） */
export interface RescoreFocusResult {
  subSkill: string
  baseline: number | null
  current: number | null
  delta: number | null
}

/** POST /conversations/{id}/rescore 返回 */
export interface RescoreResult {
  score: number
  evaluation: ConversationEvaluation
  focus?: RescoreFocusResult
}

/** DELETE /conversations/{id} 返回 */
export interface DeleteConversationResult {
  deleted: boolean
  sessionId: string
}

/** GET /conversations 查询参数 */
export interface ConversationQueryParams {
  page: number
  size: number
  theme?: string
  origin?: string
  /** 'true' / 'false' */
  scored?: string
  keyword?: string
}
