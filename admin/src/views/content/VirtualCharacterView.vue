<template>
  <div class="rt-page">
    <!-- 欢迎横幅 -->
    <div class="rt-page-hero">
      <span class="rt-hero-icon">🎭</span>
      <div class="hero-main">
        <div class="rt-hero-title">虚拟人物</div>
        <div class="rt-hero-desc">破冰分析与模拟训练可选的 AI 角色库</div>
      </div>
      <el-button type="primary" @click="openCreate">➕ 新增人物</el-button>
    </div>

    <el-card shadow="never">
      <template #header>
        <div class="card-header">
          <span class="rt-chart-title">🎭 角色库</span>
          <span class="card-hint">共 {{ rows.length }} 位 · 可编辑兴趣与身份标签</span>
        </div>
      </template>

      <el-table v-loading="loading" :data="rows" border stripe empty-text="暂无虚拟人物">
        <el-table-column label="名称" min-width="150" show-overflow-tooltip>
          <template #default="{ row, $index }">
            <div class="name-cell">
              <span class="name-avatar" :class="avatarTone($index)">{{ avatarChar(row.name) }}</span>
              <span class="name-text">{{ orDash(row.name) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="性格" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ orDash(row.personality) }}</template>
        </el-table-column>
        <el-table-column label="兴趣标签" min-width="180">
          <template #default="{ row }">
            <template v-if="row.interests?.length">
              <el-tag
                v-for="(tag, index) in row.interests"
                :key="tag"
                size="small"
                class="tag-item pastel-tag"
                :class="pastelTagClass(index)"
                disable-transitions
              >
                {{ tag }}
              </el-tag>
            </template>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="身份标签" min-width="180">
          <template #default="{ row }">
            <template v-if="row.labels?.length">
              <el-tag
                v-for="(tag, index) in row.labels"
                :key="tag"
                size="small"
                class="tag-item pastel-tag"
                :class="pastelTagClass(index + 2)"
                disable-transitions
              >
                {{ tag }}
              </el-tag>
            </template>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="简介" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ orDash(row.description) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              link
              type="danger"
              :loading="deletingId === row.id"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog
      v-model="dialogVisible"
      :title="`🎭 ${form.id ? '编辑虚拟人物' : '新增虚拟人物'}`"
      width="580px"
      :close-on-click-modal="false"
      @closed="handleDialogClosed"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="名称" prop="name">
          <el-input
            v-model="form.name"
            maxlength="64"
            show-word-limit
            placeholder="请输入人物名称（必填，不超过 64 字）"
          />
        </el-form-item>
        <el-form-item label="性格" prop="personality">
          <el-input
            v-model="form.personality"
            type="textarea"
            :rows="2"
            placeholder="如：温和内敛，喜欢倾听，偶尔冷幽默"
          />
        </el-form-item>
        <el-form-item label="兴趣标签" prop="interests">
          <el-select
            v-model="form.interests"
            class="w-full"
            multiple
            filterable
            allow-create
            default-first-option
            :reserve-keyword="false"
            placeholder="输入后按回车创建标签"
          />
        </el-form-item>
        <el-form-item label="身份标签" prop="labels">
          <el-select
            v-model="form.labels"
            class="w-full"
            multiple
            filterable
            allow-create
            default-first-option
            :reserve-keyword="false"
            placeholder="输入后按回车创建标签"
          />
        </el-form-item>
        <el-form-item label="简介" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            placeholder="人物背景简介（可选）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import {
  createVirtualCharacter,
  deleteVirtualCharacter,
  fetchVirtualCharacters,
  updateVirtualCharacter
} from '@/api/content'
import type { VirtualCharacter, VirtualCharacterPayload } from '@/types/content'
import { formatDateTime, orDash } from '@/utils/format'

interface CharacterForm {
  id: string
  name: string
  personality: string
  interests: string[]
  labels: string[]
  description: string
}

function emptyForm(): CharacterForm {
  return {
    id: '',
    name: '',
    personality: '',
    interests: [],
    labels: [],
    description: ''
  }
}

const rows = ref<VirtualCharacter[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const submitting = ref(false)
const deletingId = ref('')
const formRef = ref<FormInstance>()
const form = reactive<CharacterForm>(emptyForm())

const rules: FormRules = {
  name: [
    { required: true, whitespace: true, message: '请输入人物名称', trigger: 'blur' },
    { max: 64, message: '名称不超过 64 字', trigger: 'blur' }
  ]
}

/** 名称首字圆形头像的 pastel 色轮换 */
const AVATAR_TONES = ['tone-blue', 'tone-pink', 'tone-mint', 'tone-orange', 'tone-lavender']

function avatarTone(index: number): string {
  return AVATAR_TONES[index % AVATAR_TONES.length]
}

/** 取名称首字作为头像文字 */
function avatarChar(name: string | null | undefined): string {
  const text = (name ?? '').trim()
  return text ? text.slice(0, 1) : '?'
}

/** 兴趣 / 身份标签 pastel 轮换 */
const TAG_TONE_CLASSES = ['is-blue', 'is-pink', 'is-orange', 'is-mint', 'is-lavender']

function pastelTagClass(index: number): string {
  return TAG_TONE_CLASSES[index % TAG_TONE_CLASSES.length]
}

async function loadCharacters() {
  loading.value = true
  try {
    rows.value = await fetchVirtualCharacters()
  } catch {
    // http 拦截器已统一提示
  } finally {
    loading.value = false
  }
}

function openCreate() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function openEdit(row: VirtualCharacter) {
  Object.assign(form, {
    id: row.id,
    name: row.name ?? '',
    personality: row.personality ?? '',
    interests: [...(row.interests ?? [])],
    labels: [...(row.labels ?? [])],
    description: row.description ?? ''
  })
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function handleDialogClosed() {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload: VirtualCharacterPayload = {
    name: form.name.trim(),
    personality: form.personality.trim(),
    interests: form.interests.map((item) => item.trim()).filter(Boolean),
    labels: form.labels.map((item) => item.trim()).filter(Boolean),
    description: form.description.trim()
  }
  submitting.value = true
  try {
    if (form.id) {
      await updateVirtualCharacter(form.id, payload)
      ElMessage.success('虚拟人物已更新')
    } else {
      await createVirtualCharacter(payload)
      ElMessage.success('虚拟人物已新增')
    }
    dialogVisible.value = false
    await loadCharacters()
  } catch {
    // 400 等校验失败已由 http 拦截器统一提示，弹窗保持打开便于修正
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: VirtualCharacter) {
  try {
    await ElMessageBox.confirm(
      `确定删除虚拟人物「${row.name}」吗？删除后不可恢复。`,
      '删除虚拟人物',
      {
        type: 'warning',
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        confirmButtonClass: 'el-button--danger'
      }
    )
  } catch {
    return
  }
  deletingId.value = row.id
  try {
    await deleteVirtualCharacter(row.id)
    ElMessage.success('虚拟人物已删除')
    await loadCharacters()
  } catch {
    // http 拦截器已统一提示
  } finally {
    deletingId.value = ''
  }
}

onMounted(loadCharacters)
</script>

<style scoped>
.hero-main {
  flex: 1;
  min-width: 0;
}
.card-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.card-hint {
  font-size: 12px;
  color: var(--rt-text-muted);
}

/* ── 名称列：首字头像 + 加粗名称 ── */
.name-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}
.name-avatar {
  flex: none;
  width: 30px;
  height: 30px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  font-size: 13px;
  font-weight: 700;
  line-height: 1;
}
.tone-blue {
  background: #e8f4ff;
  color: #1e88e5;
}
.tone-pink {
  background: #ffe8f2;
  color: #e91e8c;
}
.tone-mint {
  background: #e6fbf3;
  color: #059669;
}
.tone-orange {
  background: #fff3e0;
  color: #f57c00;
}
.tone-lavender {
  background: #f3eeff;
  color: #7c3aed;
}
.name-text {
  font-weight: 600;
  color: var(--rt-text);
}

/* ── pastel 标签 ── */
.tag-item {
  margin-right: 6px;
  margin-bottom: 4px;
}
.tag-item:last-child {
  margin-right: 0;
}
.pastel-tag {
  border: none;
  font-weight: 500;
}
.pastel-tag.is-blue {
  background: #e8f4ff;
  color: #1e88e5;
}
.pastel-tag.is-pink {
  background: #ffe8f2;
  color: #e91e8c;
}
.pastel-tag.is-orange {
  background: #fff3e0;
  color: #f57c00;
}
.pastel-tag.is-mint {
  background: #e8fbf3;
  color: #059669;
}
.pastel-tag.is-lavender {
  background: #f3eeff;
  color: #7c3aed;
}

.muted {
  color: var(--rt-text-muted);
}
.w-full {
  width: 100%;
}
</style>
