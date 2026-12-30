param([switch]$AuditOnline,[switch]$PublicRelease,[switch]$CreateReleaseKey)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Push-Location $root
$temp = $null
$previousReleasePassword = $env:GALLERY_RELEASE_PASSWORD
try {
    if ($CreateReleaseKey -and -not $PublicRelease) { throw 'CreateReleaseKey requiere PublicRelease.' }
    if ($PublicRelease -and -not $AuditOnline) { throw 'PublicRelease requiere AuditOnline.' }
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
    $releaseMount = @()
    if ($PublicRelease) {
        $sign = Join-Path $env:LOCALAPPDATA 'Gallery-RS\release-firma'
        $key = Join-Path $sign 'lumen-release.p12'
        if (-not (Test-Path $key) -and -not $CreateReleaseKey) { throw 'Firma release no encontrada. Usa -CreateReleaseKey solo en la primera compilacion.' }
        if ((Test-Path $key) -and $CreateReleaseKey) { throw 'La firma release ya existe. No se reemplazara.' }
        $secret = Read-Host 'Contrasena de la firma release (guardala fuera del repositorio)' -AsSecureString
        $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
        try { $env:GALLERY_RELEASE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
        finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $secret.Dispose() }
        if ($env:GALLERY_RELEASE_PASSWORD.Length -lt 12) { throw 'La contrasena debe tener al menos 12 caracteres.' }
        if ($CreateReleaseKey) {
            $confirm = Read-Host 'Confirma la contrasena de la nueva firma' -AsSecureString
            $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($confirm)
            try { if ([Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) -cne $env:GALLERY_RELEASE_PASSWORD) { throw 'Las contrasenas no coinciden.' } }
            finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr); $confirm.Dispose() }
        }
        $releaseMount = @('--env','GALLERY_RELEASE_PASSWORD','--mount',"type=bind,source=$sign,target=/release-key")
    } else {
        $releaseMount = @('--mount',"type=bind,source=$sign,target=/root/.android")
    }
    New-Item -ItemType Directory -Force -Path $temp,$out,$sign | Out-Null
    $tar = Join-Path $temp 'source.tar'
    & git archive --format=tar -o $tar HEAD
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo archivar HEAD.' }
    & docker run --rm --platform linux/amd64 --env "GALLERY_AUDIT_ONLINE=$([int]$AuditOnline.IsPresent)" --env "GALLERY_SOURCE_COMMIT=$commit" --env "GALLERY_DOCKER_IMAGE=$imageId" --env "GALLERY_PUBLIC_RELEASE=$([int]$PublicRelease.IsPresent)" --env "GALLERY_CREATE_RELEASE_KEY=$([int]$CreateReleaseKey.IsPresent)" --mount "type=bind,source=$tar,target=/input/source.tar,readonly" --mount "type=bind,source=$out,target=/output" @releaseMount --mount 'type=volume,source=gallery-rs-android-gradle,target=/root/.gradle' --mount 'type=volume,source=gallery-rs-android-cargo,target=/usr/local/cargo/registry' $image bash -ec 'tar -xf /input/source.tar -C /work; bash /work/android/toolchain/compilar.sh'
    if ($LASTEXITCODE -ne 0) {
        $diagnostics = Join-Path 'dist/android/diagnostics' ($commit + '-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
        New-Item -ItemType Directory -Force -Path $diagnostics | Out-Null
        foreach ($name in @('GRADLE-REPORT.txt','LINT-REPORT.txt','PERFORMANCE-RAW.txt','PERFORMANCE.csv','PERFORMANCE-AB-RAW.txt','PERFORMANCE-AB.csv','PERFORMANCE-ADV-RAW.txt','PERFORMANCE-ADV.csv','VULNERABILITIES.json','DEPENDENCIES.json','APK-SIGNATURE.txt','APK-VERIFICATION.txt')) {
            $report = Join-Path $out $name
            if (Test-Path $report -PathType Leaf) { Copy-Item $report $diagnostics -Force }
        }
        Write-Host "Diagnosticos de compilacion: $diagnostics" -ForegroundColor Yellow
        throw 'Compilacion o comprobaciones fallidas. No se publica un APK nuevo.'
    }
    $reports = @('Cargo.lock','BUILD-INFO.txt','PERFORMANCE-RAW.txt','PERFORMANCE.csv','PERFORMANCE-AB-RAW.txt','PERFORMANCE-AB.csv','PERFORMANCE-ADV-RAW.txt','PERFORMANCE-ADV.csv','GRADLE-INVENTORY.json','DEPENDENCIES.json','LICENSES.csv','LICENSE-EVIDENCE.json','LICENSE-EVIDENCE.zip','VULNERABILITIES.json','TOOLCHAIN-PACKAGES.tsv','GRADLE-REPORT.txt','APK-SIGNATURE.txt','APK-ALIGNMENT.txt','APK-PERMISSIONS.txt','APK-VERIFICATION.txt')
    if ($PublicRelease) {
        $apkName = 'Gallery-RS-v1.0.0.apk'
        $dest = 'dist/release/v1.0.0'
        $reports += 'APK-BADGING.txt'
    } else {
        $apkName = 'Gallery-RS.apk'
        $dest = 'dist/android'
        $reports += 'RC8-EVIDENCE.template.json'
    }
    $required = $reports + @($apkName, "$apkName.sha256")
    foreach ($name in $required) {
        if (-not (Test-Path (Join-Path $out $name) -PathType Leaf)) { throw "Falta $name" }
    }
    New-Item -ItemType Directory -Force -Path $dest | Out-Null
    foreach ($report in $required) { Copy-Item (Join-Path $out $report) $dest -Force }
    if (Test-Path (Join-Path $out 'LINT-REPORT.txt')) { Copy-Item (Join-Path $out 'LINT-REPORT.txt') $dest -Force }
    Write-Host "APK generado: $dest/$apkName" -ForegroundColor Green
    if ($PublicRelease) {
        Write-Host "Candidata firmada, no publicada. Respalda la firma release en privado: $sign"
        Write-Host 'Revisa licencias y prueba el APK firmado antes de publicar.'
    } else { Write-Host "APK debug privado. Conserva la firma: $sign" }
} finally {
    if ($PublicRelease) { $env:GALLERY_RELEASE_PASSWORD = $previousReleasePassword }
    if ($temp -and (Test-Path $temp)) { Remove-Item $temp -Recurse -Force }
    Pop-Location
}
