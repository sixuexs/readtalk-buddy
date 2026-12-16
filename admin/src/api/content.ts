import { api } from './http'
import type {
  DeleteVirtualCharacterResult,
  SimulationConfig,
  SimulationConfigPayload,
  VirtualCharacter,
  VirtualCharacterPayload
} from '@/types/content'

/** GET /virtual-characters：虚拟人物列表（后端按创建时间倒序） */
export function fetchVirtualCharacters() {
  return api.get<VirtualCharacter[]>('/virtual-characters')
}

/** POST /virtual-characters：新增虚拟人物（name 必填 ≤64 字） */
export function createVirtualCharacter(payload: VirtualCharacterPayload) {
  return api.post<VirtualCharacter>('/virtual-characters', payload)
}

/** PUT /virtual-characters/{id}：编辑虚拟人物 */
export function updateVirtualCharacter(id: string, payload: VirtualCharacterPayload) {
  return api.put<VirtualCharacter>(`/virtual-characters/${encodeURIComponent(id)}`, payload)
}

/** DELETE /virtual-characters/{id}：删除虚拟人物 */
export function deleteVirtualCharacter(id: string) {
  return api.delete<DeleteVirtualCharacterResult>(`/virtual-characters/${encodeURIComponent(id)}`)
}

/** GET /simulation-config：读取情景模拟配置（主题 + 角色性格） */
export function fetchSimulationConfig() {
  return api.get<SimulationConfig>('/simulation-config')
}

/** PUT /simulation-config：整份保存配置（后端校验非空/去重/至少各 1 启用） */
export function saveSimulationConfig(payload: SimulationConfigPayload) {
  return api.put<SimulationConfig>('/simulation-config', payload)
}
