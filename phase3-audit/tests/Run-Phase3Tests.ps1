$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
Push-Location $Root
try {
    $Python = Join-Path $Root 'ai-recommendation\.venv\Scripts\python.exe'
    & $Python phase3-audit/tests/test_phase3.py
    if ($LASTEXITCODE -ne 0) { throw 'Phase 3 Python tests failed.' }
    if (-not (Get-Command kotlinc -ErrorAction SilentlyContinue)) { throw 'Add Kotlin CLI to PATH first.' }
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java is not on PATH.' }
    $Temp = Join-Path ([System.IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
    New-Item -ItemType Directory -Path $Temp | Out-Null
    try {
        $Jar = Join-Path $Temp 'phase3-tests.jar'
        $Sources = @(Get-ChildItem 'app/src/main/java/com/example/bookquest/recommendation/*.kt' | ForEach-Object FullName)
        & kotlinc @Sources app/src/main/java/com/example/bookquest/ui/browse/BrowseLogic.kt phase3-audit/tests/Phase3SmokeTest.kt -include-runtime -d $Jar
        if ($LASTEXITCODE -ne 0) { throw 'Phase 3 Kotlin compilation failed.' }
        & java -jar $Jar
        if ($LASTEXITCODE -ne 0) { throw 'Phase 3 Kotlin tests failed.' }
    } finally { Remove-Item -LiteralPath $Temp -Recurse -Force }
} finally { Pop-Location }
