$ErrorActionPreference = 'Stop'
$env:JAVA_TOOL_OPTIONS = ''

$backendDirectory = Join-Path $PSScriptRoot 'backend'
$envFile = Join-Path $backendDirectory '.env'
if (-not (Test-Path -LiteralPath $envFile)) {
    throw 'Missing backend/.env. Copy backend/.env.example to backend/.env and configure it first.'
}

foreach ($line in Get-Content -LiteralPath $envFile) {
    $entry = $line.Trim()
    if (-not $entry -or $entry.StartsWith('#')) {
        continue
    }

    $separator = $entry.IndexOf('=')
    if ($separator -lt 1) {
        continue
    }

    $name = $entry.Substring(0, $separator).Trim()
    $value = $entry.Substring($separator + 1).Trim()
    if (($value.StartsWith('"') -and $value.EndsWith('"')) -or
            ($value.StartsWith("'") -and $value.EndsWith("'"))) {
        $value = $value.Substring(1, $value.Length - 2)
    }
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}

$env:JAVA_TOOL_OPTIONS = ''
if (-not $env:SPRING_PROFILES_ACTIVE) {
    $env:SPRING_PROFILES_ACTIVE = 'local'
}

Push-Location $backendDirectory
try {
    & mvn spring-boot:run
    $mavenExitCode = $LASTEXITCODE
}
finally {
    Pop-Location
}

exit $mavenExitCode
