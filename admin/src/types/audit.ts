/** 管理后台审计日志条目 */
export interface AdminAuditLog {
  id: string
  username: string
  action: string
  targetType: string | null
  targetId: string | null
  detail: string | null
  ip: string | null
  /** ISO 本地日期时间字符串 */
  createdAt: string
}

/** 审计动作 → 中文标签；未知动作原样展示 */
export const ACTION_LABELS: Record<string, string> = {
  login: '登录',
  login_failed: '登录失败',
  password_change: '修改密码',
  conversation_delete: '删除会话',
  conversation_rescore: '会话重评分',
  contact_dismiss: '预警冷却',
  contact_resume: '恢复提醒',
  contact_recalculate: '亲密度重算',
  contact_delete: '删除联系人',
  character_create: '新增虚拟人物',
  character_update: '编辑虚拟人物',
  character_delete: '删除虚拟人物',
  sim_config_save: '保存模拟配置'
}
