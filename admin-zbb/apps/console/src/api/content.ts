import {
  API,
  type SimulationConfig,
  type VirtualCharacter,
  type VirtualCharacterUpsert,
} from '@admin-zbb/contracts';
import { request } from './http';

export const contentApi = {
  characters: () => request.get<VirtualCharacter[]>(API.content.characters),
  createCharacter: (payload: VirtualCharacterUpsert) =>
    request.post<VirtualCharacter>(API.content.characters, payload),
  updateCharacter: (id: string, payload: VirtualCharacterUpsert) =>
    request.put<VirtualCharacter>(API.content.character(id), payload),
  deleteCharacter: (id: string) =>
    request.delete<{ deleted: boolean }>(API.content.character(id)),

  simulationConfig: () => request.get<SimulationConfig>(API.content.simulationConfig),
  saveSimulationConfig: (payload: SimulationConfig) =>
    request.put<SimulationConfig>(API.content.simulationConfig, payload),
};
