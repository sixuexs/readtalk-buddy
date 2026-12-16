<template>
  <el-table :data="items" border stripe size="small" class="evidence-table">
    <el-table-column label="子技能" width="150">
      <template #default="{ row }">
        <el-tag effect="light" class="subskill-tag" disable-transitions>
          {{ subSkillLabel(row.subSkill) }}
        </el-tag>
      </template>
    </el-table-column>
    <el-table-column label="原话" min-width="220">
      <template #default="{ row }">
        <div class="quote">{{ orDash(row.quote) }}</div>
        <div v-if="row.messageOrder !== null && row.messageOrder !== undefined" class="msg-order">
          第 {{ row.messageOrder }} 条消息
        </div>
      </template>
    </el-table-column>
    <el-table-column label="问题" min-width="200" show-overflow-tooltip>
      <template #default="{ row }">{{ orDash(row.issue) }}</template>
    </el-table-column>
    <el-table-column label="改写示范" min-width="240" show-overflow-tooltip>
      <template #default="{ row }">{{ orDash(row.rewrite) }}</template>
    </el-table-column>
    <el-table-column label="极性" width="90" align="center">
      <template #default="{ row }">
        <el-tag
          :type="polarityTagType(row.polarity)"
          effect="light"
          class="polarity-tag"
          disable-transitions
        >
          {{ polarityLabel(row.polarity) }}
        </el-tag>
      </template>
    </el-table-column>
    <template #empty>暂无证据链数据</template>
  </el-table>
</template>

<script setup lang="ts">
import type { ConversationEvaluationEvidence } from '@/types/conversations'
import { subSkillLabel } from '@/types/conversations'
import { orDash } from '@/utils/format'

defineProps<{ items: ConversationEvaluationEvidence[] }>()

function polarityTagType(polarity: string): 'danger' | 'success' | 'info' {
  if (polarity === 'negative') return 'danger'
  if (polarity === 'positive') return 'success'
  return 'info'
}

function polarityLabel(polarity: string): string {
  if (polarity === 'negative') return '负向'
  if (polarity === 'positive') return '正向'
  return polarity || '—'
}
</script>

<style scoped>
.evidence-table :deep(.el-table__cell) {
  border-color: #f5f0fa;
}
.subskill-tag.el-tag {
  border-radius: 999px;
  font-weight: 600;
  background: #e8f4ff;
  color: #1e88e5;
}
.quote {
  position: relative;
  padding: 6px 12px 6px 14px;
  border-radius: 8px;
  background: linear-gradient(90deg, rgba(59, 158, 255, 0.08), rgba(255, 126, 179, 0.05));
  color: var(--rt-text);
  line-height: 1.55;
}
.quote::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 7px;
  bottom: 7px;
  width: 3px;
  border-radius: 3px;
  background: linear-gradient(180deg, #3b9eff, #ff7eb3);
}
.msg-order {
  margin-top: 4px;
  font-size: 12px;
  color: var(--rt-text-muted);
}
.polarity-tag.el-tag {
  border-radius: 999px;
  font-weight: 600;
}
</style>
