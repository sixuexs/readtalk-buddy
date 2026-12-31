import { API, type AuditLogItem, type PageResult } from '@admin-zbb/contracts';
import { request } from './http';

export interface AuditQuery {
  page?: number;
  size?: number;
  username?: string;
  action?: string;
  from?: string;
  to?: string;
}

export const auditApi = {
  list: (query: AuditQuery) =>
    request.get<PageResult<AuditLogItem>>(API.audit.logs, { ...query }),
};
