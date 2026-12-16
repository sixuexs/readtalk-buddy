import { api } from './http'
import type { PageResult } from '@/types/common'
import type {
  ConversationAdminSummary,
  ConversationDetail,
  ConversationQueryParams,
  DeleteConversationResult,
  RescoreResult
} from '@/types/conversations'

/** GET /conversations：分页查询会话（theme/origin/scored/keyword 均可选） */
export function fetchConversations(params: ConversationQueryParams) {
  return api.get<PageResult<ConversationAdminSummary>>('/conversations', { ...params })
}

/** GET /conversations/{id}：会话详情（含消息、评分、证据链） */
export function fetchConversationDetail(id: string) {
  return api.get<ConversationDetail>(`/conversations/${encodeURIComponent(id)}`)
}

/** DELETE /conversations/{id}：删除会话（后端同步清理关联统计） */
export function deleteConversation(id: string) {
  return api.delete<DeleteConversationResult>(`/conversations/${encodeURIComponent(id)}`)
}

/** POST /conversations/{id}/rescore：重评分（LLM 调用，可能耗时 30-60s） */
export function rescoreConversation(id: string) {
  return api.post<RescoreResult>(`/conversations/${encodeURIComponent(id)}/rescore`)
}
