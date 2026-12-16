<template>
  <div class="rt-page" v-loading="loading" element-loading-text="加载中...">
    <!-- 欢迎横幅 -->
    <div class="rt-page-hero">
      <span class="rt-hero-icon">⚙️</span>
      <div class="hero-main">
        <div class="rt-hero-title">模拟配置</div>
        <div class="rt-hero-desc">主题 × 角色性格 · 保存后小程序立即生效</div>
      </div>
      <span class="hero-total">
        <span class="hero-total-value">{{ themes.length + personalities.length }}</span>
        <span class="hero-total-label">项配置</span>
      </span>
    </div>

    <el-row :gutter="16" class="config-row">
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="config-card">
          <template #header>
            <div class="card-header">
              <span class="rt-chart-title">📚 主题选项</span>
              <div class="header-actions">
                <span class="card-hint">共 {{ themes.length }} 项</span>
                <el-button type="primary" plain size="small" @click="addRow(themes)">
                  添加一行
                </el-button>
              </div>
            </div>
          </template>
          <el-table :data="themes" border size="small" empty-text="暂无主题，请添加" class="config-table">
            <el-table-column label="名称" min-width="170">
              <template #default="{ row }">
                <el-input v-model="row.name" maxlength="64" placeholder="请输入名称" />
              </template>
            </el-table-column>
            <el-table-column label="启用" width="80" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.enabled" />
              </template>
            </el-table-column>
            <el-table-column label="排序" width="130" align="center">
              <template #default="{ $index }">
                <el-button link type="primary" :disabled="$index === 0" @click="moveRow(themes, $index, -1)">
                  上移
                </el-button>
                <el-button
                  link
                  type="primary"
                  :disabled="$index === themes.length - 1"
                  @click="moveRow(themes, $index, 1)"
                >
                  下移
                </el-button>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="removeRow(themes, $index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="config-card">
          <template #header>
            <div class="card-header">
              <span class="rt-chart-title">🎭 角色性格</span>
              <div class="header-actions">
                <span class="card-hint">共 {{ personalities.length }} 项</span>
                <el-button type="primary" plain size="small" @click="addRow(personalities)">
                  添加一行
                </el-button>
              </div>
            </div>
          </template>
          <el-table
            :data="personalities"
            border
            size="small"
            empty-text="暂无性格，请添加"
            class="config-table"
          >
            <el-table-column label="名称" min-width="170">
              <template #default="{ row }">
                <el-input v-model="row.name" maxlength="64" placeholder="请输入名称" />
              </template>
            </el-table-column>
            <el-table-column label="启用" width="80" align="center">
              <template #default="{ row }">
                <el-switch v-model="row.enabled" />
              </template>
            </el-table-column>
            <el-table-column label="排序" width="130" align="center">
              <template #default="{ $index }">
                <el-button link type="primary" :disabled="$index === 0" @click="moveRow(personalities, $index, -1)">
                  上移
                </el-button>
                <el-button
                  link
                  type="primary"
                  :disabled="$index === personalities.length - 1"
                  @click="moveRow(personalities, $index, 1)"
                >
                  下移
                </el-button>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="80" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="removeRow(personalities, $index)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <div class="save-bar">
      <span class="save-hint">💡 提交时会按当前行序重新编号 sort（0..n-1）</span>
      <el-button type="primary" :loading="saving" @click="handleSave">💾 保存配置</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchSimulationConfig, saveSimulationConfig } from '@/api/content'
import type { SimulationConfigItem, SimulationConfigPayload } from '@/types/content'

const themes = ref<SimulationConfigItem[]>([])
const personalities = ref<SimulationConfigItem[]>([])
const loading = ref(false)
const saving = ref(false)

function renumber(list: SimulationConfigItem[]) {
  list.forEach((item, index) => {
    item.sort = index
  })
}

async function loadConfig() {
  loading.value = true
  try {
    const config = await fetchSimulationConfig()
    themes.value = (config.themes ?? []).map((item) => ({ ...item }))
    personalities.value = (config.personalities ?? []).map((item) => ({ ...item }))
    renumber(themes.value)
    renumber(personalities.value)
  } catch {
    // http 拦截器已统一提示
  } finally {
    loading.value = false
  }
}

function addRow(list: SimulationConfigItem[]) {
  list.push({ name: '', enabled: true, sort: list.length })
  renumber(list)
}

function removeRow(list: SimulationConfigItem[], index: number) {
  list.splice(index, 1)
  renumber(list)
}

function moveRow(list: SimulationConfigItem[], index: number, delta: number) {
  const target = index + delta
  if (target < 0 || target >= list.length) return
  const current = list[index]
  list[index] = list[target]
  list[target] = current
  renumber(list)
}

function buildPayload(list: SimulationConfigItem[]): SimulationConfigItem[] {
  return list.map((item, index) => ({
    name: item.name.trim(),
    enabled: item.enabled,
    sort: index
  }))
}

async function handleSave() {
  saving.value = true
  try {
    const payload: SimulationConfigPayload = {
      themes: buildPayload(themes.value),
      personalities: buildPayload(personalities.value)
    }
    await saveSimulationConfig(payload)
    ElMessage.success('模拟配置已保存')
    await loadConfig()
  } catch {
    // 400（非空/去重/至少 1 启用）由 http 拦截器统一提示
  } finally {
    saving.value = false
  }
}

onMounted(loadConfig)
</script>

<style scoped>
.hero-main {
  flex: 1;
  min-width: 0;
}
.hero-total {
  margin-left: auto;
  display: inline-flex;
  align-items: baseline;
  gap: 4px;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.78);
  border: 1px solid rgba(255, 255, 255, 0.95);
  box-shadow: 0 2px 10px rgba(59, 158, 255, 0.14);
}
.hero-total-value {
  font-size: 20px;
  font-weight: 700;
  color: var(--rt-primary-dark);
  line-height: 1.2;
}
.hero-total-label {
  font-size: 12px;
  color: var(--rt-text-secondary);
}
.config-card {
  height: 100%;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.card-hint {
  font-size: 12px;
  color: var(--rt-text-muted);
}

/* 行 hover 浅蓝底 + 圆角输入框随全局 */
.config-table {
  --el-table-row-hover-bg-color: #f3f9ff;
}
.config-table :deep(.el-table__row:hover > td.el-table__cell) {
  background: #f3f9ff;
}
.config-table :deep(.el-input__wrapper) {
  border-radius: 10px;
}

/* 底部保存条：pastel 渐变 + 柔影 */
.save-bar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  flex-wrap: wrap;
  padding: 14px 18px;
  border-radius: 16px;
  background: linear-gradient(135deg, #e8f4ff 0%, #f3eeff 55%, #ffe8f2 100%);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: var(--rt-card-shadow);
}
.save-hint {
  margin-right: auto;
  font-size: 12px;
  color: var(--rt-text-secondary);
}
@media (max-width: 1199px) {
  .config-row :deep(.el-col:first-child) {
    margin-bottom: 16px;
  }
}
</style>
