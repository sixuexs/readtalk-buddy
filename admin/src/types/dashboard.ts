/** 数据总览仪表盘类型（契约见后端 AdminDashboardController） */

export interface DashboardCounts {
  conversationsTotal: number
  conversationsScored: number
  conversationsUnscored: number
  originSimulation: number
  originOffline: number
  contactsTotal: number
  virtualCharactersTotal: number
  warningsTotal: number
}

/** 五维均分（后端评分对象口径：共情维度为驼峰 empathyListening） */
export interface DimensionAvgs {
  clarity: number
  logicality: number
  empathyListening: number
  interactivity: number
  relaxation: number
}

/** 分数段 / 亲密度分布通用项 */
export interface DistributionItem {
  label: string
  count: number
}

/** 总分趋势点（最近 20 场已评分，时间正序） */
export interface ScoreTrendItem {
  sessionId: string
  theme: string
  score: number
  /** ISO 日期时间字符串 */
  createdAt: string
}

/** 16 项子技能均分 */
export interface SubSkillAvgItem {
  key: string
  cnName: string
  /** clarity | logicality | empathy_listening | interactivity | relaxation */
  dimension: string
  /** null = 样本不足 */
  avg: number | null
  sampleCount: number
}

export interface DashboardGrowth {
  streakDays: number
  bestStreak: number
  badgesCount: number
}

export interface DashboardScoreSection {
  overallAvg: number
  dimensionAvgs: DimensionAvgs
  distribution: DistributionItem[]
  trend: ScoreTrendItem[]
}

export interface DashboardOverview {
  counts: DashboardCounts
  score: DashboardScoreSection
  subSkills: SubSkillAvgItem[]
  intimacyDistribution: DistributionItem[]
  growth: DashboardGrowth
}
