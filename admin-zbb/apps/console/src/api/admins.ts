import {
  API,
  type AdminAccountListResult,
  type AdminAccountRow,
  type AdminCreateRequest,
  type AdminResetPasswordRequest,
} from '@admin-zbb/contracts';
import { request } from './http';

export const adminsApi = {
  list: async () => (await request.get<AdminAccountListResult>(API.admins.list)).items,
  create: (payload: AdminCreateRequest) => request.post<AdminAccountRow>(API.admins.list, payload),
  enable: (id: string) => request.post<AdminAccountRow>(API.admins.enable(id)),
  disable: (id: string) => request.post<AdminAccountRow>(API.admins.disable(id)),
  resetPassword: (id: string, payload: AdminResetPasswordRequest) =>
    request.post<{ reset: boolean }>(API.admins.resetPassword(id), payload),
};
