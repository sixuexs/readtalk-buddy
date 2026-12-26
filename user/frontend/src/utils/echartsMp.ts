import * as echarts from 'echarts'
import type WxCanvas from '@/utils/wxCanvas'

let preprocessorRegistered = false

/** 小程序端配置 ECharts 平台能力（每次 init 更新 canvas 引用） */
export function setupEchartsForMp(wxCanvas: WxCanvas, canvasNode: HTMLCanvasElement) {
  if (!preprocessorRegistered) {
    preprocessorRegistered = true
    // 小程序 Canvas 不支持 progressive 渲染
    echarts.registerPreprocessor((option) => {
    if (!option || !option.series) return
    const seriesList = Array.isArray(option.series) ? option.series : [option.series]
    seriesList.forEach((series) => {
      if (series && typeof series === 'object') {
        ;(series as { progressive?: number }).progressive = 0
      }
    })
    })
  }

  echarts.setPlatformAPI({
    createCanvas: () => wxCanvas as unknown as HTMLCanvasElement,
    loadImage(src, onload, onerror) {
      const node = canvasNode as HTMLCanvasElement & {
        createImage?: () => HTMLImageElement
      }
      if (node.createImage) {
        const image = node.createImage()
        image.onload = onload as OnLoadEventHandler
        image.onerror = onerror as OnErrorEventHandler
        image.src = src
        return image
      }
      const image = new Image()
      image.onload = onload as OnLoadEventHandler
      image.onerror = onerror as OnErrorEventHandler
      image.src = src
      return image
    },
  })
}
