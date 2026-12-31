<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { Plus, Refresh } from '@element-plus/icons-vue';
import type { SimulationConfig, SimulationConfigItem } from '@admin-zbb/contracts';
import { contentApi } from '@/api/content';
import { ApiError } from '@/api/http';

interface EditableItem extends SimulationConfigItem {
  _key: number;
}

let keySeed = 0;

const loading = ref(false);
const saving = ref(false);
const error = ref('');
const updatedAt = ref<string | null>(null);
const themes = ref<EditableItem[]>([]);
const personalities = ref<EditableItem[]>([]);

function toEditable(list: SimulationConfigItem[]): EditableItem[] {
  return [...list]
    .sort((a, b) => a.sort - b.sort)
    .map((item) => ({ ...item, _key: keySeed++ }));
}

function applyConfig(config: SimulationConfig): void {
  themes.value = toEditable(config.themes ?? []);
  personalities.value = toEditable(config.personalities ?? []);
  updatedAt.value = config.updatedAt;
}

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    applyConfig(await contentApi.simulationConfig());
  } catch (err) {
    error.value = err instanceof ApiError ? err.message : '加载情景模拟配置失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});

function addItem(list: EditableItem[]): void {
  list.push({ name: '', enabled: true, sort: list.length, _key: keySeed++ });
}

function removeItem(list: EditableItem[], index: number): void {
  list.splice(index, 1);
}

function validateList(list: EditableItem[], label: string): string | null {
  if (list.length === 0) {
    return `${label}列表不能为空`;
  }
  const seen = new Set<string>();
  for (let i = 0; i < list.length; i++) {
    const name = list[i].name.trim();
    if (!name) {
      return `第 ${i + 1} 行${label}名称不能为空`;
    }
    if (seen.has(name)) {
      return `${label}名称重复：${name}`;
    }
    seen.add(name);
  }
  if (!list.some((i) => i.enabled)) {
    return `${label}至少需要启用一项`;
  }
  return null;
}

async function save(): Promise<void> {
  const themeError = validateList(themes.value, '主题');
  if (themeError) {
    ElMessage.warning(themeError);
    return;
  }
  const personalityError = validateList(personalities.value, '性格');
  if (personalityError) {
    ElMessage.warning(personalityError);
    return;
  }
  saving.value = true;
  try {
    const payload: SimulationConfig = {
      id: 'default',
      themes: themes.value.map((t, i) => ({ name: t.name.trim(), enabled: t.enabled, sort: i })),
      personalities: personalities.value.map((p, i) => ({ name: p.name.trim(), enabled: p.enabled, sort: i })),
      updatedAt: updatedAt.value,
    };
    applyConfig(await contentApi.saveSimulationConfig(payload));
    ElMessage.success('配置已保存，用户端将读取最新配置');
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '保存失败');
  } finally {
    saving.value = false;
  }
}
</script>

<template>
  <div class="tab-stack">
    <section class="panel filter-bar" style="justify-content: flex-end">
      <el-button :loading="loading" @click="load">
        <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>重新加载
      </el-button>
      <el-button type="primary" :loading="saving" @click="save">保存配置</el-button>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <div class="detail-two-col">
      <section class="panel">
        <header class="panel-head">
          <div>
            <h3 class="panel-title">对话主题</h3>
            <p class="panel-sub">共 {{ themes.length }} 项 · 可拖动排序值控制展示顺序</p>
          </div>
          <el-button size="small" @click="addItem(themes)">
            <el-icon style="margin-right: 4px"><Plus /></el-icon>添加主题
          </el-button>
        </header>
        <el-table :data="themes" row-key="_key" size="small" stripe>
          <el-table-column label="顺序" width="84">
            <template #default="scope">
              <el-input-number v-model="scope.row.sort" :min="0" :max="99" size="small" controls-position="right" style="width: 64px" />
            </template>
          </el-table-column>
          <el-table-column label="名称" min-width="160">
            <template #default="scope">
              <el-input v-model="scope.row.name" size="small" placeholder="主题名称" maxlength="30" />
            </template>
          </el-table-column>
          <el-table-column label="启用" width="76">
            <template #default="scope">
              <el-switch v-model="scope.row.enabled" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70">
            <template #default="scope">
              <el-button link type="danger" size="small" @click="removeItem(themes, scope.$index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section class="panel">
        <header class="panel-head">
          <div>
            <h3 class="panel-title">对方性格</h3>
            <p class="panel-sub">共 {{ personalities.length }} 项 · 至少保留一项启用</p>
          </div>
          <el-button size="small" @click="addItem(personalities)">
            <el-icon style="margin-right: 4px"><Plus /></el-icon>添加性格
          </el-button>
        </header>
        <el-table :data="personalities" row-key="_key" size="small" stripe>
          <el-table-column label="顺序" width="84">
            <template #default="scope">
              <el-input-number v-model="scope.row.sort" :min="0" :max="99" size="small" controls-position="right" style="width: 64px" />
            </template>
          </el-table-column>
          <el-table-column label="名称" min-width="160">
            <template #default="scope">
              <el-input v-model="scope.row.name" size="small" placeholder="性格描述" maxlength="30" />
            </template>
          </el-table-column>
          <el-table-column label="启用" width="76">
            <template #default="scope">
              <el-switch v-model="scope.row.enabled" />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="70">
            <template #default="scope">
              <el-button link type="danger" size="small" @click="removeItem(personalities, scope.$index)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>
  </div>
</template>
