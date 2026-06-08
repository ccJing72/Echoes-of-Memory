param(
    [string]$MigrationDir = "database/migrations"
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $MigrationDir)) {
    Write-Host "$MigrationDir does not exist, skip migration static check placeholder."
    exit 0
}

$files = Get-ChildItem -LiteralPath $MigrationDir -Filter "*.sql" -File | Sort-Object Name
if ($files.Count -eq 0) {
    Write-Host "$MigrationDir has no SQL files, skip migration static check placeholder."
    exit 0
}

$hasError = $false
foreach ($file in $files) {
    if ($file.Name -notmatch '^V[0-9]+__[A-Za-z0-9_]+\.sql$') {
        Write-Error "Migration file name does not follow Flyway convention: $($file.Name)" -ErrorAction Continue
        $hasError = $true
    }

    $content = Get-Content -LiteralPath $file.FullName -Raw
    if ($content -match '(?im)^\s*(DROP\s+DATABASE|DROP\s+SCHEMA|TRUNCATE\s+TABLE)\b') {
        Write-Error "Migration file contains high-risk statement: $($file.Name)" -ErrorAction Continue
        $hasError = $true
    }
}

$v2 = $files | Where-Object { $_.Name -eq "V2__record_owner_constraints.sql" } | Select-Object -First 1
if (-not $v2) {
    Write-Error "Required migration is missing: V2__record_owner_constraints.sql" -ErrorAction Continue
    $hasError = $true
}
else {
    $v2Content = Get-Content -LiteralPath $v2.FullName -Raw
    $requiredV2Tokens = @(
        "ux_records_id_user_id",
        "ux_files_id_user_id",
        "ux_locations_id_user_id",
        "fk_record_files_record_user",
        "fk_record_files_file_user",
        "fk_records_location_user"
    )

    foreach ($token in $requiredV2Tokens) {
        if (-not $v2Content.Contains($token)) {
            Write-Error "V2 migration is missing required record ownership constraint token: $token" -ErrorAction Continue
            $hasError = $true
        }
    }
}

$v3 = $files | Where-Object { $_.Name -eq "V3__idempotency_keys.sql" } | Select-Object -First 1
if (-not $v3) {
    Write-Error "Required migration is missing: V3__idempotency_keys.sql" -ErrorAction Continue
    $hasError = $true
}
else {
    $v3Content = Get-Content -LiteralPath $v3.FullName -Raw
    $requiredV3Tokens = @(
        "CREATE TABLE idempotency_keys",
        "idempotency_scope",
        "resource_type",
        "resource_id",
        "ux_idempotency_keys_user_resource",
        "chk_idempotency_keys_scope_not_blank"
    )

    foreach ($token in $requiredV3Tokens) {
        if (-not $v3Content.Contains($token)) {
            Write-Error "V3 migration is missing required idempotency token: $token" -ErrorAction Continue
            $hasError = $true
        }
    }
}

if ($hasError) {
    exit 1
}

Write-Host "Migration static check passed."
