<template>
  <div class="stat-card" :class="`tone-${tone}`">
    <div class="stat-top">
      <div class="stat-label">{{ label }}</div>
      <div v-if="icon" class="stat-icon">{{ icon }}</div>
    </div>
    <div class="stat-value">
      {{ value }}<span v-if="suffix" class="stat-suffix">{{ suffix }}</span>
    </div>
    <div v-if="hint" class="stat-hint" :title="hint">{{ hint }}</div>
  </div>
</template>

<script setup lang="ts">
withDefaults(
  defineProps<{
    label: string
    value: number | string
    suffix?: string
    hint?: string
    /** primary | success | warning | danger | info */
    tone?: string
    /** 装饰 emoji 图标 */
    icon?: string
  }>(),
  { suffix: '', hint: '', tone: 'primary', icon: '' }
)
</script>

<style scoped>
.stat-card {
  box-sizing: border-box;
  height: 100%;
  min-height: 104px;
  padding: 16px 18px;
  background: #fff;
  border-radius: 16px;
  border: 1px solid rgba(240, 228, 240, 0.9);
  transition: transform 0.2s ease, box-shadow 0.25s ease;
}
.stat-card:hover {
  transform: translateY(-3px);
}
.stat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.stat-label {
  font-size: 13px;
  color: var(--rt-text-secondary);
  font-weight: 500;
  line-height: 1.4;
}
.stat-icon {
  flex: none;
  width: 34px;
  height: 34px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  border-radius: 11px;
}
.stat-value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  line-height: 1.15;
}
.stat-suffix {
  margin-left: 4px;
  font-size: 13px;
  font-weight: 400;
  color: var(--rt-text-muted);
}
.stat-hint {
  margin-top: 6px;
  font-size: 12px;
  color: var(--rt-text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 天蓝 */
.tone-primary {
  box-shadow: 0 6px 20px rgba(59, 158, 255, 0.12);
}
.tone-primary:hover {
  box-shadow: 0 10px 28px rgba(59, 158, 255, 0.2);
}
.tone-primary .stat-icon {
  background: #e8f4ff;
}
.tone-primary .stat-value {
  color: #1e88e5;
}
/* 薄荷 */
.tone-success {
  box-shadow: 0 6px 20px rgba(46, 207, 160, 0.14);
}
.tone-success:hover {
  box-shadow: 0 10px 28px rgba(46, 207, 160, 0.22);
}
.tone-success .stat-icon {
  background: #e6fbf3;
}
.tone-success .stat-value {
  color: #17a67c;
}
/* 暖橙 */
.tone-warning {
  box-shadow: 0 6px 20px rgba(255, 171, 64, 0.16);
}
.tone-warning:hover {
  box-shadow: 0 10px 28px rgba(255, 171, 64, 0.24);
}
.tone-warning .stat-icon {
  background: #fff3e0;
}
.tone-warning .stat-value {
  color: #ef9322;
}
/* 樱粉 */
.tone-danger {
  box-shadow: 0 6px 20px rgba(255, 92, 154, 0.14);
}
.tone-danger:hover {
  box-shadow: 0 10px 28px rgba(255, 92, 154, 0.22);
}
.tone-danger .stat-icon {
  background: #ffe8f2;
}
.tone-danger .stat-value {
  color: #f04385;
}
/* 薰紫 */
.tone-info {
  box-shadow: 0 6px 20px rgba(167, 139, 250, 0.16);
}
.tone-info:hover {
  box-shadow: 0 10px 28px rgba(167, 139, 250, 0.24);
}
.tone-info .stat-icon {
  background: #f3eeff;
}
.tone-info .stat-value {
  color: #8b6cf0;
}
</style>
