# DailyKhata release signing bootstrap (Windows PowerShell)
# Generates a persistent JKS locally and configures GitHub Actions secrets.
# The keystore is never uploaded; only its Base64 representation is sent directly to GitHub Secrets.

$ErrorActionPreference = "Stop"
$Repo = "suruharmor-a11y/DailyKhata-Android"
$Alias = "dailykhata-release"
$KeyStoreDir = Join-Path $env:USERPROFILE "DailyKhataSigning"
$KeyStore = Join-Path $KeyStoreDir "DailyKhata-release.jks"

function Convert-SecureToPlainText([Security.SecureString]$Value) {
    $Ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($Ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($Ptr) }
}

function Set-GitHubSecretFromFile([string]$Name, [string]$Path) {
    $Command = "gh secret set $Name --repo $Repo < `"$Path`""
    & cmd.exe /d /c $Command
    if ($LASTEXITCODE -ne 0) { throw "GitHub secret upload failed for $Name" }
}

Write-Host "DailyKhata new release signing setup" -ForegroundColor Cyan
Write-Warning "A new signing key cannot update an app signed by a different certificate."
Write-Warning "Export and verify an encrypted DailyKhata backup before replacing an existing installation."
$ReuseExisting = Test-Path $KeyStore
if ($ReuseExisting) {
    Write-Warning "An existing JKS was found. Reusing it preserves the signing identity."
    $Confirm = Read-Host "Type REUSE EXISTING KEY to reuse the existing JKS"
    if ($Confirm -cne "REUSE EXISTING KEY") { throw "Cancelled. Existing JKS was not changed." }
} else {
    $Confirm = Read-Host "Type CREATE NEW KEY to create a new persistent release identity"
    if ($Confirm -cne "CREATE NEW KEY") { throw "Cancelled. No key was generated." }
}

$Keytool = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\keytool.exe" } else { (Get-Command keytool.exe -ErrorAction Stop).Source }
if (-not (Test-Path $Keytool)) { throw "JDK keytool.exe not found. Install JDK 17 and set JAVA_HOME." }
if (-not (Get-Command gh.exe -ErrorAction SilentlyContinue)) { throw "GitHub CLI (gh) is required. Install it and authenticate with gh auth login." }
& gh auth status
if ($LASTEXITCODE -ne 0) { throw "GitHub CLI is not authenticated." }
$Permission = & gh repo view $Repo --json viewerPermission --jq .viewerPermission
if ($LASTEXITCODE -ne 0 -or $Permission -ne "ADMIN") { throw "The authenticated GitHub account must have repository ADMIN permission." }

$StoreSecure = Read-Host "Create a strong JKS store password" -AsSecureString
$KeySecure = Read-Host "Create a strong private-key password" -AsSecureString
$StorePass = Convert-SecureToPlainText $StoreSecure
$KeyPass = Convert-SecureToPlainText $KeySecure
if ($StorePass.Length -lt 12 -or $KeyPass.Length -lt 12) { throw "Use passwords of at least 12 characters." }
if ($StorePass -ne $KeyPass -and $KeyPass.Length -lt 12) { throw "Private-key password is too short." }

New-Item -ItemType Directory -Force -Path $KeyStoreDir | Out-Null
$CurrentSid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
$AclGrant = "*$($CurrentSid):(OI)(CI)F"
& icacls.exe $KeyStoreDir /inheritance:r /grant:r $AclGrant | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Could not restrict the keystore folder permissions." }

$env:DK_STOREPASS = $StorePass
$env:DK_KEYPASS = $KeyPass
try {
    if ($ReuseExisting) {
        & $Keytool -list -v -keystore $KeyStore -storetype JKS -alias $Alias -storepass:env DK_STOREPASS
        if ($LASTEXITCODE -ne 0) { throw "Existing JKS verification failed. No new key was generated." }
    } else {
        & $Keytool -genkeypair -v -keystore $KeyStore -storetype JKS -alias $Alias -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=DailyKhata Android Release, OU=Mobile, O=DailyKhata, L=Jaipur, ST=Rajasthan, C=IN" -storepass:env DK_STOREPASS -keypass:env DK_KEYPASS
        if ($LASTEXITCODE -ne 0 -or -not (Test-Path $KeyStore)) { throw "JKS generation failed." }
        & $Keytool -list -v -keystore $KeyStore -storetype JKS -alias $Alias -storepass:env DK_STOREPASS
        if ($LASTEXITCODE -ne 0) { throw "JKS verification failed." }
    }

    $Temp = Join-Path $env:TEMP ("dailykhata-secret-" + [guid]::NewGuid().ToString("N"))
    New-Item -ItemType Directory -Path $Temp | Out-Null
    try {
        $Base64Path = Join-Path $Temp "keystore-base64.txt"
        [IO.File]::WriteAllText($Base64Path, [Convert]::ToBase64String([IO.File]::ReadAllBytes($KeyStore)), [Text.Encoding]::ASCII)
        $StorePath = Join-Path $Temp "store-password.txt"
        $KeyPath = Join-Path $Temp "key-password.txt"
        $AliasPath = Join-Path $Temp "key-alias.txt"
        $Utf8NoBom = New-Object System.Text.UTF8Encoding($false)
        [IO.File]::WriteAllText($StorePath, $StorePass, $Utf8NoBom)
        [IO.File]::WriteAllText($KeyPath, $KeyPass, $Utf8NoBom)
        [IO.File]::WriteAllText($AliasPath, $Alias, [Text.Encoding]::ASCII)

        Set-GitHubSecretFromFile "DAILYKHATA_RELEASE_KEYSTORE_BASE64" $Base64Path
        Set-GitHubSecretFromFile "DAILYKHATA_RELEASE_STORE_PASSWORD" $StorePath
        Set-GitHubSecretFromFile "DAILYKHATA_RELEASE_KEY_ALIAS" $AliasPath
        Set-GitHubSecretFromFile "DAILYKHATA_RELEASE_KEY_PASSWORD" $KeyPath
    } finally {
        Remove-Item -LiteralPath $Temp -Recurse -Force -ErrorAction SilentlyContinue
    }

    $Configured = & gh secret list --repo $Repo
    if ($LASTEXITCODE -ne 0) { throw "Could not verify configured GitHub Actions secret names." }
    $ConfiguredText = $Configured -join "`n"
    $Required = @("DAILYKHATA_RELEASE_KEYSTORE_BASE64","DAILYKHATA_RELEASE_STORE_PASSWORD","DAILYKHATA_RELEASE_KEY_ALIAS","DAILYKHATA_RELEASE_KEY_PASSWORD")
    foreach ($Name in $Required) {
        if ($ConfiguredText -notmatch [regex]::Escape($Name)) { throw "Secret name not present after upload: $Name" }
    }

    Write-Host "Release signing secrets are configured. Secret values were not printed." -ForegroundColor Green
    Write-Host "Private JKS remains at: $KeyStore" -ForegroundColor Green
    Write-Warning "Back up this JKS securely offline. Never delete it; all future app updates require this same key."
    & gh workflow run android-build.yml --repo $Repo --ref main
    if ($LASTEXITCODE -ne 0) { throw "Secrets were set, but workflow dispatch failed. Start DailyKhata Android Build manually." }
    Write-Host "Production verification workflow queued." -ForegroundColor Green
} finally {
    Remove-Item Env:DK_STOREPASS -ErrorAction SilentlyContinue
    Remove-Item Env:DK_KEYPASS -ErrorAction SilentlyContinue
    $StorePass = $null
    $KeyPass = $null
    [GC]::Collect()
}
