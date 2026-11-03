# Java 日期时间 Demo —— 一键编译并运行
#
#   .\run.ps1          运行全部章节
#   .\run.ps1 7        只运行第 7 章
#   .\run.ps1 list     列出所有章节
#   .\run.ps1 -Clean   清掉 target 后重新编译
#
# 只需要 JDK 17+（本项目用 21 编译），不需要 Maven、不需要联网。

[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$Chapter = "",

    [switch]$List,
    [switch]$Clean
)

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root "src\main\java"
$out = Join-Path $root "target\classes"

# 让 PowerShell 与子进程都用 UTF-8 输出，避免中文乱码
try { [Console]::OutputEncoding = [System.Text.Encoding]::UTF8 } catch { }

if ($Clean -and (Test-Path $out)) {
    Remove-Item $out -Recurse -Force
}
if (-not (Test-Path $out)) {
    New-Item -ItemType Directory -Path $out -Force | Out-Null
}

$files = @(Get-ChildItem -Path $src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
if ($files.Count -eq 0) {
    Write-Host "在 $src 下没有找到 .java 文件" -ForegroundColor Red
    exit 1
}

Write-Host "javac: 编译 $($files.Count) 个源文件 ..." -ForegroundColor DarkGray
& javac -encoding UTF-8 -d $out $files
if ($LASTEXITCODE -ne 0) {
    Write-Host "编译失败。" -ForegroundColor Red
    exit $LASTEXITCODE
}

$javaArgs = @(
    "-Dfile.encoding=UTF-8",
    "-Dstdout.encoding=UTF-8",
    "-Dstderr.encoding=UTF-8",
    "-cp", $out,
    "com.learn.datetime.Main"
)

if ($List) { $Chapter = "list" }

if ([string]::IsNullOrWhiteSpace($Chapter)) {
    & java @javaArgs
} else {
    & java @javaArgs $Chapter
}

exit $LASTEXITCODE