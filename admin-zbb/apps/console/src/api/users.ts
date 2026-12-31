import { API, type AdminUserRow, type PageResult, type UserDetailResponse } from '@admin-zbb/contracts';
import { request } from './http';

export interface UserListParams {
  keyword?: string;
  enabled?: 'true' | 'false' | '';
  page?: number;
  size?: number;
}

export const usersApi = {
  list: (params: UserListParams) =>
    request.get<PageResult<AdminUserRow>>(API.users.list, { ...params }),
  detail: (id: string | number) => request.get<UserDetailResponse>(API.users.detail(id)),
  enable: (id: string | number) => request.post<AdminUserRow>(API.users.enable(id)),
  disable: (id: string | number) => request.post<AdminUserRow>(API.users.disable(id)),
};
