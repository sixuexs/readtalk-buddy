import type {
  SendMessageReq,
  SendMessageRes,
  HistoryRes,
  ScenarioRes,
  ConfigRes,
  StartSimulationReq,
  StartSimulationRes,
  SessionListRes,
  ScoreRes,
  SelfReviewRes,
  IceBreakReq,
  IceBreakRes,
  IceBreakRefreshReq,
  IceBreakRefreshRes,
  VirtualCharacter,
  VirtualCharacterListRes,
} from '@/types/simulation'
import { request } from '@/utils/request'

// 获取可选的模拟主题与性格配置
export function getConfig(): Promise<ConfigRes> {
  return request<ConfigRes>({ url: '/api/simulation/config', method: 'GET' })
}

// 开始模拟：提交主题与性格，获取 AI 开场白 + sessionId
export function startSimulation(body: StartSimulationReq): Promise<StartSimulationRes> {
  return request<StartSimulationRes>({
    url: '/api/simulation/start',
    method: 'POST',
    data: body,
  })
}

// 发送消息，获取 AI 回复
export function sendMessage(body: SendMessageReq): Promise<SendMessageRes> {
  return request<SendMessageRes>({
    url: '/api/simulation/send',
    method: 'POST',
    data: body,
  })
}

// 获取会话历史消息列表
export function getHistory(sessionId: string): Promise<HistoryRes> {
  return request<HistoryRes>({
    url: '/api/simulation/history',
    method: 'GET',
    data: { sessionId },
    timeout: 15000,
  })
}

// 获取场景基本信息
export function getScenario(scenarioId: string): Promise<ScenarioRes> {
  return request<ScenarioRes>({
    url: '/api/simulation/scenario',
    method: 'GET',
    data: { scenarioId },
  })
}

// AI 评分（LLM 同步调用，耗时较长：显式超时，避免前端无限转圈）
export function scoreConversation(sessionId: string): Promise<ScoreRes> {
  return request<ScoreRes>({
    url: `/api/simulation/score?sessionId=${sessionId}`,
    method: 'POST',
    timeout: 120000,
  })
}

// 保存会后复盘自评（状态标签 + 评语）
export function saveSelfReview(
  sessionId: string,
  selfState: string,
  selfComment: string,
): Promise<SelfReviewRes> {
  return request<SelfReviewRes>({
    url: `/api/simulation/self-review?sessionId=${sessionId}`,
    method: 'POST',
    data: { selfState, selfComment },
  })
}

// 获取当前登录用户的会话摘要列表
export function getSessions(): Promise<SessionListRes> {
  return request<SessionListRes>({ url: '/api/simulation/sessions', method: 'GET' })
}

// 删除会话（后端同步删除 + 联动重算关联书友亲密度）
export function deleteSession(
  sessionId: string,
): Promise<{ code: number; data: { deleted: boolean; sessionId: string } }> {
  return request({
    url: `/api/simulation/sessions/${sessionId}`,
    method: 'DELETE',
  })
}

// 生成/更新用户画像（AI 提升计划）
export function assessProfile(): Promise<{ code: number; data: Record<string, unknown> }> {
  return request({
    url: '/api/simulation/profile/assess',
    method: 'POST',
    timeout: 120000,
  })
}

// 破冰分析
export function icebreakAnalysis(body: IceBreakReq): Promise<IceBreakRes> {
  return request<IceBreakRes>({
    url: '/api/simulation/icebreak',
    method: 'POST',
    data: body,
  })
}

// 单类建议再生成（不建联系人）
export function icebreakRefresh(body: IceBreakRefreshReq): Promise<IceBreakRefreshRes> {
  return request<IceBreakRefreshRes>({
    url: '/api/simulation/icebreak/refresh',
    method: 'POST',
    data: body,
  })
}

// ──── 虚拟人物管理 ────

// 获取虚拟人物列表
export function getVirtualCharacters(): Promise<VirtualCharacterListRes> {
  return request<VirtualCharacterListRes>({
    url: '/api/simulation/virtual-characters',
    method: 'GET',
  })
}

// 新增虚拟人物
export function createVirtualCharacter(body: {
  name: string
  personality: string
  interests: string[]
  labels: string[]
  description?: string
}): Promise<{ code: number; data: VirtualCharacter }> {
  return request({
    url: '/api/simulation/virtual-characters',
    method: 'POST',
    data: body,
  })
}

// 删除虚拟人物
export function deleteVirtualCharacter(
  id: string,
): Promise<{ code: number; data: { deleted: boolean } }> {
  return request({
    url: `/api/simulation/virtual-characters/${id}`,
    method: 'DELETE',
  })
}
