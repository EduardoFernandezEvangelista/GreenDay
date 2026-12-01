$ErrorActionPreference = 'Stop'
$manifest = Join-Path $PSScriptRoot '..\android\app\src\main\AndroidManifest.xml'
$manifest = [System.IO.Path]::GetFullPath($manifest)
if (-not (Test-Path $manifest)) { exit 0 }
$content = Get-Content -Raw -Path $manifest
if ($content -notmatch 'android.permission.INTERNET') {
    $replacement = '$1' + [Environment]::NewLine + '    <uses-permission android:name="android.permission.INTERNET" />'
    $content = [regex]::Replace($content, '(<manifest[^>]*>)', $replacement, 1)
}
if ($content -notmatch 'usesCleartextTraffic') {
    $content = $content -replace '<application', '<application android:usesCleartextTraffic="true"'
}
Set-Content -Path $manifest -Value $content -Encoding UTF8
Write-Host 'Permissao de internet e HTTP local habilitadas para desenvolvimento Android.'
