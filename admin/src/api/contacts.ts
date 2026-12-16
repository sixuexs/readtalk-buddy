import { api } from './http'
import type { PageResult } from '@/types/common'
import type {
  ContactAdminRow,
  ContactDetailResponse,
  ContactQueryParams,
  DeleteContactResult,
  DismissContactResult,
  RecalculateContactResult,
  ResumeContactResult
} from '@/types/contacts'

/** GET /contacts：分页查询联系人（keyword 按姓名模糊，warningOnly 传 'true'/'false'） */
export function fetchContacts(params: ContactQueryParams) {
  return api.get<PageResult<ContactAdminRow>>('/contacts', { ...params })
}

/** GET /contacts/{id}：联系人详情（含亲密度四分量明细与预警） */
export function fetchContactDetail(id: string) {
  return api.get<ContactDetailResponse>(`/contacts/${encodeURIComponent(id)}`)
}

/** POST /contacts/{id}/dismiss：暂不提醒（预警冷却 7 天） */
export function dismissContactWarning(id: string) {
  return api.post<DismissContactResult>(`/contacts/${encodeURIComponent(id)}/dismiss`)
}

/** POST /contacts/{id}/resume：恢复提醒 */
export function resumeContactWarning(id: string) {
  return api.post<ResumeContactResult>(`/contacts/${encodeURIComponent(id)}/resume`)
}

/** POST /contacts/{id}/recalculate：重算亲密度 */
export function recalculateContactIntimacy(id: string) {
  return api.post<RecalculateContactResult>(`/contacts/${encodeURIComponent(id)}/recalculate`)
}

/** DELETE /contacts/{id}：删除联系人 */
export function deleteContact(id: string) {
  return api.delete<DeleteContactResult>(`/contacts/${encodeURIComponent(id)}`)
}
