/**
 * 联系人管理相关类型与展示词典。
 *
 * 字段契约与后端 AdminContactController 严格对应：
 * 列表行 ContactAdminRow、详情 ContactDetailResponse（ContactDocument + 亲密度四分量明细）。
 */

/** 预警类型：DECAY 降温（亲密度下滑）/ STAGNATION 沉寂（长期未联系） */
export type WarningType = 'DECAY' | 'STAGNATION'

/** 预警级别：RED 严重 / ORANGE 中等 */
export type WarningLevel = 'RED' | 'ORANGE'

/** 预警信息 */
export interface WarningInfo {
  contactId: string
  type: WarningType
  level: WarningLevel
  reason: string
  /** 是否已进入 7 天冷却（暂不提醒） */
  dismissed: boolean
}

/** 联系人列表行：ContactAdminRow */
export interface ContactAdminRow {
  id: string
  name: string
  relationType: string
  avatar: string | null
  intimacy: number
  lastContactDays: number
  warning: WarningInfo | null
  createdAt: string
  updatedAt: string
}

/** 互动记录（ContactDocument.interactions） */
export interface ContactInteraction {
  type: string
  summary: string
  time: string
}

/** 联系人完整文档：ContactDocument */
export interface ContactDocument {
  id: string
  name: string
  relationType: string
  avatar: string | null
  interests: string[]
  labels: string[]
  personality: string | null
  note: string | null
  intimacy: number
  birthday: string | null
  lastContactDays: number
  interactions: ContactInteraction[]
  warning: boolean
  recovering: boolean
  warningTime: string | null
  suppressWarning: boolean
  warningDismissedAt: string | null
  createdAt: string
  updatedAt: string
}

/**
 * 亲密度四分量明细：IntimacyBreakdown。
 * ttl/frequency/depth/quality 为归一化 0-1；w* 为权重；
 * *Points 为百分制加权得分；score 为最终亲密度。
 */
export interface IntimacyBreakdown {
  ttl: number
  frequency: number
  depth: number
  quality: number
  wTtl: number
  wFreq: number
  wDepth: number
  wQuality: number
  ttlPoints: number
  freqPoints: number
  depthPoints: number
  qualityPoints: number
  score: number
}

/** GET /contacts/{id} 返回 */
export interface ContactDetailResponse {
  contact: ContactDocument
  breakdown: IntimacyBreakdown
  warning: WarningInfo | null
}

/** GET /contacts 查询参数 */
export interface ContactQueryParams {
  page: number
  size: number
  /** 姓名模糊搜索 */
  keyword?: string
  /** 'true' / 'false' */
  warningOnly?: string
}

/** POST /contacts/{id}/dismiss 返回 */
export interface DismissContactResult {
  dismissed: boolean
  contactId: string
}

/** POST /contacts/{id}/resume 返回 */
export interface ResumeContactResult {
  resumed: boolean
  contactId: string
}

/** POST /contacts/{id}/recalculate 返回 */
export interface RecalculateContactResult {
  contactId: string
  intimacy: number
}

/** DELETE /contacts/{id} 返回 */
export interface DeleteContactResult {
  deleted: boolean
  contactId: string
}

/** 预警类型 → 中文标签 */
export const WARNING_TYPE_LABELS: Record<string, string> = {
  DECAY: '降温预警',
  STAGNATION: '沉寂预警'
}

/** 预警类型标签；未知类型原样展示 */
export function warningTypeLabel(type: string | null | undefined): string {
  if (!type) return '—'
  return WARNING_TYPE_LABELS[type] ?? type
}

/** 列表/详情预警标签颜色：降温 → danger，沉寂 → warning */
export function warningTagType(type: string | null | undefined): 'danger' | 'warning' {
  return type === 'DECAY' ? 'danger' : 'warning'
}

/** 预警级别 → 中文标签 */
export const WARNING_LEVEL_LABELS: Record<string, string> = {
  RED: '严重',
  ORANGE: '中等'
}

/** 预警级别标签；未知级别原样展示 */
export function warningLevelLabel(level: string | null | undefined): string {
  if (!level) return '—'
  return WARNING_LEVEL_LABELS[level] ?? level
}

/** 预警级别标签颜色：RED → danger，ORANGE → warning */
export function warningLevelTagType(level: string | null | undefined): 'danger' | 'warning' {
  return level === 'RED' ? 'danger' : 'warning'
}

/** 关系类型展示（后端存中文；旧文档 other 兜底为「其他」） */
export function relationTypeLabel(type: string | null | undefined): string {
  if (!type) return '—'
  return type === 'other' ? '其他' : type
}

/** 互动类型 → 标签颜色 */
export function interactionTagType(type: string | null | undefined): 'primary' | 'success' | 'warning' | 'info' {
  switch (type) {
    case '聊天':
      return 'primary'
    case '见面':
      return 'success'
    case '电话':
      return 'warning'
    default:
      return 'info'
  }
}
