/**
 * admin-zbb 管理员控制台 · 共享契约常量（对齐根后端 Spring Boot /api/admin/**）
 *
 * 说明：控制台不再使用独立契约服务，全部直接调用根后端管理端接口；
 * 错误约定沿用根后端：HTTP 200 + { code, data }，失败时 data = { message }。
 */

export const API_PREFIX = '/api/admin';

/** 五维评价体系（与 backend SubSkillConstants.DIM_* 一致）。 */
export const DIMENSIONS = [
  { key: 'clarity', label: '表达清晰度' },
  { key: 'logicality', label: '逻辑思辨力' },
  { key: 'empathy_listening', label: '共情与倾听' },
  { key: 'interactivity', label: '互动积极性' },
  { key: 'relaxation', label: '情绪松弛度' },
] as const;
export type DimensionKey = (typeof DIMENSIONS)[number]['key'];

/** 五维短名 → 评分/画像文档字段（camelCase）。 */
export const DIMENSION_FIELD = {
  clarity: 'clarity',
  logicality: 'logicality',
  empathy_listening: 'empathyListening',
  interactivity: 'interactivity',
  relaxation: 'relaxation',
} as const;

/** 16 项子技能词典（与 backend SubSkillConstants.ALL 的 key/cnName/dimension 对齐）。 */
export const SUB_SKILLS = [
  { key: 'filler_control', cnName: '填充词控制', dimension: 'clarity' },
  { key: 'point_first', cnName: '观点先行', dimension: 'clarity' },
  { key: 'concrete_wording', cnName: '用词具体', dimension: 'clarity' },
  { key: 'claim_evidence', cnName: '观点-论据配对', dimension: 'logicality' },
  { key: 'structure_linking', cnName: '结构连接', dimension: 'logicality' },
  { key: 'self_consistency', cnName: '前后自洽', dimension: 'logicality' },
  { key: 'emotion_naming', cnName: '情绪命名', dimension: 'empathy_listening' },
  { key: 'paraphrase', cnName: '复述确认', dimension: 'empathy_listening' },
  { key: 'empathic_followup', cnName: '共情追问', dimension: 'empathy_listening' },
  { key: 'active_questioning', cnName: '主动提问', dimension: 'interactivity' },
  { key: 'topic_driving', cnName: '话题推动', dimension: 'interactivity' },
  { key: 'turn_giving', cnName: '发言权让渡', dimension: 'interactivity' },
  { key: 'silence_handling', cnName: '冷场处理', dimension: 'interactivity' },
  { key: 'less_hedging', cnName: '减少道歉退缩词', dimension: 'relaxation' },
  { key: 'self_disclosure', cnName: '敢于自我表露', dimension: 'relaxation' },
  { key: 'non_defensive', cnName: '被质疑不防御', dimension: 'relaxation' },
] as const satisfies ReadonlyArray<{ key: string; cnName: string; dimension: DimensionKey }>;

export const SUB_SKILL_MAP: Record<string, { key: string; cnName: string; dimension: DimensionKey }> =
  Object.fromEntries(SUB_SKILLS.map((s) => [s.key, s]));

/** 管理员审计动作（backend AdminAuditService.record 的 action 枚举）。 */
export const AUDIT_ACTION_LABELS: Record<string, string> = {
  login: '登录成功',
  login_failed: '登录失败',
  logout: '退出登录',
  password_change: '修改密码',
  admin_create: '新增管理员',
  admin_enable: '启用管理员',
  admin_disable: '停用管理员',
  admin_password_reset: '重置管理员密码',
  user_enable: '启用用户',
  user_disable: '停用用户',
  conversation_delete: '删除会话',
  conversation_rescore: '重新评分',
  contact_dismiss: '暂不提醒预警',
  contact_resume: '恢复关系预警',
  contact_recalculate: '重算亲密度',
  contact_delete: '删除联系人',
  character_create: '新增虚拟人物',
  character_update: '编辑虚拟人物',
  character_delete: '删除虚拟人物',
  sim_config_save: '保存情景模拟配置',
};

export function auditActionLabel(action: string): string {
  return AUDIT_ACTION_LABELS[action] ?? action;
}

/** 根后端管理端接口路径（相对 API_PREFIX）。 */
export const API = {
  auth: {
    login: '/auth/login',
    me: '/auth/me',
    password: '/auth/password',
    logout: '/auth/logout',
  },
  admins: {
    list: '/admins',
    enable: (id: string) => `/admins/${id}/enable`,
    disable: (id: string) => `/admins/${id}/disable`,
    resetPassword: (id: string) => `/admins/${id}/reset-password`,
  },
  dashboard: {
    overview: '/dashboard/overview',
  },
  users: {
    list: '/users',
    detail: (id: string | number) => `/users/${id}`,
    enable: (id: string | number) => `/users/${id}/enable`,
    disable: (id: string | number) => `/users/${id}/disable`,
  },
  content: {
    characters: '/virtual-characters',
    character: (id: string) => `/virtual-characters/${id}`,
    simulationConfig: '/simulation-config',
  },
  audit: {
    logs: '/audit-logs',
  },
  analytics: {
    overview: '/analytics/overview',
    funnel: '/analytics/funnel',
    retention: '/analytics/retention',
    content: '/analytics/content',
  },
} as const;
