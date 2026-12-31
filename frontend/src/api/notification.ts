import type {
  NotificationListRes,
  UnreadCountRes,
  MarkReadRes,
} from '@/types/notification'
import { request } from '@/utils/request'

/** 我的消息列表（新→旧）+ 未读数 */
export function getNotifications(limit = 30): Promise<NotificationListRes> {
  return request<NotificationListRes>({
    url: '/api/notifications',
    method: 'GET',
    data: { limit },
  })
}

/** 未读数（首页 / 个人中心角标） */
export function getUnreadNotificationCount(): Promise<UnreadCountRes> {
  return request<UnreadCountRes>({
    url: '/api/notifications/unread-count',
    method: 'GET',
  })
}

/** 标记单条已读 */
export function markNotificationRead(id: string): Promise<MarkReadRes> {
  return request<MarkReadRes>({
    url: `/api/notifications/${encodeURIComponent(id)}/read`,
    method: 'POST',
  })
}

/** 全部已读 */
export function markAllNotificationsRead(): Promise<MarkReadRes> {
  return request<MarkReadRes>({
    url: '/api/notifications/read-all',
    method: 'POST',
  })
}
