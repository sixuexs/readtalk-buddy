/** 时间格式化：ISO / epoch 毫秒 → 本地可读字符串 */
export function formatDateTime(value: string | number | null | undefined): string {
  if (value === null || value === undefined || value === '') return '—'
  const d = typeof value === 'number' ? new Date(value) : new Date(value)
  if (Number.isNaN(d.getTime())) return String(value)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

export function formatDate(value: string | number | null | undefined): string {
  const s = formatDateTime(value)
  return s === '—' ? s : s.slice(0, 10)
}

/** 空值兜底 */
export function orDash(value: unknown): string {
  return value === null || value === undefined || value === '' ? '—' : String(value)
}
