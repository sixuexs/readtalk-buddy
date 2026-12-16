import { api } from './http'
import type { AdminAuditLog } from '@/types/audit'
import type { PageResult } from '@/types/common'

/** 分页查询审计日志；from/to 为 ISO 本地日期时间字符串 YYYY-MM-DDTHH:mm:ss */
export function fetchAuditLogs(params: {
  page: number
  size: number
  username?: string
  action?: string
  from?: string
  to?: string
}) {
  return api.get<PageResult<AdminAuditLog>>('/audit-logs', params)
}
