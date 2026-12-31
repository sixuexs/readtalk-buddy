<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue';
import * as echarts from 'echarts';
import type { EChartsOption } from 'echarts';

const props = withDefaults(
  defineProps<{
    title: string;
    subtitle?: string;
    option: EChartsOption;
    height?: number;
  }>(),
  { subtitle: '', height: 280 },
);

const el = ref<HTMLDivElement | null>(null);
let chart: echarts.ECharts | null = null;
let observer: ResizeObserver | null = null;

function render(): void {
  if (chart) {
    chart.setOption(props.option, true);
  }
}

onMounted(() => {
  if (!el.value) {
    return;
  }
  chart = echarts.init(el.value);
  render();
  observer = new ResizeObserver(() => chart?.resize());
  observer.observe(el.value);
});

watch(() => props.option, render, { deep: true });

onBeforeUnmount(() => {
  observer?.disconnect();
  observer = null;
  chart?.dispose();
  chart = null;
});
</script>

<template>
  <section class="panel chart-panel">
    <header class="panel-head">
      <div>
        <h3 class="panel-title">{{ title }}</h3>
        <p v-if="subtitle" class="panel-sub">{{ subtitle }}</p>
      </div>
      <slot name="extra" />
    </header>
    <div ref="el" class="chart-box" :style="{ height: `${height}px` }" />
  </section>
</template>
