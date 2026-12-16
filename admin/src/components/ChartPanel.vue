<template>
  <div ref="el" class="chart-panel" :style="{ height }" />
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import type { EChartsOption } from 'echarts'
import { useEcharts } from './useEcharts'

const props = withDefaults(
  defineProps<{
    option: EChartsOption | null
    /** 图表高度，透传给容器并触发 ECharts 自适应 */
    height?: string
  }>(),
  { height: '300px' }
)

const el = ref<HTMLElement | null>(null)
const { setOption } = useEcharts(el)

function applyOption() {
  if (props.option) setOption(props.option)
}

// 数据异步到达 / 配置变化时刷新（flush: post 保证 DOM 尺寸就绪）
watch(() => props.option, applyOption, { flush: 'post' })
onMounted(applyOption)
</script>

<style scoped>
.chart-panel {
  width: 100%;
}
</style>
