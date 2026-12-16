# 阅谈智伴管理后台 API 集成冒烟测试
# 用法: pwsh -File admin/scripts/smoke-admin-api.ps1 [-BaseUrl http://localhost:8080]
# 前提: 后端已启动且 MongoDB 运行；默认管理员 admin/admin123 未改密
param(
    [string]$BaseUrl = 'http://localhost:8080'
)

$ErrorActionPreference = 'Stop'
$script:failures = 0

function Check([string]$Name, [scriptblock]$Block) {
    try {
        & $Block
        Write-Host "[PASS] $Name" -ForegroundColor Green
    } catch {
        $script:failures++
        Write-Host "[FAIL] $Name : $($_.Exception.Message)" -ForegroundColor Red
    }
}

function PostJson([string]$Path, $Body, [string]$Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    return Invoke-RestMethod -Method Post -Uri "$BaseUrl$Path" -ContentType 'application/json; charset=utf-8' -Headers $headers -Body ($Body | ConvertTo-Json -Depth 10)
}

function GetJson([string]$Path, [string]$Token) {
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    return Invoke-RestMethod -Method Get -Uri "$BaseUrl$Path" -Headers $headers
}

function PutJson([string]$Path, $Body, [string]$Token) {
    $headers = @{ 'Authorization' = "Bearer $Token" }
    return Invoke-RestMethod -Method Put -Uri "$BaseUrl$Path" -ContentType 'application/json; charset=utf-8' -Headers $headers -Body ($Body | ConvertTo-Json -Depth 10)
}

$token = $null

Check '登录成功返回 token' {
    $r = PostJson '/api/admin/auth/login' @{ username = 'admin'; password = 'admin123' }
    if ($r.code -ne 0 -or -not $r.data.token) { throw "code=$($r.code)" }
    $script:token = $r.data.token
}

Check '错误密码返回 401' {
    $r = PostJson '/api/admin/auth/login' @{ username = 'admin'; password = 'wrong-once' }
    if ($r.code -ne 401) { throw "期望 401，实际 $($r.code)" }
}

Check '无 token 访问管理接口返回 401' {
    $r = GetJson '/api/admin/dashboard/overview'
    if ($r.code -ne 401) { throw "期望 401，实际 $($r.code)" }
}

Check 'me 返回当前用户名' {
    $r = GetJson '/api/admin/auth/me' $script:token
    if ($r.code -ne 0 -or $r.data.username -ne 'admin') { throw "code=$($r.code)" }
}

Check '仪表盘 overview 结构完整' {
    $r = GetJson '/api/admin/dashboard/overview' $script:token
    if ($r.code -ne 0) { throw "code=$($r.code)" }
    $d = $r.data
    if ($null -eq $d.counts -or $null -eq $d.score -or $d.subSkills.Count -ne 16 -or $d.intimacyDistribution.Count -ne 3) {
        throw '结构不完整'
    }
}

Check '会话列表分页' {
    $r = GetJson '/api/admin/conversations?page=1&size=5' $script:token
    if ($r.code -ne 0 -or $null -eq $r.data.list) { throw "code=$($r.code)" }
    $script:firstSession = if ($r.data.list.Count -gt 0) { $r.data.list[0].id } else { $null }
}

Check '会话详情（若有数据）' {
    if (-not $script:firstSession) { Write-Host '  (无会话数据，跳过详情断言)'; return }
    $r = GetJson "/api/admin/conversations/$($script:firstSession)" $script:token
    if ($r.code -ne 0 -or $r.data.id -ne $script:firstSession) { throw "code=$($r.code)" }
}

Check '联系人列表分页' {
    $r = GetJson '/api/admin/contacts?page=1&size=5' $script:token
    if ($r.code -ne 0 -or $null -eq $r.data.list) { throw "code=$($r.code)" }
    $script:firstContact = if ($r.data.list.Count -gt 0) { $r.data.list[0].id } else { $null }
}

Check '联系人详情含四分量（若有数据）' {
    if (-not $script:firstContact) { Write-Host '  (无联系人数据，跳过详情断言)'; return }
    $r = GetJson "/api/admin/contacts/$($script:firstContact)" $script:token
    if ($r.code -ne 0 -or $null -eq $r.data.breakdown -or $null -eq $r.data.contact) { throw "code=$($r.code) 或缺 breakdown/contact" }
}

Check '虚拟人物列表' {
    $r = GetJson '/api/admin/virtual-characters' $script:token
    if ($r.code -ne 0) { throw "code=$($r.code)" }
}

Check '模拟配置读取' {
    $r = GetJson '/api/admin/simulation-config' $script:token
    if ($r.code -ne 0 -or $r.data.themes.Count -lt 1) { throw "code=$($r.code)" }
    $script:config = $r.data
}

Check '模拟配置保存（原样回写）' {
    $body = @{ themes = $script:config.themes; personalities = $script:config.personalities }
    $r = PutJson '/api/admin/simulation-config' $body $script:token
    if ($r.code -ne 0) { throw "code=$($r.code) msg=$($r.data.message)" }
}

Check '小程序 config 契约不变且与后台配置一致' {
    $r = GetJson '/api/simulation/config'
    if ($r.code -ne 0) { throw "code=$($r.code)" }
    $expected = @($script:config.themes | Where-Object { $_.enabled } | Sort-Object sort | ForEach-Object { $_.name })
    $actual = @($r.data.themes)
    if (($expected -join '|') -ne ($actual -join '|')) {
        throw "themes 不一致: expected=$($expected -join ',') actual=$($actual -join ',')"
    }
}

Check '审计日志含登录与配置保存记录' {
    $r = GetJson '/api/admin/audit-logs?page=1&size=50' $script:token
    if ($r.code -ne 0) { throw "code=$($r.code)" }
    $actions = @($r.data.list | ForEach-Object { $_.action })
    if ($actions -notcontains 'login') { throw '缺少 login 审计' }
    if ($actions -notcontains 'sim_config_save') { throw '缺少 sim_config_save 审计' }
}

Check '小程序既有接口不受鉴权影响（会话列表）' {
    $r = GetJson '/api/simulation/sessions'
    if ($r.code -ne 0) { throw "code=$($r.code)" }
}

Write-Host ''
if ($script:failures -eq 0) {
    Write-Host '全部冒烟用例通过' -ForegroundColor Green
    exit 0
} else {
    Write-Host "$($script:failures) 个用例失败" -ForegroundColor Red
    exit 1
}
