param(
    [ValidateSet('fabric', 'forge', 'neoforge')]
    [string]$Loader = 'fabric',
    [ValidateSet('custom', 'gui')]
    [string]$Mode = 'custom'
)

# 2.3.1 ozellestirme testi: gelistirme oyununu QUIETPLEASE_AUTODUMP=custom ile acar. Oyun ekranlari kendisi dener,
# ekran goruntulerini alir ve kapanir. Sonuclar (CUSTOMTEST ... BASARILI/HATA) ve goruntuler build/customize-test altina kopyalanir.

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$run = Join-Path $repo "$Loader\run"
$out = Join-Path $repo "build\customize-test\$Loader-$Mode"
New-Item -ItemType Directory -Force $out | Out-Null

try {
    $env:QUIETPLEASE_AUTODUMP = $Mode
    $env:QUIETPLEASE_AUTOSTOP = '1'
    $gradle = Start-Process -FilePath (Join-Path $repo 'gradlew.bat') -ArgumentList ":${Loader}:runClient", '--console=plain' `
        -WorkingDirectory $repo -RedirectStandardOutput (Join-Path $out 'gradle.log') -RedirectStandardError (Join-Path $out 'gradle-err.log') `
        -NoNewWindow -PassThru
    $gradle.WaitForExit()
}
finally {
    Remove-Item Env:QUIETPLEASE_AUTODUMP -ErrorAction SilentlyContinue
    Remove-Item Env:QUIETPLEASE_AUTOSTOP -ErrorAction SilentlyContinue
}

Copy-Item (Join-Path $run 'logs\latest.log') (Join-Path $out 'latest.log')
Get-ChildItem (Join-Path $run 'screenshots') -Filter $(if ($Mode -eq 'gui') { 'quietplease-*.png' } else { 'custom-*.png' }) -ErrorAction SilentlyContinue | Copy-Item -Destination $out
Select-String -Path (Join-Path $out 'latest.log') -Pattern 'CUSTOMTEST|GUITEST|Exception|ERROR' | ForEach-Object { $_.Line }
