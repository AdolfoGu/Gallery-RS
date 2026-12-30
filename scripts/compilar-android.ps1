param([switch]$AuditOnline)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
$temp = $null
try {
    $os = & docker info --format '{{.OSType}}'
    if ($LASTEXITCODE -ne 0 -or $os -ne 'linux') { throw 'Abre Docker Desktop en modo contenedores Linux.' }
    $dirty = & git status --porcelain
    if ($LASTEXITCODE -ne 0 -or $dirty) { throw 'El repositorio debe estar limpio y todos los cambios deben estar en un commit.' }
    $image = 'gallery-rs-android:' + (Get-FileHash android/toolchain/Dockerfile -Algorithm SHA256).Hash.Substring(0,16).ToLowerInvariant()
    $id = & docker image ls -q $image
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo consultar Docker.' }
    if (-not $id) {
        Write-Host 'Licencias SDK: https://developer.android.com/studio#terms-and-conditions'
        if ((Read-Host 'Si aceptas, escribe ACEPTO') -cne 'ACEPTO') { throw 'Preparacion cancelada.' }
        & docker build --platform linux/amd64 --build-arg ACEPTAR_LICENCIAS=si -t $image android/toolchain
        if ($LASTEXITCODE -ne 0) { throw 'Fallo la preparacion Android.' }
    }
    $commit = & git rev-parse HEAD
    if ($LASTEXITCODE -ne 0 -or -not $commit) { throw 'No se pudo identificar HEAD.' }
    $imageId = & docker image inspect --format '{{.Id}}' $image
    if ($LASTEXITCODE -ne 0 -or -not $imageId) { throw 'No se pudo identificar la imagen.' }
    $temp = Join-Path ([IO.Path]::GetTempPath()) ('gallery-rs-' + [Guid]::NewGuid().ToString('N'))
    $out = Join-Path $temp 'output'
    $sign = Join-Path $env:LOCALAPPDATA 'Gallery-RS\android-firma'
    New-Item -ItemType Directory -Force -Path $temp,$out,$sign | Out-Null
    $tar = Join-Path $temp 'source.tar'
    & git archive --format=tar -o $tar HEAD
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo archivar HEAD.' }
    & docker run --rm --platform linux/amd64 --env "GALLERY_AUDIT_ONLINE=$([int]$AuditOnline.IsPresent)" --env "GALLERY_SOURCE_COMMIT=$commit" --env "GALLERY_DOCKER_IMAGE=$imageId" --mount "type=bind,source=$tar,target=/input/source.tar,readonly" --mount "type=bind,source=$out,target=/output" --mount "type=bind,source=$sign,target=/root/.android" --mount 'type=volume,source=gallery-rs-android-gradle,target=/root/.gradle' --mount 'type=volume,source=gallery-rs-android-cargo,target=/usr/local/cargo/registry' $image bash -ec 'tar -xf /input/source.tar -C /work; bash /work/android/toolchain/compilar.sh'
    if ($LASTEXITCODE -ne 0) {
        $diagnostics = Join-Path 'dist/android/diagnostics' ($commit + '-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
        New-Item -ItemType Directory -Force -Path $diagnostics | Out-Null
        foreach ($name in @('GRADLE-REPORT.txt','LINT-REPORT.txt','PERFORMANCE-RAW.txt','PERFORMANCE.csv','PERFORMANCE-AB-RAW.txt','PERFORMANCE-AB.csv','PERFORMANCE-ADV-RAW.txt','PERFORMANCE-ADV.csv')) {
            $report = Join-Path $out $name
            if (Test-Path $report -PathType Leaf) { Copy-Item $report $diagnostics -Force }
        }
        Write-Host "Diagnosticos de compilacion: $diagnostics" -ForegroundColor Yellow
        throw 'Compilacion o comprobaciones fallidas. No se publica un APK nuevo.'
    }
    foreach ($name in @('Gallery-RS.apk','Gallery-RS.apk.sha256','Cargo.lock','BUILD-INFO.txt','PERFORMANCE-RAW.txt','PERFORMANCE.csv','PERFORMANCE-AB-RAW.txt','PERFORMANCE-AB.csv','PERFORMANCE-ADV-RAW.txt','PERFORMANCE-ADV.csv','GRADLE-INVENTORY.json','DEPENDENCIES.json','LICENSES.csv','LICENSE-EVIDENCE.json','LICENSE-EVIDENCE.zip','VULNERABILITIES.json','TOOLCHAIN-PACKAGES.tsv','GRADLE-REPORT.txt','APK-SIGNATURE.txt','APK-ALIGNMENT.txt','APK-PERMISSIONS.txt','APK-VERIFICATION.txt','RC8-EVIDENCE.template.json')) {
        if (-not (Test-Path (Join-Path $out $name) -PathType Leaf)) { throw "Falta $name" }
    }
    $dest = 'dist/android'
    New-Item -ItemType Directory -Force -Path $dest | Out-Null
    Copy-Item (Join-Path $out 'Gallery-RS.apk*') $dest -Force
    Copy-Item (Join-Path $out 'Cargo.lock') $dest -Force
    Copy-Item (Join-Path $out 'BUILD-INFO.txt') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE-RAW.txt') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE.csv') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE-AB-RAW.txt') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE-AB.csv') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE-ADV-RAW.txt') $dest -Force
    Copy-Item (Join-Path $out 'PERFORMANCE-ADV.csv') $dest -Force
    foreach ($report in @('GRADLE-INVENTORY.json','DEPENDENCIES.json','LICENSES.csv','LICENSE-EVIDENCE.json','LICENSE-EVIDENCE.zip','VULNERABILITIES.json','TOOLCHAIN-PACKAGES.tsv','GRADLE-REPORT.txt','APK-SIGNATURE.txt','APK-ALIGNMENT.txt','APK-PERMISSIONS.txt','APK-VERIFICATION.txt','RC8-EVIDENCE.template.json')) { Copy-Item (Join-Path $out $report) $dest -Force }
    if (Test-Path (Join-Path $out 'LINT-REPORT.txt')) { Copy-Item (Join-Path $out 'LINT-REPORT.txt') $dest -Force }
    Write-Host "APK generado: $dest/Gallery-RS.apk" -ForegroundColor Green
    Write-Host "Conserva en privado la firma debug: $sign"
} finally {
    if ($temp -and (Test-Path $temp)) { Remove-Item $temp -Recurse -Force }
    Pop-Location
}
