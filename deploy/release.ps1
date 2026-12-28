#Requires -Version 5.1
param(
    [string]$Server = 'myserver',
    [string]$Ref = 'HEAD',
    [ValidateSet('all', 'backend', 'frontend')]
    [string]$Scope = 'all',
    [string[]]$Sql = @(),
    [switch]$WorkingTree,
    [switch]$SkipTests,
    [switch]$DryRun,
    [switch]$InstallServerScript
)

$ErrorActionPreference = 'Stop'

$Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$SshBaseArgs = @(
    '-o', 'BatchMode=yes',
    '-o', 'ConnectTimeout=10',
    '-o', 'ServerAliveInterval=15',
    '-o', 'ServerAliveCountMax=4'
)

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path

function Write-Utf8Lf {
    param(
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][string]$Content
    )
    $normalized = $Content -replace "`r`n", "`n" -replace "`r", "`n"
    [System.IO.File]::WriteAllText($Path, $normalized, $Utf8NoBom)
}

function Invoke-Checked {
    param(
        [Parameter(Mandatory = $true)][string]$Command,
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [string]$FailureMessage = '命令执行失败'
    )
    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$FailureMessage (exit code: $LASTEXITCODE)"
    }
}

function Install-RemoteUpgradeScript {
    $localScript = Join-Path $PSScriptRoot 'server\blog-upgrade'
    if (-not (Test-Path -LiteralPath $localScript)) {
        throw "找不到服务器升级脚本：$localScript"
    }
    $tempFile = Join-Path $env:TEMP ("blog-upgrade-" + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.sh')
    try {
        $text = [System.IO.File]::ReadAllText($localScript, [System.Text.Encoding]::UTF8)
        Write-Utf8Lf -Path $tempFile -Content $text
        if ($DryRun) {
            Write-Host "[DryRun] 将上传 $localScript 到 ${Server}:/usr/local/sbin/blog-upgrade"
            return
        }
        Write-Host "[安装] 上传 blog-upgrade 到 $Server ..."
        Invoke-Checked -Command 'scp' -Arguments ($SshBaseArgs + @($tempFile, "${Server}:/tmp/blog-upgrade.new")) -FailureMessage '上传 blog-upgrade 失败'
        $installCmd = 'sudo install -o root -g root -m 755 /tmp/blog-upgrade.new /usr/local/sbin/blog-upgrade && rm -f /tmp/blog-upgrade.new && echo INSTALLED_OK'
        Invoke-Checked -Command 'ssh' -Arguments (@('-n') + $SshBaseArgs + @($Server, $installCmd)) -FailureMessage '安装 /usr/local/sbin/blog-upgrade 失败'
    } finally {
        if (Test-Path -LiteralPath $tempFile) {
            Remove-Item -LiteralPath $tempFile -Force
        }
    }
}

if ($InstallServerScript) {
    Install-RemoteUpgradeScript
    return
}

# 解析 SQL 文件路径（支持相对仓库根目录）
$ResolvedSqlFiles = New-Object System.Collections.Generic.List[string]
foreach ($item in $Sql) {
    if ([string]::IsNullOrWhiteSpace($item)) { continue }
    $candidate = if ([System.IO.Path]::IsPathRooted($item)) { $item } else { Join-Path $RepoRoot $item }
    if (-not (Test-Path -LiteralPath $candidate -PathType Leaf)) {
        throw "找不到 SQL 迁移文件：$item"
    }
    $ResolvedSqlFiles.Add((Resolve-Path -LiteralPath $candidate).Path)
}

# 解析目标 Git 提交信息
Push-Location $RepoRoot
try {
    if ($WorkingTree) {
        $CommitSha = (& git rev-parse HEAD).Trim()
        if ($LASTEXITCODE -ne 0) { throw '无法读取当前 Git HEAD' }
        $ShortSha = ($CommitSha.Substring(0, [Math]::Min(7, $CommitSha.Length))) + '-wt'
    } else {
        $CommitSha = (& git rev-parse --verify "$Ref^{commit}").Trim()
        if ($LASTEXITCODE -ne 0) { throw "无效的 Git 引用：$Ref" }
        $ShortSha = (& git rev-parse --short $CommitSha).Trim()
        $dirty = & git status --porcelain
        if ($dirty) {
            Write-Host "[提示] 工作区存在未提交改动；默认仅打包已提交的 $ShortSha（不含未提交/未跟踪文件）。如需打包工作区请加 -WorkingTree。"
        }
    }
} finally {
    Pop-Location
}

$Timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$ReleaseName = "blog-release-$Timestamp-$ShortSha"
$RemoteStageDir = "/tmp/$ReleaseName"
$BuiltAt = (Get-Date).ToString('yyyy-MM-ddTHH:mm:ssK')

Write-Host "========================================"
Write-Host "目标服务器 : $Server"
Write-Host "发布版本   : $ShortSha ($CommitSha)"
Write-Host "构建来源   : $(if ($WorkingTree) { '当前工作区 (-WorkingTree)' } else { "Git 提交 ($Ref)" })"
Write-Host "发布范围   : $Scope"
Write-Host "跳过测试   : $($SkipTests.IsPresent)"
Write-Host "SQL 迁移   : $(if ($ResolvedSqlFiles.Count -gt 0) { ($ResolvedSqlFiles | ForEach-Object { Split-Path -Leaf $_ }) -join ', ' } else { '无' })"
Write-Host "远端暂存区 : $RemoteStageDir"
Write-Host "========================================"

if ($DryRun) {
    Write-Host '[DryRun] 预演完成，未执行构建、上传或服务器变更。'
    return
}

$WorkRoot = Join-Path $env:TEMP $ReleaseName
$BuildDir = Join-Path $WorkRoot 'build'
$StageDir = Join-Path $WorkRoot 'stage'
$WebNodeModulesLink = Join-Path $BuildDir 'web\node_modules'
$ChecksumEntries = New-Object System.Collections.Generic.List[string]

function Add-ChecksumEntry {
    param(
        [Parameter(Mandatory = $true)][string]$FilePath,
        [Parameter(Mandatory = $true)][string]$RelativePath
    )
    $hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $FilePath).Hash.ToLowerInvariant()
    $ChecksumEntries.Add("$hash  $RelativePath")
}

New-Item -ItemType Directory -Force -Path $BuildDir | Out-Null
New-Item -ItemType Directory -Force -Path $StageDir | Out-Null

try {
    # 1. 准备源码
    if ($WorkingTree) {
        Write-Host '[源码] 复制当前工作区源码...'
        if ($Scope -in @('all', 'backend')) {
            $dst = Join-Path $BuildDir 'server'
            New-Item -ItemType Directory -Force -Path $dst | Out-Null
            & robocopy (Join-Path $RepoRoot 'server') $dst /E /XD target .mvn\wrapper\dists /NFL /NDL /NJH /NJS /NC /NS | Out-Null
            if ($LASTEXITCODE -ge 8) { throw "复制 server 源码失败 (robocopy exit code: $LASTEXITCODE)" }
        }
        if ($Scope -in @('all', 'frontend')) {
            $dst = Join-Path $BuildDir 'web'
            New-Item -ItemType Directory -Force -Path $dst | Out-Null
            & robocopy (Join-Path $RepoRoot 'web') $dst /E /XD node_modules dist *.local /NFL /NDL /NJH /NJS /NC /NS | Out-Null
            if ($LASTEXITCODE -ge 8) { throw "复制 web 源码失败 (robocopy exit code: $LASTEXITCODE)" }
        }
    } else {
        $archivePaths = @()
        if ($Scope -in @('all', 'backend')) { $archivePaths += 'server' }
        if ($Scope -in @('all', 'frontend')) { $archivePaths += 'web' }
        Write-Host "[源码] 使用 git archive 导出 $ShortSha ($($archivePaths -join ', ')) ..."
        $archiveTar = Join-Path $WorkRoot 'source.tar'
        Push-Location $RepoRoot
        try {
            Invoke-Checked -Command 'git' -Arguments (@('archive', '--format=tar', '-o', $archiveTar, $CommitSha, '--') + $archivePaths) -FailureMessage 'git archive 导出失败'
        } finally {
            Pop-Location
        }
        Invoke-Checked -Command 'tar' -Arguments @('-xf', $archiveTar, '-C', $BuildDir) -FailureMessage '解压源码归档失败'
        Remove-Item -LiteralPath $archiveTar -Force
    }

    # 2. 构建后端
    if ($Scope -in @('all', 'backend')) {
        $serverBuildDir = Join-Path $BuildDir 'server'
        Push-Location $serverBuildDir
        try {
            $mvnArgs = if ($SkipTests) { @('-DskipTests', 'package') } else { @('package') }
            Write-Host "[后端] 执行 mvn $($mvnArgs -join ' ') ..."
            Invoke-Checked -Command 'mvn' -Arguments $mvnArgs -FailureMessage '后端 Maven 构建失败'
        } finally {
            Pop-Location
        }
        $jarSrc = Join-Path $serverBuildDir 'target\server-0.0.1-SNAPSHOT.jar'
        if (-not (Test-Path -LiteralPath $jarSrc)) {
            throw "未找到构建产物：$jarSrc"
        }
        $jarDst = Join-Path $StageDir 'app.jar'
        Copy-Item -LiteralPath $jarSrc -Destination $jarDst -Force
        Add-ChecksumEntry -FilePath $jarDst -RelativePath 'app.jar'
    }

    # 3. 构建前端
    if ($Scope -in @('all', 'frontend')) {
        $webBuildDir = Join-Path $BuildDir 'web'
        $localNodeModules = Join-Path $RepoRoot 'web\node_modules'
        $localLock = Join-Path $RepoRoot 'web\package-lock.json'
        $buildLock = Join-Path $webBuildDir 'package-lock.json'
        $canReuseNodeModules = $false

        if ((Test-Path -LiteralPath $localNodeModules) -and (Test-Path -LiteralPath $localLock) -and (Test-Path -LiteralPath $buildLock)) {
            $localLockHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $localLock).Hash
            $buildLockHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $buildLock).Hash
            $canReuseNodeModules = ($localLockHash -eq $buildLockHash)
        }

        Push-Location $webBuildDir
        try {
            if ($canReuseNodeModules) {
                Write-Host '[前端] 复用本地 web\node_modules（lockfile 一致）...'
                & cmd /c mklink /J "$WebNodeModulesLink" "$localNodeModules" | Out-Null
                if ($LASTEXITCODE -ne 0) {
                    Write-Host '[前端] 创建目录联接失败，改为执行 npm ci ...'
                    Invoke-Checked -Command 'npm' -Arguments @('ci') -FailureMessage 'npm ci 失败'
                }
            } else {
                Write-Host '[前端] 执行 npm ci ...'
                Invoke-Checked -Command 'npm' -Arguments @('ci') -FailureMessage 'npm ci 失败'
            }

            if (-not $SkipTests) {
                Write-Host '[前端] 执行 node --test ...'
                Invoke-Checked -Command 'node' -Arguments @('--test') -FailureMessage '前端测试失败'
            }

            Write-Host '[前端] 执行 npm run build ...'
            Invoke-Checked -Command 'npm' -Arguments @('run', 'build') -FailureMessage '前端构建失败'
        } finally {
            Pop-Location
            # 先安全移除 junction，避免误删本地 node_modules 内容
            if (Test-Path -LiteralPath $WebNodeModulesLink) {
                $attr = (Get-Item -LiteralPath $WebNodeModulesLink -Force).Attributes
                if ($attr -band [System.IO.FileAttributes]::ReparsePoint) {
                    & cmd /c rmdir "$WebNodeModulesLink" | Out-Null
                }
            }
        }

        $distDir = Join-Path $webBuildDir 'dist'
        if (-not (Test-Path -LiteralPath (Join-Path $distDir 'index.html'))) {
            throw "未找到前端构建产物：$distDir\index.html"
        }
        $distArchive = Join-Path $StageDir 'frontend-dist.tar.gz'
        Invoke-Checked -Command 'tar' -Arguments @('-czf', $distArchive, '-C', $webBuildDir, 'dist') -FailureMessage '打包前端 dist 失败'
        Add-ChecksumEntry -FilePath $distArchive -RelativePath 'frontend-dist.tar.gz'
    }

    # 4. 收集 SQL 迁移文件
    if ($ResolvedSqlFiles.Count -gt 0) {
        $migrationsDir = Join-Path $StageDir 'migrations'
        New-Item -ItemType Directory -Force -Path $migrationsDir | Out-Null
        $idx = 1
        foreach ($sqlPath in $ResolvedSqlFiles) {
            $leaf = Split-Path -Leaf $sqlPath
            $destName = ('{0:D2}_{1}' -f $idx, $leaf)
            $destPath = Join-Path $migrationsDir $destName
            $sqlText = [System.IO.File]::ReadAllText($sqlPath, [System.Text.Encoding]::UTF8)
            Write-Utf8Lf -Path $destPath -Content $sqlText
            Add-ChecksumEntry -FilePath $destPath -RelativePath "migrations/$destName"
            $idx++
        }
    }

    # 5. 生成清单与校验文件
    $manifestContent = @(
        "COMMIT_SHA=$CommitSha"
        "SHORT_SHA=$ShortSha"
        "SCOPE=$Scope"
        "BUILT_AT=$BuiltAt"
    ) -join "`n"
    $manifestPath = Join-Path $StageDir 'manifest.env'
    Write-Utf8Lf -Path $manifestPath -Content ($manifestContent + "`n")
    Add-ChecksumEntry -FilePath $manifestPath -RelativePath 'manifest.env'

    $checksumPath = Join-Path $StageDir 'checksums.sha256'
    Write-Utf8Lf -Path $checksumPath -Content (($ChecksumEntries -join "`n") + "`n")

    # 6. 上传并触发服务器升级脚本
    Write-Host "[上传] 创建远端暂存目录 $RemoteStageDir ..."
    Invoke-Checked -Command 'ssh' -Arguments (@('-n') + $SshBaseArgs + @($Server, "mkdir -p $RemoteStageDir")) -FailureMessage '创建远端暂存目录失败'

    Write-Host "[上传] 传输发布包到 $Server ..."
    $uploadItems = @(Get-ChildItem -LiteralPath $StageDir -Force | ForEach-Object { $_.FullName })
    Invoke-Checked -Command 'scp' -Arguments ($SshBaseArgs + @('-r') + $uploadItems + @("${Server}:${RemoteStageDir}/")) -FailureMessage '上传发布包失败'

    Write-Host '[升级] 调用服务器 /usr/local/sbin/blog-upgrade ...'
    Invoke-Checked -Command 'ssh' -Arguments (@('-n') + $SshBaseArgs + @($Server, "sudo /usr/local/sbin/blog-upgrade $RemoteStageDir")) -FailureMessage '服务器升级脚本执行失败'
} finally {
    if (Test-Path -LiteralPath $WebNodeModulesLink) {
        $item = Get-Item -LiteralPath $WebNodeModulesLink -Force
        if ($item.Attributes -band [System.IO.FileAttributes]::ReparsePoint) {
            & cmd /c rmdir "$WebNodeModulesLink" | Out-Null
        }
    }
    if (Test-Path -LiteralPath $WorkRoot) {
        Remove-Item -LiteralPath $WorkRoot -Recurse -Force
    }
}
