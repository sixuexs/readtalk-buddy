# 阅谈智伴管理后台写操作集成验证（可重复执行，自清理）
# 用法: pwsh -File admin/scripts/smoke-admin-write.ps1 [-BaseUrl http://localhost:8080]
param(
    [string]$BaseUrl = 'http://localhost:8080'
)

$ErrorActionPreference = 'Stop'
$script:failures = 0

function Check([string]$Name, [scriptblock]$Block) {
    try { & $Block; Write-Host "[PASS] $Name" -ForegroundColor Green }
    catch { $script:failures++; Write-Host "[FAIL] $Name : $($_.Exception.Message)" -ForegroundColor Red }
}

$login = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/admin/auth/login" -ContentType 'application/json; charset=utf-8' -Body (@{ username = 'admin'; password = 'admin123' } | ConvertTo-Json)
if ($login.code -ne 0) { throw "登录失败 code=$($login.code)" }
$H = @{ 'Authorization' = "Bearer $($login.data.token)" }

function GetJ([string]$Path) { Invoke-RestMethod -Method Get -Uri "$BaseUrl$Path" -Headers $H }
function PostJ([string]$Path, $Body) {
    if ($null -eq $Body) { return Invoke-RestMethod -Method Post -Uri "$BaseUrl$Path" -Headers $H }
    return Invoke-RestMethod -Method Post -Uri "$BaseUrl$Path" -Headers $H -ContentType 'application/json; charset=utf-8' -Body ($Body | ConvertTo-Json -Depth 10)
}
function PutJ([string]$Path, $Body) { Invoke-RestMethod -Method Put -Uri "$BaseUrl$Path" -Headers $H -ContentType 'application/json; charset=utf-8' -Body ($Body | ConvertTo-Json -Depth 10) }
function DelJ([string]$Path) { Invoke-RestMethod -Method Delete -Uri "$BaseUrl$Path" -Headers $H }

# ── 联系人操作 ──
$contacts = (GetJ '/api/admin/contacts?page=1&size=1').data.list
$cid = if ($contacts.Count -gt 0) { $contacts[0].id } else { $null }

Check '联系人冷却→详情 dismissed=true→恢复' {
    if (-not $cid) { Write-Host '  (无联系人，跳过)'; return }
    $r = PostJ "/api/admin/contacts/$cid/dismiss"
    if ($r.code -ne 0 -or -not $r.data.dismissed) { throw "dismiss code=$($r.code)" }
    $d = (GetJ "/api/admin/contacts/$cid").data
    if ($d.warning -and -not $d.warning.dismissed) { throw '冷却后 dismissed 应为 true' }
    $r2 = PostJ "/api/admin/contacts/$cid/resume"
    if ($r2.code -ne 0 -or -not $r2.data.resumed) { throw "resume code=$($r2.code)" }
}

Check '联系人亲密度重算返回分数' {
    if (-not $cid) { Write-Host '  (无联系人，跳过)'; return }
    $r = PostJ "/api/admin/contacts/$cid/recalculate"
    if ($r.code -ne 0 -or $null -eq $r.data.intimacy) { throw "code=$($r.code)" }
}

# ── 虚拟人物 CRUD（自清理） ──
$script:charId = $null
Check '虚拟人物创建' {
    $r = PostJ '/api/admin/virtual-characters' @{ name = '冒烟测试人物'; personality = '测试性格'; interests = @('测试'); labels = @('临时'); description = '集成验证临时数据' }
    if ($r.code -ne 0 -or -not $r.data.id) { throw "code=$($r.code) msg=$($r.data.message)" }
    $script:charId = $r.data.id
}
Check '虚拟人物更新' {
    if (-not $script:charId) { throw '无创建 id' }
    $r = PutJ "/api/admin/virtual-characters/$($script:charId)" @{ name = '冒烟测试人物改'; personality = '更新性格'; interests = @(); labels = @(); description = '已更新' }
    if ($r.code -ne 0 -or $r.data.name -ne '冒烟测试人物改') { throw "code=$($r.code)" }
}
Check '虚拟人物名称校验 400' {
    $r = PostJ '/api/admin/virtual-characters' @{ name = '   ' }
    if ($r.code -ne 400) { throw "期望 400，实际 $($r.code)" }
}
Check '虚拟人物删除' {
    if (-not $script:charId) { throw '无创建 id' }
    $r = DelJ "/api/admin/virtual-characters/$($script:charId)"
    if ($r.code -ne 0 -or -not $r.data.deleted) { throw "code=$($r.code)" }
}

# ── 配置编辑 → 小程序生效 → 还原 ──
Check '禁用主题后小程序 config 立即剔除，还原后恢复' {
    $cfg = (GetJ '/api/admin/simulation-config').data
    $origThemes = @($cfg.themes)
    $modified = @($origThemes | ForEach-Object { @{ name = $_.name; enabled = $_.enabled; sort = $_.sort } })
    $modified[0].enabled = $false
    $disabledName = $modified[0].name
    $r = PutJ '/api/admin/simulation-config' @{ themes = $modified; personalities = @($cfg.personalities) }
    if ($r.code -ne 0) { throw "PUT code=$($r.code) msg=$($r.data.message)" }
    $mp = GetJ '/api/simulation/config'
    if (@($mp.data.themes) -contains $disabledName) { throw "小程序 config 仍含被禁用主题 $disabledName" }
    # 还原
    $restore = @($origThemes | ForEach-Object { @{ name = $_.name; enabled = $_.enabled; sort = $_.sort } })
    $r2 = PutJ '/api/admin/simulation-config' @{ themes = $restore; personalities = @($cfg.personalities) }
    if ($r2.code -ne 0) { throw "还原失败 code=$($r2.code)" }
    $mp2 = GetJ '/api/simulation/config'
    if (@($mp2.data.themes) -notcontains $disabledName) { throw '还原后主题未恢复' }
}

Check '配置校验：全禁用 400' {
    $cfg = (GetJ '/api/admin/simulation-config').data
    $allOff = @($cfg.themes | ForEach-Object { @{ name = $_.name; enabled = $false; sort = $_.sort } })
    $r = PutJ '/api/admin/simulation-config' @{ themes = $allOff; personalities = @($cfg.personalities) }
    if ($r.code -ne 400) { throw "期望 400，实际 $($r.code)" }
}

# ── 审计覆盖 ──
Check '审计含全部写操作动作' {
    $r = GetJ '/api/admin/audit-logs?page=1&size=200'
    $actions = @($r.data.list | ForEach-Object { $_.action })
    $expected = @('contact_dismiss', 'contact_resume', 'contact_recalculate', 'character_create', 'character_update', 'character_delete', 'sim_config_save')
    if (-not $cid) { $expected = @('character_create', 'character_update', 'character_delete', 'sim_config_save') }
    foreach ($a in $expected) {
        if ($actions -notcontains $a) { throw "缺少审计动作 $a" }
    }
}

Write-Host ''
if ($script:failures -eq 0) { Write-Host '全部写操作用例通过' -ForegroundColor Green; exit 0 }
else { Write-Host "$($script:failures) 个用例失败" -ForegroundColor Red; exit 1 }
