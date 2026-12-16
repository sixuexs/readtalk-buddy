import { api } from './http'
import type { DashboardOverview } from '@/types/dashboard'

/** GET /dashboard/overview：仪表盘聚合统计 */
export function fetchDashboardOverview() {
  return api.get<DashboardOverview>('/dashboard/overview')
}
