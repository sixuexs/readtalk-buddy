import { API, type DashboardOverview } from '@admin-zbb/contracts';
import { request } from './http';

export const dashboardApi = {
  overview: () => request.get<DashboardOverview>(API.dashboard.overview),
};
