$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Push-Location $Root
try {
    $Python = Join-Path $Root 'ai-recommendation\.venv\Scripts\python.exe'
    if (-not (Test-Path $Python)) { throw 'Create the virtual environment using the README first.' }
    & $Python phase2-tests/test_generator.py
    if ($LASTEXITCODE -ne 0) { throw 'Python tests failed.' }
    if (-not (Get-Command kotlinc -ErrorAction SilentlyContinue)) { throw 'Kotlin CLI (kotlinc) is not on PATH. Python tests passed; Kotlin checks were not run.' }
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java is not on PATH.' }
    $Temp = Join-Path ([System.IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
    New-Item -ItemType Directory -Path $Temp | Out-Null
    try {
        $Fixture = Join-Path $Temp 'fixture.bin'
        $Jar = Join-Path $Temp 'tests.jar'
        & $Python phase2-tests/test_generator.py --fixture $Fixture
        if ($LASTEXITCODE -ne 0) { throw 'Fixture generation failed.' }
        $Sources = @(Get-ChildItem 'app/src/main/java/com/example/bookquest/recommendation/*.kt' | ForEach-Object FullName)
        & kotlinc @Sources phase2-tests/RecommendationSmokeTest.kt -include-runtime -d $Jar
        if ($LASTEXITCODE -ne 0) { throw 'Kotlin compilation failed.' }
        & java -jar $Jar $Fixture
        if ($LASTEXITCODE -ne 0) { throw 'Kotlin checks failed.' }
    } finally { Remove-Item -LiteralPath $Temp -Recurse -Force }
} finally { Pop-Location }
