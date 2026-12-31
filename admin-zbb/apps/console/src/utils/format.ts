export function formatTime(iso: string | null | undefined): string {
  if (!iso) {
    return '—';
  }
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString('zh-CN', { hour12: false });
}

export function formatDate(iso: string | null | undefined): string {
  if (!iso) {
    return '—';
  }
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) {
    return iso;
  }
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${m}-${day}`;
}

export function fmtNum(value: number | null | undefined, digits = 1): string {
  if (value === null || value === undefined) {
    return '—';
  }
  return digits === 0 ? String(Math.round(value)) : value.toFixed(digits);
}

export function fmtPct(rate: number | null | undefined, digits = 0): string {
  if (rate === null || rate === undefined) {
    return '—';
  }
  return `${(rate * 100).toFixed(digits)}%`;
}

export function relativeDays(iso: string | null | undefined): string {
  if (!iso) {
    return '—';
  }
  const diff = Date.now() - Date.parse(iso);
  if (Number.isNaN(diff)) {
    return iso;
  }
  const days = Math.max(0, Math.floor(diff / 86_400_000));
  if (days <= 0) {
    return '今天';
  }
  if (days === 1) {
    return '昨天';
  }
  return `${days} 天前`;
}
