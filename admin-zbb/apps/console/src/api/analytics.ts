import type {
  AnalyticsContent,
  AnalyticsFunnel,
  AnalyticsOverview,
  AnalyticsRetention,
} from '@admin-zbb/contracts';
import { API } from '@admin-zbb/contracts';
import { request } from './http';

export const analyticsApi = {
  overview: (days: number) => request.get<AnalyticsOverview>(API.analytics.overview, { days }),
  funnel: (days: number) => request.get<AnalyticsFunnel>(API.analytics.funnel, { days }),
  retention: (weeks: number) => request.get<AnalyticsRetention>(API.analytics.retention, { weeks }),
  content: (days: number) => request.get<AnalyticsContent>(API.analytics.content, { days }),
};
