<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { ElMessage, ElMessageBox } from 'element-plus';
import type { FormInstance, FormRules } from 'element-plus';
import { Plus, Refresh } from '@element-plus/icons-vue';
import type { VirtualCharacter, VirtualCharacterUpsert } from '@admin-zbb/contracts';
import { contentApi } from '@/api/content';
import { ApiError } from '@/api/http';
import { formatTime } from '@/utils/format';

const items = ref<VirtualCharacter[]>([]);
const loading = ref(false);
const error = ref('');

async function load(): Promise<void> {
  loading.value = true;
  error.value = '';
  try {
    items.value = await contentApi.characters();
  } catch (err) {
    items.value = [];
    error.value = err instanceof ApiError ? err.message : '加载虚拟人物失败';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  void load();
});

/* ───────────── 新增 / 编辑 ───────────── */

const dialogVisible = ref(false);
const saving = ref(false);
const editId = ref<string | null>(null);
const formRef = ref<FormInstance>();
const form = reactive({
  name: '',
  personality: '',
  interestsText: '',
  labelsText: '',
  description: '',
});
const rules: FormRules = {
  name: [
    { required: true, message: '请输入人物名', trigger: 'blur' },
    { max: 64, message: '人物名不超过 64 字', trigger: 'blur' },
  ],
};

function splitTags(text: string): string[] {
  return text
    .split(/[,，、\n]+/)
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
}

function openCreate(): void {
  editId.value = null;
  form.name = '';
  form.personality = '';
  form.interestsText = '';
  form.labelsText = '';
  form.description = '';
  dialogVisible.value = true;
}

function openEdit(row: any): void {
  editId.value = row.id;
  form.name = row.name ?? '';
  form.personality = row.personality ?? '';
  form.interestsText = (row.interests ?? []).join('、');
  form.labelsText = (row.labels ?? []).join('、');
  form.description = row.description ?? '';
  dialogVisible.value = true;
}

async function submit(): Promise<void> {
  if (!formRef.value) {
    return;
  }
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) {
    return;
  }
  const payload: VirtualCharacterUpsert = {
    name: form.name.trim(),
    personality: form.personality.trim() || null,
    interests: splitTags(form.interestsText),
    labels: splitTags(form.labelsText),
    description: form.description.trim() || null,
  };
  saving.value = true;
  try {
    if (editId.value) {
      await contentApi.updateCharacter(editId.value, payload);
      ElMessage.success('已保存');
    } else {
      await contentApi.createCharacter(payload);
      ElMessage.success('已新增');
    }
    dialogVisible.value = false;
    await load();
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '保存失败');
  } finally {
    saving.value = false;
  }
}

async function remove(row: any): Promise<void> {
  try {
    await ElMessageBox.confirm(`确定删除虚拟人物「${row.name}」吗？删除后不可恢复。`, '删除虚拟人物', {
      type: 'warning',
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
    });
  } catch {
    return;
  }
  try {
    await contentApi.deleteCharacter(row.id);
    ElMessage.success('已删除');
    await load();
  } catch (err) {
    ElMessage.error(err instanceof ApiError ? err.message : '删除失败');
  }
}
</script>

<template>
  <div class="tab-stack">
    <section class="panel filter-bar" style="justify-content: flex-end">
      <el-button :loading="loading" @click="load">
        <el-icon v-if="!loading" style="margin-right: 4px"><Refresh /></el-icon>刷新
      </el-button>
      <el-button type="primary" @click="openCreate">
        <el-icon style="margin-right: 4px"><Plus /></el-icon>新增人物
      </el-button>
    </section>

    <el-alert v-if="error" :title="error" type="error" show-icon :closable="false" />

    <section class="panel table-panel">
      <el-table v-loading="loading" :data="items" row-key="id" stripe>
        <el-table-column label="人物名" min-width="120" prop="name" />
        <el-table-column label="性格" min-width="140">
          <template #default="scope">{{ scope.row.personality || '—' }}</template>
        </el-table-column>
        <el-table-column label="兴趣" min-width="160">
          <template #default="scope">
            <div class="tag-row">
              <span v-for="i in scope.row.interests ?? []" :key="i" class="soft-tag">{{ i }}</span>
              <span v-if="!(scope.row.interests ?? []).length" class="muted-tip">—</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="标签" min-width="140">
          <template #default="scope">
            <div class="tag-row">
              <span v-for="l in scope.row.labels ?? []" :key="l" class="soft-tag">{{ l }}</span>
              <span v-if="!(scope.row.labels ?? []).length" class="muted-tip">—</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="简介" min-width="180">
          <template #default="scope">{{ scope.row.description || '—' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="scope"><span class="mono">{{ formatTime(scope.row.updatedAt) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="scope">
            <el-button link type="primary" size="small" @click="openEdit(scope.row)">编辑</el-button>
            <el-button link type="danger" size="small" @click="remove(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="!loading && items.length === 0" class="muted-tip" style="padding: 12px">暂无虚拟人物</p>
    </section>

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑虚拟人物' : '新增虚拟人物'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="人物名" prop="name">
          <el-input v-model="form.name" maxlength="64" show-word-limit placeholder="如：林小满" />
        </el-form-item>
        <el-form-item label="性格">
          <el-input v-model="form.personality" placeholder="如：乐观开朗的自来熟" />
        </el-form-item>
        <el-form-item label="兴趣">
          <el-input v-model="form.interestsText" placeholder="用逗号或顿号分隔，如：读书、徒步" />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.labelsText" placeholder="用逗号或顿号分隔，如：程序员、夜猫子" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="人物简介（选填）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
