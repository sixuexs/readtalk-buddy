import type { ReviewReq, ReviewRes, TranscribeRes } from '@/types/assist'
import { request, uploadJson } from '@/utils/request'

/**
 * 上传录音并转写（multipart/form-data）。
 *
 * 音频以二进制上传，后端在内存中转 Base64 调阿里云 ASR：
 * 前端不落盘、后端不留存（隐私设计）。
 */
export function transcribeAudio(
  filePath: string,
  format = 'mp3',
  sampleRate = 16000,
): Promise<TranscribeRes> {
  return uploadJson<TranscribeRes>({
    url: '/api/simulation/assist/transcribe',
    filePath,
    name: 'audio',
    formData: { format, sampleRate: String(sampleRate) },
  })
}

/** 归属确认后提交复盘：五维评分 + 三库落库（LLM 同步调用，耗时较长） */
export function submitReview(body: ReviewReq): Promise<ReviewRes> {
  return request<ReviewRes>({
    url: '/api/simulation/assist/review',
    method: 'POST',
    data: body,
    timeout: 120000,
  })
}
