/**
 * 全局环境配置。
 *
 * BASE_URL 优先级：
 * 1. 环境变量 VITE_API_BASE_URL（在 frontend/.env 或 .env.local 中配置，如 http://192.168.1.20:8080）；
 * 2. H5：自动取当前页面协议 + 主机名 + :8080（localhost / 局域网 IP 都能直接访问后端）；
 * 小程序 / App：默认本机当前局域网 IP（2026-12-27 本机 WLAN 为 192.168.0.101），
 * 换网络或真机调试请用 .env.local 的 VITE_API_BASE_URL 覆盖。
 *
 * 真机还需放行 Windows 防火墙入站 8080（管理员 PowerShell）：
 *   New-NetFirewallRule -DisplayName "ReadTalk Backend 8080" -Direction Inbound -LocalPort 8080 -Protocol TCP -Action Allow -Profile Private,Public
 * ⚠️ 不用填 VMware 虚拟网卡地址（192.168.122.x / 192.168.123.x），手机访问不到。
 * 本机 WLAN 地址：PowerShell `(Get-NetIPAddress -AddressFamily IPv4 | ? { $_.InterfaceAlias -eq 'WLAN' }).IPAddress`
 */
const DEFAULT_MINIAPP_BASE = 'http://192.168.0.101:8080'

function defaultBaseUrl(): string {
  if (typeof window !== 'undefined' && window.location && window.location.hostname) {
    return `${window.location.protocol}//${window.location.hostname}:8080`
  }
  return DEFAULT_MINIAPP_BASE
}

const envBase = ((import.meta as unknown as { env?: Record<string, string | undefined> }).env
  ?.VITE_API_BASE_URL || '').trim()

export const BASE_URL = (envBase || defaultBaseUrl()).replace(/\/+$/, '')
