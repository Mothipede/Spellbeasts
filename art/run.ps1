# Compiles the kit and runs it: art\run.ps1 Emberwolf [animation ...]   or   art\run.ps1 all   or   art\run.ps1 voices [creature]
# Needs only a JDK 25 on the path.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot)
try {
    $sources = Get-ChildItem art\kit, art\beasts, art\voices -Filter *.java | ForEach-Object FullName
    javac -d build\art\classes $sources
    if ($LASTEXITCODE -eq 0) { java -cp build\art\classes kit.Main @args }
} finally { Pop-Location }
