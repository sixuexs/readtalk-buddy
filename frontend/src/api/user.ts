import type {
  UpdateProfileReq,
  ProfileRes,
  AbilityProfileRes,
  WeeklyGoalsStatusReq,
  WeeklyGoalsStatusRes,
} from '@/types/user'
import type { EvidenceItem } from '@/types/simulation'
import { request } from '@/utils/request'

/** GET /api/user/evidence 响应体（P1-5 勘误 #1） */
export interface EvidenceListRes {
  code: number
  data: { items: EvidenceItem[] }
}

/** 按子技能查历史证据（诊断段下钻用） */
export function getSubSkillEvidence(subSkill: string, limit = 20): Promise<EvidenceListRes> {
  return request<EvidenceListRes>({
    url: '/api/user/evidence',
    method: 'GET',
    data: { subSkill, limit },
  })
}

/** 获取当前登录用户的档案（userId 由后端 token 解析，无需传参） */
export function getUserProfile(): Promise<ProfileRes> {
  return request<ProfileRes>({ url: '/api/user/profile', method: 'GET' })
}

/** 获取当前登录用户的能力画像（提升计划页数据源，同一端点的完整文档） */
export function getAbilityProfile(): Promise<AbilityProfileRes> {
  return request<AbilityProfileRes>({ url: '/api/user/profile', method: 'GET' })
}

/** 更新周目标打卡状态 */
export function updateWeeklyGoalsStatus(body: WeeklyGoalsStatusReq): Promise<WeeklyGoalsStatusRes> {
  return request<WeeklyGoalsStatusRes>({
    url: '/api/user/profile/weekly-goals',
    method: 'PUT',
    data: body,
  })
}

/** 更新用户档案 */
export function updateUserProfile(body: UpdateProfileReq): Promise<ProfileRes> {
  return request<ProfileRes>({
    url: '/api/user/profile',
    method: 'PUT',
    data: body,
  })
}
