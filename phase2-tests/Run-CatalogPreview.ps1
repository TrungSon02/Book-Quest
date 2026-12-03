$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
Push-Location $Root
try {
    $Python = Join-Path $Root 'ai-recommendation\.venv\Scripts\python.exe'
    if (-not (Test-Path $Python)) { throw 'Create the virtual environment using the README first.' }
    if (-not (Get-Command kotlinc -ErrorAction SilentlyContinue)) { throw 'Kotlin CLI (kotlinc) is not on PATH.' }
    if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java is not on PATH.' }
    $Asset = 'app/src/main/assets/recommendation/book_embeddings.bin'
    if (-not (Test-Path $Asset)) { throw 'Run generate_embeddings.py first.' }
    $Temp = Join-Path ([System.IO.Path]::GetTempPath()) ([guid]::NewGuid().ToString())
    New-Item -ItemType Directory -Path $Temp | Out-Null
    try {
        $Catalog = Join-Path $Temp 'catalog.tsv'
        $Jar = Join-Path $Temp 'preview.jar'
        & $Python phase2-tests/export_catalog.py --output $Catalog
        if ($LASTEXITCODE -ne 0) { throw 'Catalog export failed.' }
        $Sources = @(Get-ChildItem 'app/src/main/java/com/example/bookquest/recommendation/*.kt' | ForEach-Object FullName)
        & kotlinc @Sources phase2-tests/CatalogPreview.kt -include-runtime -d $Jar
        if ($LASTEXITCODE -ne 0) { throw 'Kotlin compilation failed.' }
        & java -jar $Jar $Asset $Catalog
        if ($LASTEXITCODE -ne 0) { throw 'Preview failed.' }
    } finally { Remove-Item -LiteralPath $Temp -Recurse -Force }
} finally { Pop-Location }
