<template>
  <div class="chat-replay">
    <el-empty v-if="!messages.length" description="暂无消息记录" :image-size="80" />
    <div v-else class="msg-list">
      <div
        v-for="msg in messages"
        :key="msg.messageOrder"
        class="msg-row"
        :class="msg.role === 'self' ? 'is-self' : 'is-other'"
      >
        <el-avatar :size="34" :src="msg.avatar || undefined" class="msg-avatar">
          {{ msg.role === 'self' ? '我' : '对' }}
        </el-avatar>
        <div class="msg-body">
          <div class="msg-meta">
            {{ msg.role === 'self' ? '我' : '对方' }} · 第 {{ msg.messageOrder }} 条 ·
            {{ formatDateTime(msg.timestamp) }}
          </div>
          <div class="msg-bubble">{{ msg.content }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { ChatMessage } from '@/types/conversations'
import { formatDateTime } from '@/utils/format'

defineProps<{ messages: ChatMessage[] }>()
</script>

<style scoped>
.chat-replay {
  width: 100%;
}
.msg-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 620px;
  overflow-y: auto;
  padding: 6px 4px;
}
.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}
.msg-row.is-self {
  flex-direction: row-reverse;
  margin-left: auto;
}
.msg-avatar {
  flex: none;
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  border: 2px solid #fff;
  background: linear-gradient(135deg, #ffb1cf, #ff7eb3);
  box-shadow: 0 3px 10px rgba(255, 126, 179, 0.22);
}
.msg-row.is-self .msg-avatar {
  background: linear-gradient(135deg, #6bb8ff, #2196f3);
  box-shadow: 0 3px 10px rgba(59, 158, 255, 0.28);
}
.msg-body {
  display: flex;
  flex-direction: column;
  min-width: 0;
  max-width: 72%;
}
.msg-row.is-self .msg-body {
  align-items: flex-end;
}
.msg-meta {
  margin-bottom: 4px;
  font-size: 11px;
  color: #8e9dab;
}
.msg-row.is-self .msg-meta {
  text-align: right;
}
.msg-bubble {
  max-width: 100%;
  padding: 10px 14px;
  border-radius: 14px;
  font-size: 14px;
  line-height: 1.65;
  color: var(--rt-text);
  white-space: pre-wrap;
  word-break: break-word;
}
.msg-row.is-other .msg-bubble {
  background: #fff;
  border: 1px solid #f0e4f0;
  border-top-left-radius: 4px;
  box-shadow: 0 4px 14px rgba(255, 126, 179, 0.08);
}
.msg-row.is-self .msg-bubble {
  color: #fff;
  background: linear-gradient(135deg, #6bb8ff, #2196f3);
  border: none;
  border-top-right-radius: 4px;
  box-shadow: 0 4px 14px rgba(59, 158, 255, 0.25);
}
</style>
