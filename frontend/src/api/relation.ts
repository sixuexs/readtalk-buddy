import type { GraphRes, AdviceRes, AdviceMode, DismissRes, ResumeRes } from '@/types/relationGraph'
import { request } from '@/utils/request'

// 获取关系图谱数据（contacts + warnings）
export function getRelationGraph(): Promise<GraphRes> {
  return request<GraphRes>({ url: '/api/relation/graph', method: 'GET' })
}

// 获取联系人个性化建议（light=预警短建议 / full=完整挽救方案）
export function getContactAdvice(contactId: string, mode: AdviceMode): Promise<AdviceRes> {
  return request<AdviceRes>({
    url: `/api/relation/contacts/${contactId}/advice?mode=${mode}`,
    method: 'GET',
  })
}

// 暂不提醒（预警冷却 7 天）
export function dismissWarning(contactId: string): Promise<DismissRes> {
  return request<DismissRes>({
    url: `/api/relation/contacts/${contactId}/dismiss`,
    method: 'POST',
  })
}

// 继续提醒（取消冷却，预警恢复）
export function resumeWarning(contactId: string): Promise<ResumeRes> {
  return request<ResumeRes>({
    url: `/api/relation/contacts/${contactId}/resume`,
    method: 'POST',
  })
}

// 删除联系人（后端物理删除 MongoDB contacts 文档）
export function deleteContact(
  contactId: string,
): Promise<{ code: number; data: { deleted: boolean; contactId: string } }> {
  return request({
    url: `/api/relation/contacts/${contactId}`,
    method: 'DELETE',
  })
}
