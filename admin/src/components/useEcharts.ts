import { onBeforeUnmount, onMounted, shallowRef, type Ref } from 'vue'
import * as echarts from 'echarts'
import type { ECharts, EChartsOption } from 'echarts'

/**
 * ECharts 生命周期封装：
 * - init：懒初始化实例（el 挂载后可用）
 * - setOption：自动 init 后写入配置（默认 notMerge，数据刷新不会残留旧系列）
 * - resize：窗口尺寸变化时自适应（监听 window resize）
 * - dispose：组件卸载时销毁实例并移除监听
 *
 * 用法：在 setup 中传入模板 ref，onMounted 后调用 setOption / 或交给 ChartPanel 组件。
 */
export function useEcharts(elRef: Ref<HTMLElement | null>) {
  const chart = shallowRef<ECharts | null>(null)

  function init() {
    if (chart.value || !elRef.value) return
    chart.value = echarts.init(elRef.value)
  }

  function setOption(option: EChartsOption, notMerge = true) {
    init()
    chart.value?.setOption(option, { notMerge })
  }

  function resize() {
    chart.value?.resize()
  }

  function dispose() {
    chart.value?.dispose()
    chart.value = null
  }

  function handleWindowResize() {
    resize()
  }

  onMounted(() => {
    init()
    window.addEventListener('resize', handleWindowResize)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', handleWindowResize)
    dispose()
  })

  return { chart, init, setOption, resize, dispose }
}
