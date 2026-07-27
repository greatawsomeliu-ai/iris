# Pack IRIS fat jars + frontend into deploy/docker for MobaXterm upload.
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$out = Join-Path $root "deploy\docker"
$jarsDir = Join-Path $out "jars"
$frontOut = Join-Path $out "front-dist"
New-Item -ItemType Directory -Force -Path $jarsDir, $frontOut | Out-Null

$modules = @(
  "iris-gateway","iris-auth","iris-system","iris-file",
  "iris-document","iris-review","iris-agent","iris-msg"
)
$repackage = "org.springframework.boot:spring-boot-maven-plugin:3.4.1:repackage"

Write-Host "==> mvn install framework-parent + iris-api"
Push-Location (Join-Path $root "iris-framework\iris-framework-parent")
mvn -q -DskipTests install
Pop-Location
Push-Location (Join-Path $root "iris-code\iris-api")
mvn -q -DskipTests install
Pop-Location

foreach ($m in $modules) {
  $modPath = Join-Path $root "iris-code\$m"
  Write-Host "==> package + repackage $m"
  Push-Location $modPath
  mvn -q -DskipTests package $repackage
  if ($LASTEXITCODE -ne 0) { Pop-Location; throw "build failed: $m" }
  Pop-Location

  $cands = Get-ChildItem (Join-Path $modPath "target") -Filter "*.jar" |
    Where-Object { $_.Name -notmatch "original|sources|javadoc" }
  $fat = $null
  foreach ($j in ($cands | Sort-Object Length -Descending)) {
    $hit = jar tf $j.FullName 2>$null | Select-String "^BOOT-INF/" | Select-Object -First 1
    if ($hit) { $fat = $j; break }
  }
  if (-not $fat) { throw "No Spring Boot fat jar for $m" }
  $dest = Join-Path $jarsDir "$m.jar"
  Copy-Item $fat.FullName $dest -Force
  Write-Host ("    -> {0} ({1} MB)" -f $dest, [math]::Round($fat.Length/1MB, 1))
}

Write-Host "==> frontend build-only"
Push-Location (Join-Path $root "iris-front")
$env:VITE_API_BASE_URL = "/iris"
npm run build-only
Pop-Location
$dist = Join-Path $root "iris-front\dist"
if (-not (Test-Path $dist)) { throw "iris-front/dist missing" }
Get-ChildItem $frontOut -Force | Where-Object { $_.Name -ne ".gitkeep" } | Remove-Item -Recurse -Force -ErrorAction SilentlyContinue
Copy-Item (Join-Path $dist "*") $frontOut -Recurse -Force

Write-Host ""
Write-Host "DONE. Upload via MobaXterm SFTP:"
Write-Host "  $out"
Write-Host "Target on server e.g. /opt/iris"