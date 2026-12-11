# Runs N official KUMA Cases (one per docker run) from the repository root.
# Usage: scripts/run-official-cases.ps1 [-Count 10]
param([int]$Count = 10)
if ($Count -lt 1 -or $Count -gt 10) { throw 'Count must be between 1 and 10.' }
if (-not $env:OPENAI_API_KEY) { throw 'Set $env:OPENAI_API_KEY first (real model, not the offline fallback).' }
$previousKumaKey = $env:KUMA_API_KEY
$previousRequireOpenAI = $env:EVAL_REQUIRE_OPENAI
$previousMaxSteps = $env:KUMA_MAX_STEPS
if (-not $env:KUMA_API_KEY) {
  $secure = Read-Host 'KUMA API key' -AsSecureString
  $env:KUMA_API_KEY = [System.Net.NetworkCredential]::new('', $secure).Password
}
$env:EVAL_REQUIRE_OPENAI = '1'
if (-not $env:KUMA_MAX_STEPS) { $env:KUMA_MAX_STEPS = '3' }
New-Item -ItemType Directory -Path results -Force | Out-Null
$runStart = [DateTime]::UtcNow
try {
  for ($i = 1; $i -le $Count; $i++) {
    Write-Host "=== Case $i of $Count ==="
    docker run --rm -e KUMA_API_KEY -e OPENAI_API_KEY -e EVAL_REQUIRE_OPENAI -e KUMA_MAX_STEPS `
      --mount "type=bind,source=$($PWD.Path)/results,target=/results" java-agent-eval:course |
      Tee-Object -FilePath "results/console-case-$i.txt"
    if ($LASTEXITCODE -ne 0) { throw "Docker Case $i failed with exit code $LASTEXITCODE." }
  }
} finally {
  if ($null -eq $previousKumaKey) { Remove-Item Env:KUMA_API_KEY -ErrorAction SilentlyContinue }
  else { $env:KUMA_API_KEY = $previousKumaKey }
  if ($null -eq $previousRequireOpenAI) { Remove-Item Env:EVAL_REQUIRE_OPENAI -ErrorAction SilentlyContinue }
  else { $env:EVAL_REQUIRE_OPENAI = $previousRequireOpenAI }
  if ($null -eq $previousMaxSteps) { Remove-Item Env:KUMA_MAX_STEPS -ErrorAction SilentlyContinue }
  else { $env:KUMA_MAX_STEPS = $previousMaxSteps }
}
$completed = (Get-ChildItem results -Filter 'run_*.json' |
  Where-Object { $_.Name -notlike '*-case.json' -and $_.LastWriteTimeUtc -ge $runStart }).Count
Write-Host "Reports created by this batch: $completed"
if ($completed -ne $Count) { throw "Expected $Count reports, found $completed." }
