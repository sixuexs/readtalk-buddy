<script setup lang="ts">
withDefaults(
  defineProps<{
    label: string;
    value: string | number;
    hint?: string;
    accent?: 'blue' | 'teal' | 'purple' | 'amber' | 'coral';
  }>(),
  { hint: '', accent: 'blue' },
);
</script>

<template>
  <div class="stat-card" :class="`accent-${accent}`">
    <div class="stat-top">
      <span class="stat-dot" />
      <span class="stat-label">{{ label }}</span>
    </div>
    <div class="stat-value">{{ value }}</div>
    <div v-if="hint" class="stat-hint">{{ hint }}</div>
  </div>
</template>
