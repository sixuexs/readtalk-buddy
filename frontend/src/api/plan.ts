import type {
  PlanCurrentRes,
  RegenerateRes,
  SubmitTaskRes,
  RecommendationRes,
  ReportsRes,
  TrendRes,
  AdoptRes,
  DraftRefreshRes,
} from '@/types/plan'
import { request } from '@/utils/request'

/** 首屏聚合（先懒周切换；无计划且样本足够时后端同步生成） */
export function getPlanCurrent(): Promise<PlanCurrentRes> {
  return request<PlanCurrentRes>({ url: '/api/plan/current', method: 'GET' })
}

/** 手动重新生成计划（旧计划归档） */
export function regeneratePlan(): Promise<RegenerateRes> {
  return request<RegenerateRes>({ url: '/api/plan/regenerate', method: 'POST' })
}

/** evidence 类任务提交打卡 + AI 点评 */
export function submitPlanTask(taskId: string, text: string): Promise<SubmitTaskRes> {
  return request<SubmitTaskRes>({
    url: `/api/plan/tasks/${taskId}/submit`,
    method: 'POST',
    data: { text },
  })
}

/** 今日推荐训练（subSkill 可选：任务卡按自身焦点取映射行） */
export function getPlanRecommendation(subSkill?: string): Promise<RecommendationRes> {
  return request<RecommendationRes>({
    url: '/api/plan/recommendation',
    method: 'GET',
    data: subSkill ? { subSkill } : undefined,
  })
}

/** 周报历史（时间倒序） */
export function getReports(limit = 8): Promise<ReportsRes> {
  return request<ReportsRes>({ url: '/api/plan/reports', method: 'GET', data: { limit } })
}

/** 采纳下周草稿 */
export function adoptReport(weekKey: string): Promise<AdoptRes> {
  return request<AdoptRes>({
    url: `/api/plan/reports/${weekKey}/adopt`,
    method: 'POST',
  })
}

/** 重新生成下周草稿 */
export function refreshReportDraft(weekKey: string): Promise<DraftRefreshRes> {
  return request<DraftRefreshRes>({
    url: `/api/plan/reports/${weekKey}/draft-refresh`,
    method: 'POST',
  })
}

/** 子技能趋势序列 */
export function getSubskillTrend(subSkill: string, limit = 10): Promise<TrendRes> {
  return request<TrendRes>({
    url: '/api/plan/subskill-trend',
    method: 'GET',
    data: { subSkill, limit },
  })
}
