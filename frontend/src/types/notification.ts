/**
 * 站内消息（/api/notifications）类型契约。
 * 仅系统反馈：周报生成、连续训练里程碑、徽章解锁。
 */

export type NotificationType = 'weekly_report' | 'streak' | 'badge' | string

export interface NotificationItem {
  id: string
  type: NotificationType
  title: string
  content: string
  /** 点击跳转的小程序页面路径（可空） */
  link?: string | null
  read: boolean
  createdAt: string
}

export interface NotificationListRes {
  code: number
  data: {
    items: NotificationItem[]
    unread: number
  }
}

export interface UnreadCountRes {
  code: number
  data: {
    unread: number
  }
}

export interface MarkReadRes {
  code: number
  data: {
    read?: boolean
    updated?: number
    unread: number
  }
}
