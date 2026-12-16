/**
 * 内容配置（虚拟人物 / 情景模拟配置）相关类型。
 *
 * 字段契约与后端 AdminContentController 严格对应。
 */

/** 虚拟人物：VirtualCharacterDocument 的镜像 */
export interface VirtualCharacter {
  id: string
  name: string
  personality: string | null
  interests: string[]
  labels: string[]
  description: string | null
  createdAt: string
  updatedAt: string
}

/** POST/PUT /virtual-characters 请求体（name 必填 ≤64 字） */
export interface VirtualCharacterPayload {
  name: string
  personality: string
  interests: string[]
  labels: string[]
  description: string
}

/** DELETE /virtual-characters/{id} 返回 */
export interface DeleteVirtualCharacterResult {
  deleted: boolean
}

/** 情景模拟配置项（主题 / 角色性格） */
export interface SimulationConfigItem {
  name: string
  enabled: boolean
  sort: number
}

/** GET /simulation-config 返回（单文档 id="default"） */
export interface SimulationConfig {
  id: string
  themes: SimulationConfigItem[]
  personalities: SimulationConfigItem[]
  updatedAt: string
}

/** PUT /simulation-config 请求体（按当前行序重排 sort 后整份提交） */
export interface SimulationConfigPayload {
  themes: SimulationConfigItem[]
  personalities: SimulationConfigItem[]
}
