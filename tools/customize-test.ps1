param(
    [ValidateSet('fabric', 'forge', 'neoforge')]
    [string]$Loader = 'fabric'
)

# 2.3.1 ozellestirme testi: gelistirme oyununu QUIETPLEASE_AUTODUMP=custom ile acar. Oyun ekranlari kendisi dener,
# ekran goruntulerini alir ve kapanir. Sonuclar (CUSTOMTEST ... BASARILI/HATA) ve goruntuler build/customize-test altina kopyalanir.

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$run = Join-Path $repo "$Loader\run"
$out = Join-Path $repo "build\customize-test\$Loader"
New-Item -ItemType Directory -Force $out | Out-Null

try {
    $env:QUIETPLEASE_AUTODUMP = 'custom'
    $gradle = Start-Process -FilePath (Join-Path $repo 'gradlew.bat') -ArgumentList ":${Loader}:runClient", '--console=plain' `
        -WorkingDirectory $repo -RedirectStandardOutput (Join-Path $out 'gradle.log') -RedirectStandardError (Join-Path $out 'gradle-err.log') `
        -NoNewWindow -PassThru
    $gradle.WaitForExit()
}
finally {
    Remove-Item Env:QUIETPLEASE_AUTODUMP -ErrorAction SilentlyContinue
}

Copy-Item (Join-Path $run 'logs\latest.log') (Join-Path $out 'latest.log')
Get-ChildItem (Join-Path $run 'screenshots') -Filter 'custom-*.png' -ErrorAction SilentlyContinue | Copy-Item -Destination $out
Select-String -Path (Join-Path $out 'latest.log') -Pattern 'CUSTOMTEST|Exception|ERROR' | ForEach-Object { $_.Line }
