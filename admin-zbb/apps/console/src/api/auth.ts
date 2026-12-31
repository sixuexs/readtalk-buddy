import { API, type AdminLogoutResult, type AdminMe, type LoginRequest, type LoginResult } from '@admin-zbb/contracts';
import { request } from './http';

export const authApi = {
  login: (payload: LoginRequest) => request.post<LoginResult>(API.auth.login, payload),
  me: () => request.get<AdminMe>(API.auth.me),
  changePassword: (payload: { oldPassword: string; newPassword: string }) =>
    request.post<{ changed: boolean }>(API.auth.password, payload),
  logout: () => request.post<AdminLogoutResult>(API.auth.logout),
};
