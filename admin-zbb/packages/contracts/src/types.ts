/**
 * admin-zbb 管理员控制台 · 共享契约类型（与根后端 /api/admin/** 响应模型对齐）。
 */
import type { DimensionKey } from './constants';

/* ───────────────────────── 通用 ───────────────────────── */

export interface PageResult<T> {
  list: T[];
  total: number;
  page: number;
  size: number;
}

/* ───────────────────────── 认证 ───────────────────────── */

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResult {
  token: string;
  username: string;
  /** token 过期时间（epoch 毫秒） */
  expiresAt: number;
}

export interface AdminMe {
  username: string;
}

export interface AdminLogoutResult {
  loggedOut: boolean;
}

/* ───────────────────────── 管理员账号 ───────────────────────── */

export interface AdminAccountRow {
  id: string;
  username: string;
  role: string;
  enabled: boolean;
  /** 是否为当前登录管理员本人（停用 / 重置密码按钮据此禁用） */
  self: boolean;
  lastLoginAt: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface AdminAccountListResult {
  items: AdminAccountRow[];
}

export interface AdminCreateRequest {
  username: string;
  password: string;
}

export interface AdminResetPasswordRequest {
  newPassword: string;
}

/* ───────────────────────── 总览 ───────────────────────── */

export interface DashboardCounts {
  conversationsTotal: number;
  conversationsScored: number;
  conversationsUnscored: number;
  originSimulation: number;
  originOffline: number;
  virtualCharactersTotal: number;
  usersTotal: number;
  usersEnabled: number;
}

export interface DimensionAverages {
  clarity: number;
  logicality: number;
  empathyListening: number;
  interactivity: number;
  relaxation: number;
}

export interface Bucket {
  label: string;
  count: number;
}

export interface TrendPoint {
  sessionId: string;
  theme: string;
  score: number;
  createdAt: string | null;
}

export interface SubSkillStat {
  key: string;
  cnName: string;
  dimension: DimensionKey;
  /** 跨用户画像均值的平均；无样本时为 null */
  avg: number | null;
  sampleCount: number;
}

export interface DashboardOverview {
  counts: DashboardCounts;
  score: {
    overallAvg: number;
    dimensionAvgs: DimensionAverages;
    distribution: Bucket[];
    trend: TrendPoint[];
  };
  subSkills: SubSkillStat[];
  growth: {
    streakDays: number;
    bestStreak: number;
    badgesCount: number;
  };
}

/* ───────────────────────── 用户 ───────────────────────── */

export interface AdminUserRow {
  id: number;
  username: string;
  nickname: string | null;
  avatar: string | null;
  enabled: boolean;
  createdAt: string | null;
  updatedAt: string | null;
  lastLoginAt: string | null;
  conversationsTotal: number;
  conversationsScored: number;
  overallScore: number | null;
}

export interface UserScoreRecord {
  sessionId: string;
  theme: string;
  score: number;
  clarity: number;
  logicality: number;
  empathyListening: number;
  interactivity: number;
  relaxation: number;
  scoredAt: string | null;
}

export interface UserBadgeRecord {
  subSkill: string;
  level: number;
  achievedAt: string | null;
  lastUpgradedAt: string | null;
}

export interface WeeklyGoalSubmission {
  index: number;
  text: string;
  at: string | null;
}

/** 用户画像文档（backend UserProfileDocument）。 */
export interface UserProfileDocument {
  id: string;
  userId: number | null;
  avgClarity: number;
  avgLogicality: number;
  avgEmpathyListening: number;
  avgInteractivity: number;
  avgRelaxation: number;
  overallScore: number;
  scoreHistory: UserScoreRecord[] | null;
  assessment: string | null;
  topStrengths: string[] | null;
  topWeaknesses: string[] | null;
  improvementPlan: string | null;
  weeklyGoals: string[] | null;
  weeklyGoalsStatus: boolean[] | null;
  weeklyGoalSubmissions: WeeklyGoalSubmission[] | null;
  totalSessions: number;
  subSkillAverages: Record<string, number | null> | null;
  subSkillSampleCount: Record<string, number> | null;
  badges: UserBadgeRecord[] | null;
  streakDays: number;
  bestStreak: number;
  lastActiveDate: string | null;
  displayName: string | null;
  biography: string | null;
  status: string | null;
  avatar: string | null;
  personality: string | null;
  interests: string[] | null;
  labels: string[] | null;
  lastUpdated: string | null;
}

export interface UserDetailResponse {
  user: AdminUserRow;
  profile: UserProfileDocument | null;
}

/* ───────────────────────── 内容配置 ───────────────────────── */

export interface VirtualCharacter {
  id: string;
  name: string;
  personality: string | null;
  interests: string[] | null;
  labels: string[] | null;
  description: string | null;
  createdAt: string | null;
  updatedAt: string | null;
}

export interface VirtualCharacterUpsert {
  name: string;
  personality?: string | null;
  interests?: string[];
  labels?: string[];
  description?: string | null;
}

export interface SimulationConfigItem {
  name: string;
  enabled: boolean;
  sort: number;
}

export interface SimulationConfig {
  id: string;
  themes: SimulationConfigItem[];
  personalities: SimulationConfigItem[];
  updatedAt: string | null;
}

/* ───────────────────────── 运营分析 ───────────────────────── */

/** 活跃度总览（GET /api/admin/analytics/overview）。 */
export interface AnalyticsOverview {
  days: number;
  summary: {
    totalUsers: number;
    enabledUsers: number;
    newUsers: number;
    active: AnalyticsActiveUsers;
    training: AnalyticsActiveUsers;
    sessionsTotal: number;
    sessionsScored: number;
    overallAvgScore: number | null;
  };
  daily: AnalyticsDailyPoint[];
}

export interface AnalyticsActiveUsers {
  today: number;
  last7Days: number;
  last30Days: number;
}

export interface AnalyticsDailyPoint {
  /** 本地日期 yyyy-MM-dd */
  date: string;
  newUsers: number;
  activeUsers: number;
  trainingUsers: number;
}

export interface AnalyticsFunnelStep {
  key: string;
  label: string;
  count: number;
  /** 相对注册总数；cohortSize=0 时为 null */
  rate: number | null;
  /** 相对上一步；首步或上一步为 0 时为 null */
  stepRate: number | null;
}

/** 新用户激活漏斗（GET /api/admin/analytics/funnel）。 */
export interface AnalyticsFunnel {
  days: number;
  cohortSize: number;
  steps: AnalyticsFunnelStep[];
}

export interface AnalyticsRetentionCell {
  /** 注册后第几周（0=注册当周） */
  offset: number;
  active: number;
  /** active / registered；registered=0 时为 null */
  rate: number | null;
}

export interface AnalyticsRetentionCohort {
  /** 注册周周一 yyyy-MM-dd */
  week: string;
  registered: number;
  cells: AnalyticsRetentionCell[];
}

/** 注册周 Cohort 留存矩阵（GET /api/admin/analytics/retention）。 */
export interface AnalyticsRetention {
  weeks: number;
  cohorts: AnalyticsRetentionCohort[];
}

export interface AnalyticsContentItem {
  name: string;
  sessions: number;
  scored: number;
  avgScore: number | null;
  eligibleSessions: number;
  followedSessions: number;
  followup7dRate: number | null;
}

/** 主题 / 性格表现与 7 日回访（GET /api/admin/analytics/content）。 */
export interface AnalyticsContent {
  days: number;
  themes: AnalyticsContentItem[];
  personalities: AnalyticsContentItem[];
}

/* ───────────────────────── 审计 ───────────────────────── */

export interface AuditLogItem {
  id: string;
  username: string;
  action: string;
  targetType: string | null;
  targetId: string | null;
  detail: string | null;
  ip: string | null;
  createdAt: string | null;
}
