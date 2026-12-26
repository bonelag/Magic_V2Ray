@echo off
setlocal
chcp 65001 >nul 2>&1

set "MV_BAT_SELF=%~f0"
set "MV_BAT_DIR=%~dp0"
set MV_BAT_ARGS=%*

powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$c = Get-Content -LiteralPath $env:MV_BAT_SELF -Raw -Encoding UTF8; $m = '#===' + 'POWERSHELL_BODY==='; $i = $c.IndexOf($m); if ($i -lt 0) { Write-Error 'Missing PowerShell body'; exit 2 }; & ([ScriptBlock]::Create($c.Substring($i)))"
set "EC=%ERRORLEVEL%"
exit /b %EC%

#===POWERSHELL_BODY===
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

try {
    [Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)
} catch {
}

$sw = [System.Diagnostics.Stopwatch]::StartNew()
$tempKeystore = $null
$pauseMode = 'auto'
$exitCode = 1

function Show-Usage {
    Write-Host @"
Magic V2Ray Windows Release Builder (A-Z -> dist\)

Usage:
  build.bat [options]

Options:
  --clean        Run Gradle 'clean' before assembling
  --debug        Build debug APKs instead of signed release APKs
  --no-verify    Skip post-build apksigner and APK payload/SHA-256 verification
  --no-js-check  Skip 'node --check' syntax validation
  --no-pause     Never pause at exit (recommended for CI / automation)
  --pause        Always pause at exit
  -h, --help     Show this help and exit

Output:
  dist\<id>-<version>-{arm64-v8a,armeabi-v7a,x86_64,x86,universal}.apk
"@
}

function Write-Step([string]$msg) {
    Write-Host ""
    Write-Host "==> $msg" -ForegroundColor Cyan
}

function Write-Ok([string]$msg) {
    Write-Host "    [OK] $msg" -ForegroundColor Green
}

function Invoke-CapturedProcess([string]$FileName, [string]$Arguments) {
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $FileName
    $psi.Arguments = $Arguments
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true

    $proc = New-Object System.Diagnostics.Process
    $proc.StartInfo = $psi
    [void]$proc.Start()
    $stdoutTask = $proc.StandardOutput.ReadToEndAsync()
    $stderrTask = $proc.StandardError.ReadToEndAsync()
    $proc.WaitForExit()
    return [pscustomobject]@{
        ExitCode = $proc.ExitCode
        Output   = ($stdoutTask.Result + "`n" + $stderrTask.Result).Trim()
    }
}

function Get-JavaMajorVersion([string]$JavaExe) {
    if (-not (Test-Path -LiteralPath $JavaExe -PathType Leaf)) {
        return 0
    }
    try {
        $res = Invoke-CapturedProcess $JavaExe '-version'
        $m = [regex]::Match($res.Output, 'version\s+"?(\d+)(?:\.(\d+))?')
        if (-not $m.Success) {
            return 0
        }
        $maj = [int]$m.Groups[1].Value
        if ($maj -eq 1 -and $m.Groups[2].Success) {
            return [int]$m.Groups[2].Value
        }
        return $maj
    } catch {
        return 0
    }
}

function Get-FileSha256Hex([string]$Path) {
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $fs = [System.IO.File]::OpenRead($Path)
        try {
            $hash = $sha.ComputeHash($fs)
            return ([BitConverter]::ToString($hash) -replace '-', '').ToLowerInvariant()
        } finally {
            $fs.Dispose()
        }
    } finally {
        $sha.Dispose()
    }
}

function Get-StreamSha256Hex([System.IO.Stream]$Stream) {
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $hash = $sha.ComputeHash($Stream)
        return ([BitConverter]::ToString($hash) -replace '-', '').ToLowerInvariant()
    } finally {
        $sha.Dispose()
    }
}

function Test-LaunchedFromExplorer {
    try {
        $procs = Get-CimInstance Win32_Process -ErrorAction SilentlyContinue
        if (-not $procs) {
            return $false
        }
        $byPid = @{}
        foreach ($p in $procs) {
            $byPid[[int]$p.ProcessId] = $p
        }
        $curr = $byPid[[int]$PID]
        $sawCmd = $false
        for ($depth = 0; $depth -lt 6 -and $curr; $depth++) {
            $parentId = [int]$curr.ParentProcessId
            if (-not $byPid.ContainsKey($parentId)) {
                break
            }
            $parent = $byPid[$parentId]
            $pname = ($parent.Name + '').ToLowerInvariant()
            if ($pname -eq 'cmd.exe') {
                $sawCmd = $true
            } elseif ($pname -eq 'explorer.exe') {
                $hasTerminalEnv = (-not [string]::IsNullOrEmpty($env:WT_SESSION)) -or
                                  (-not [string]::IsNullOrEmpty($env:TERM_PROGRAM)) -or
                                  (-not [string]::IsNullOrEmpty($env:ConEmuPID))
                return ($sawCmd -and (-not $hasTerminalEnv))
            } elseif ($pname -in @('windowsterminal.exe', 'pwsh.exe', 'powershell.exe', 'code.exe', 'antigravity.exe', 'bash.exe')) {
                return $false
            }
            $curr = $parent
        }
    } catch {
    }
    return $false
}

try {
    $cleanBuild = $false
    $debugBuild = $false
    $noVerify = $false
    $noJsCheck = $false
    $showHelp = $false

    $shouldRun = $true
    $rawArgs = ($env:MV_BAT_ARGS + '').Trim()
    if (-not [string]::IsNullOrWhiteSpace($rawArgs)) {
        $tokens = $rawArgs -split '\s+'
        foreach ($tok in $tokens) {
            switch ($tok.ToLowerInvariant()) {
                '--clean'       { $cleanBuild = $true }
                '--debug'       { $debugBuild = $true }
                '--no-verify'   { $noVerify = $true }
                '--no-js-check' { $noJsCheck = $true }
                '--no-pause'    { $pauseMode = 'never' }
                '--pause'       { $pauseMode = 'always' }
                '-h'            { $showHelp = $true }
                '--help'        { $showHelp = $true }
                default {
                    Write-Host "[ERROR] Unknown option: $tok" -ForegroundColor Red
                    Write-Host ""
                    Show-Usage
                    $exitCode = 1
                    $shouldRun = $false
                    break
                }
            }
            if (-not $shouldRun) { break }
        }
    }

    if ($shouldRun -and $showHelp) {
        Show-Usage
        $exitCode = 0
        $shouldRun = $false
    }

    if (-not $shouldRun) {
        # Skip build pipeline; finally cleans up and bottom exits with $exitCode.
    } else {
    $root = ($env:MV_BAT_DIR + '').TrimEnd('\')
    if ([string]::IsNullOrWhiteSpace($root) -or -not (Test-Path -LiteralPath $root -PathType Container)) {
        throw "Could not resolve repository root directory."
    }
    Set-Location -LiteralPath $root

    foreach ($reqFile in @('gradlew.bat', 'module\module.prop', 'app\build.gradle')) {
        if (-not (Test-Path -LiteralPath (Join-Path $root $reqFile) -PathType Leaf)) {
            throw "Required project file not found: $reqFile"
        }
    }

    Write-Host "============================================================" -ForegroundColor DarkCyan
    Write-Host " Magic V2Ray - Complete Release Build Pipeline (Windows)" -ForegroundColor White
    Write-Host " Root: $root" -ForegroundColor Gray
    Write-Host "============================================================" -ForegroundColor DarkCyan

    # 1. Detect ANDROID_HOME
    Write-Step "Detecting Android SDK & JDK 17+"
    $sdkCandidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_HOME)) {
        $sdkCandidates.Add($env:ANDROID_HOME.Trim())
    }
    if (-not [string]::IsNullOrWhiteSpace($env:ANDROID_SDK_ROOT)) {
        $sdkCandidates.Add($env:ANDROID_SDK_ROOT.Trim())
    }
    $localPropsPath = Join-Path $root 'local.properties'
    if (Test-Path -LiteralPath $localPropsPath -PathType Leaf) {
        foreach ($line in (Get-Content -LiteralPath $localPropsPath -Encoding UTF8)) {
            if ($line -match '^\s*sdk\.dir\s*=\s*(.+)$') {
                $rawSdk = $Matches[1].Trim()
                $unescapedSdk = [regex]::Replace($rawSdk, '\\([\\:= ])', '$1')
                $sdkCandidates.Add($unescapedSdk)
            }
        }
    }
    $sdkCandidates.Add('D:\Code\REMOTE_DESKTOP\android')
    if (-not [string]::IsNullOrWhiteSpace($env:LOCALAPPDATA)) {
        $sdkCandidates.Add((Join-Path $env:LOCALAPPDATA 'Android\Sdk'))
    }

    $resolvedSdk = $null
    foreach ($cand in $sdkCandidates) {
        if (-not [string]::IsNullOrWhiteSpace($cand) -and (Test-Path -LiteralPath $cand -PathType Container)) {
            $resolvedSdk = [System.IO.Path]::GetFullPath($cand)
            break
        }
    }
    if (-not $resolvedSdk) {
        throw "Android SDK not found. Set ANDROID_HOME or configure sdk.dir in local.properties."
    }
    $env:ANDROID_HOME = $resolvedSdk
    $env:ANDROID_SDK_ROOT = $resolvedSdk
    Write-Ok "ANDROID_HOME = $resolvedSdk"

    # 2. Detect JAVA_HOME (JDK 17+)
    $jdkCandidates = New-Object System.Collections.Generic.List[string]
    if (-not [string]::IsNullOrWhiteSpace($env:JAVA_HOME)) {
        $jdkCandidates.Add($env:JAVA_HOME.Trim())
    }
    $jdkCandidates.Add('D:\Code\REMOTE_DESKTOP\android\jdk17')
    $jdkCandidates.Add('C:\Program Files\Android\Android Studio\jbr')
    foreach ($jdkParent in @('C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java')) {
        if (Test-Path -LiteralPath $jdkParent -PathType Container) {
            $dirs = Get-ChildItem -LiteralPath $jdkParent -Directory -ErrorAction SilentlyContinue |
                Where-Object { $_.Name -match '^(jdk-?17|jdk-?2\d)' } |
                Sort-Object Name -Descending
            foreach ($d in $dirs) {
                $jdkCandidates.Add($d.FullName)
            }
        }
    }
    $cmdJava = Get-Command java.exe -ErrorAction SilentlyContinue
    if ($cmdJava -and $cmdJava.Source) {
        $binDir = Split-Path -Parent $cmdJava.Source
        if ((Split-Path -Leaf $binDir) -ieq 'bin') {
            $jdkCandidates.Add((Split-Path -Parent $binDir))
        }
    }

    $resolvedJavaHome = $null
    $resolvedJavaVer = 0
    foreach ($cand in $jdkCandidates) {
        if ([string]::IsNullOrWhiteSpace($cand)) { continue }
        $javaExe = Join-Path $cand 'bin\java.exe'
        $maj = Get-JavaMajorVersion $javaExe
        if ($maj -ge 17) {
            $resolvedJavaHome = [System.IO.Path]::GetFullPath($cand)
            $resolvedJavaVer = $maj
            break
        }
    }
    if (-not $resolvedJavaHome) {
        throw "JDK 17+ not found. Install JDK 17+ or set JAVA_HOME."
    }
    $env:JAVA_HOME = $resolvedJavaHome
    $javaBin = Join-Path $resolvedJavaHome 'bin'
    if ($env:PATH -notlike "$javaBin;*") {
        $env:PATH = "$javaBin;$env:PATH"
    }
    Write-Ok "JAVA_HOME    = $resolvedJavaHome (JDK $resolvedJavaVer)"

    # 3. Read module/module.prop
    Write-Step "Reading module metadata"
    $modPropPath = Join-Path $root 'module\module.prop'
    $modProps = @{}
    foreach ($line in (Get-Content -LiteralPath $modPropPath -Encoding UTF8)) {
        $t = $line.Trim()
        if ([string]::IsNullOrEmpty($t) -or $t.StartsWith('#')) { continue }
        $eq = $t.IndexOf('=')
        if ($eq -gt 0) {
            $k = $t.Substring(0, $eq).Trim()
            $v = $t.Substring($eq + 1).Trim()
            $modProps[$k] = $v
        }
    }
    $modId = $modProps['id']
    $rawVersion = $modProps['version']
    $modVersionCode = $modProps['versionCode']
    if ([string]::IsNullOrWhiteSpace($modId) -or [string]::IsNullOrWhiteSpace($rawVersion)) {
        throw "Missing id or version in module\module.prop"
    }
    $modVersion = $rawVersion -replace '[ /&]', '_'
    Write-Ok "Module: id=$modId, version=$modVersion, versionCode=$modVersionCode"

    # 4. Load release signing secrets (never print secret values)
    $variant = if ($debugBuild) { 'debug' } else { 'release' }
    if (-not $debugBuild) {
        Write-Step "Loading release signing configuration"
        $envFile = Join-Path $root 'MV2R_KEYSTORE.env'
        if (Test-Path -LiteralPath $envFile -PathType Leaf) {
            foreach ($line in (Get-Content -LiteralPath $envFile -Encoding UTF8)) {
                $t = $line.Trim()
                if ([string]::IsNullOrEmpty($t) -or $t.StartsWith('#')) { continue }
                if ($t -match '^export\s+(.+)$') {
                    $t = $Matches[1].Trim()
                }
                $eq = $t.IndexOf('=')
                if ($eq -le 0) { continue }
                $k = $t.Substring(0, $eq).Trim()
                $v = $t.Substring($eq + 1).Trim()
                if (($v.Length -ge 2) -and (
                        ($v.StartsWith('"') -and $v.EndsWith('"')) -or
                        ($v.StartsWith("'") -and $v.EndsWith("'"))
                    )) {
                    $v = $v.Substring(1, $v.Length - 2)
                }
                $existing = [Environment]::GetEnvironmentVariable($k, 'Process')
                if ([string]::IsNullOrEmpty($existing)) {
                    [Environment]::SetEnvironmentVariable($k, $v, 'Process')
                }
            }
            Write-Ok "Loaded environment entries from MV2R_KEYSTORE.env"
        }

        $ksPath = [Environment]::GetEnvironmentVariable('MV_KEYSTORE', 'Process')
        $defaultKs = Join-Path $root 'keystore\magicv2ray-release.jks'
        if (-not [string]::IsNullOrWhiteSpace($ksPath) -and (Test-Path -LiteralPath $ksPath -PathType Leaf)) {
            $ksPath = [System.IO.Path]::GetFullPath($ksPath)
            [Environment]::SetEnvironmentVariable('MV_KEYSTORE', $ksPath, 'Process')
            Write-Ok "Keystore ready: $(Split-Path -Leaf $ksPath)"
        } elseif (Test-Path -LiteralPath $defaultKs -PathType Leaf) {
            $ksPath = [System.IO.Path]::GetFullPath($defaultKs)
            [Environment]::SetEnvironmentVariable('MV_KEYSTORE', $ksPath, 'Process')
            Write-Ok "Keystore ready: keystore\magicv2ray-release.jks"
        } else {
            $ksB64 = [Environment]::GetEnvironmentVariable('MV_KEYSTORE_BASE64', 'Process')
            if ([string]::IsNullOrWhiteSpace($ksB64)) {
                throw "No release keystore found (checked MV_KEYSTORE, keystore\magicv2ray-release.jks, and MV_KEYSTORE_BASE64)."
            }
            $cleanB64 = $ksB64 -replace '\s+', ''
            $bytes = [Convert]::FromBase64String($cleanB64)
            $tempKeystore = Join-Path $env:TEMP ("mv2r_ks_" + [guid]::NewGuid().ToString('N') + '.jks')
            [System.IO.File]::WriteAllBytes($tempKeystore, $bytes)
            [Environment]::SetEnvironmentVariable('MV_KEYSTORE', $tempKeystore, 'Process')
            Write-Ok "Decoded release keystore to temporary file"
        }

        foreach ($reqKey in @('MV_KEYSTORE', 'MV_KEYSTORE_PASSWORD', 'MV_KEY_ALIAS', 'MV_KEY_PASSWORD')) {
            $val = [Environment]::GetEnvironmentVariable($reqKey, 'Process')
            if ([string]::IsNullOrWhiteSpace($val)) {
                throw "Missing required signing variable: $reqKey"
            }
        }
        $finalKs = [Environment]::GetEnvironmentVariable('MV_KEYSTORE', 'Process')
        if (-not (Test-Path -LiteralPath $finalKs -PathType Leaf)) {
            throw "Configured MV_KEYSTORE file does not exist."
        }
    } else {
        Write-Step "Debug build selected (--debug); skipping release signing setup"
    }

    # 5. JS syntax check (optional when node exists)
    if (-not $noJsCheck) {
        $nodeCmd = Get-Command node -ErrorAction SilentlyContinue
        if ($nodeCmd) {
            Write-Step "Checking JS syntax with node --check"
            $jsFiles = @(
                'app\src\main\assets\webroot\helper.js',
                'app\src\main\assets\webroot\i18n.js',
                'app\src\main\assets\native\mv_api.js'
            )
            foreach ($relJs in $jsFiles) {
                $fullJs = Join-Path $root $relJs
                if (-not (Test-Path -LiteralPath $fullJs -PathType Leaf)) {
                    throw "Missing JS file for syntax check: $relJs"
                }
                $prevEap = $ErrorActionPreference
                $ErrorActionPreference = 'Continue'
                try {
                    & $nodeCmd.Source --check $fullJs
                    $nodeEc = $LASTEXITCODE
                } finally {
                    $ErrorActionPreference = $prevEap
                }
                if ($nodeEc -ne 0) {
                    throw "JS syntax check failed for $relJs (exit $nodeEc)"
                }
                Write-Ok $relJs
            }
        } else {
            Write-Step "Skipping JS syntax check (node not found in PATH)"
        }
    }

    # 6. Sync / verify native binaries (module\bin -> app\src\main\jniLibs)
    Write-Step "Syncing & verifying native binaries"
    foreach ($dat in @('module\bin\geoip.dat', 'module\bin\geosite.dat')) {
        $datPath = Join-Path $root $dat
        if (-not (Test-Path -LiteralPath $datPath -PathType Leaf) -or (Get-Item -LiteralPath $datPath).Length -le 0) {
            throw "Missing or empty module asset: $dat"
        }
    }
    Write-Ok "geoip.dat & geosite.dat verified"

    $abis = @('arm64-v8a', 'armeabi-v7a', 'x86_64', 'x86')
    $binMap = [ordered]@{
        'xray'            = 'libxray.so'
        'xhuskydg_helper' = 'libxhuskydg_helper.so'
        'busybox'         = 'libbusybox.so'
        'bpf2socks'       = 'libbpf2socks.so'
    }

    $copiedCount = 0
    $upToDateCount = 0
    foreach ($abi in $abis) {
        $dstDir = Join-Path $root "app\src\main\jniLibs\$abi"
        if (-not (Test-Path -LiteralPath $dstDir -PathType Container)) {
            [void](New-Item -ItemType Directory -Path $dstDir -Force)
        }
        foreach ($srcName in $binMap.Keys) {
            $soName = $binMap[$srcName]
            $srcPath = Join-Path $root "module\bin\$abi\$srcName"
            $dstPath = Join-Path $dstDir $soName

            if (Test-Path -LiteralPath $srcPath -PathType Leaf) {
                $srcLen = (Get-Item -LiteralPath $srcPath).Length
                $needsCopy = $true
                if (Test-Path -LiteralPath $dstPath -PathType Leaf) {
                    $dstLen = (Get-Item -LiteralPath $dstPath).Length
                    if ($srcLen -eq $dstLen) {
                        if ((Get-FileSha256Hex $srcPath) -eq (Get-FileSha256Hex $dstPath)) {
                            $needsCopy = $false
                        }
                    }
                }
                if ($needsCopy) {
                    Copy-Item -LiteralPath $srcPath -Destination $dstPath -Force
                    $copiedCount++
                    Write-Host "    [COPY] module\bin\$abi\$srcName -> app\src\main\jniLibs\$abi\$soName"
                } else {
                    $upToDateCount++
                }
            } elseif (-not (Test-Path -LiteralPath $dstPath -PathType Leaf)) {
                throw "Missing native binary in both module\bin\$abi\$srcName and app\src\main\jniLibs\$abi\$soName"
            } else {
                $upToDateCount++
            }
        }
    }
    Write-Ok "Native jniLibs ready ($upToDateCount up-to-date, $copiedCount synced)"

    # 7. Clean stale APK outputs & run Gradle
    $apkOutDir = Join-Path $root "app\build\outputs\apk\$variant"
    if (Test-Path -LiteralPath $apkOutDir -PathType Container) {
        Get-ChildItem -LiteralPath $apkOutDir -Filter '*.apk' -File -ErrorAction SilentlyContinue | Remove-Item -Force
    }

    $assembleTask = if ($debugBuild) { 'assembleDebug' } else { 'assembleRelease' }
    $gradleArgs = New-Object System.Collections.Generic.List[string]
    $gradleArgs.Add('--no-daemon')
    if ($cleanBuild) {
        $gradleArgs.Add('clean')
    }
    $gradleArgs.Add($assembleTask)

    Write-Step "Running Gradle: gradlew.bat $($gradleArgs -join ' ')"
    $gradlewPath = Join-Path $root 'gradlew.bat'
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $gradlewPath @gradleArgs
        $gradleEc = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevEap
    }
    if ($gradleEc -ne 0) {
        throw "Gradle build failed with exit code $gradleEc"
    }

    # 8. Copy 5 APKs into dist\
    Write-Step "Packaging outputs into dist\"
    $distDir = Join-Path $root 'dist'
    if (-not (Test-Path -LiteralPath $distDir -PathType Container)) {
        [void](New-Item -ItemType Directory -Path $distDir -Force)
    }
    if ($debugBuild) {
        Get-ChildItem -LiteralPath $distDir -Filter '*-debug.apk' -File -ErrorAction SilentlyContinue | Remove-Item -Force
    } else {
        Get-ChildItem -LiteralPath $distDir -File -ErrorAction SilentlyContinue |
            Where-Object { $_.Extension -in @('.apk', '.zip') } |
            Remove-Item -Force
    }

    $apkAbis = @('arm64-v8a', 'armeabi-v7a', 'x86_64', 'x86', 'universal')
    $distTargets = New-Object System.Collections.Generic.List[psobject]
    foreach ($abi in $apkAbis) {
        $srcApk = Join-Path $apkOutDir "app-$abi-$variant.apk"
        if (-not (Test-Path -LiteralPath $srcApk -PathType Leaf)) {
            throw "Expected Gradle output APK not found: $srcApk"
        }
        $dstName = if ($debugBuild) { "$modId-$modVersion-$abi-debug.apk" } else { "$modId-$modVersion-$abi.apk" }
        $dstApk = Join-Path $distDir $dstName
        Copy-Item -LiteralPath $srcApk -Destination $dstApk -Force
        $distTargets.Add([pscustomobject]@{
            Abi  = $abi
            Name = $dstName
            Path = $dstApk
        })
        Write-Ok "dist\$dstName"
    }

    # 9. Post-build verification
    if (-not $noVerify) {
        Write-Step "Verifying signatures, module zip payload, and libxray.so SHA-256"
        $buildToolsRoot = Join-Path $resolvedSdk 'build-tools'
        if (-not (Test-Path -LiteralPath $buildToolsRoot -PathType Container)) {
            throw "Android build-tools directory not found under $resolvedSdk"
        }
        $apksignerBat = Get-ChildItem -LiteralPath $buildToolsRoot -Directory -ErrorAction SilentlyContinue |
            Sort-Object -Property @{
                Expression = {
                    $v = $null
                    if ([version]::TryParse($_.Name, [ref]$v)) { $v } else { [version]'0.0.0' }
                }
                Descending = $true
            }, @{
                Expression = { $_.Name }
                Descending = $true
            } |
            ForEach-Object { Join-Path $_.FullName 'apksigner.bat' } |
            Where-Object { Test-Path -LiteralPath $_ -PathType Leaf } |
            Select-Object -First 1

        if (-not $apksignerBat) {
            throw "apksigner.bat not found in $buildToolsRoot\*"
        }
        Write-Ok "Using apksigner: $apksignerBat"

        Add-Type -AssemblyName System.IO.Compression.FileSystem

        $expectedXraySha = @{}
        foreach ($abi in $abis) {
            $refXray = Join-Path $root "module\bin\$abi\xray"
            if (-not (Test-Path -LiteralPath $refXray -PathType Leaf)) {
                $refXray = Join-Path $root "app\src\main\jniLibs\$abi\libxray.so"
            }
            $expectedXraySha[$abi] = Get-FileSha256Hex $refXray
        }

        $requiredModuleEntries = @(
            'AndroidManifest.xml',
            'META-INF/com/google/android/update-binary',
            'META-INF/com/google/android/updater-script',
            'customize.sh',
            'module.prop',
            'service.sh',
            'uninstall.sh',
            'action.sh',
            'bin/geoip.dat',
            'bin/geosite.dat'
        )
        $requiredLibs = @('libxray.so', 'libxhuskydg_helper.so', 'libbusybox.so', 'libbpf2socks.so')

        foreach ($item in $distTargets) {
            $sigRes = Invoke-CapturedProcess $apksignerBat ("verify --print-certs `"" + $item.Path + "`"")
            if ($sigRes.ExitCode -ne 0) {
                throw "apksigner verify failed for $($item.Name):`n$($sigRes.Output)"
            }
            if (-not $debugBuild -and ($sigRes.Output -imatch 'CN=Android Debug')) {
                throw "$($item.Name) is signed with Android Debug certificate instead of release keystore!"
            }

            $zip = [System.IO.Compression.ZipFile]::OpenRead($item.Path)
            try {
                foreach ($entryPath in $requiredModuleEntries) {
                    $entry = $zip.GetEntry($entryPath)
                    if (-not $entry -or $entry.Length -le 0) {
                        throw "$($item.Name) is missing or empty required entry: $entryPath"
                    }
                }

                $checkAbis = if ($item.Abi -eq 'universal') { $abis } else { @($item.Abi) }
                foreach ($a in $checkAbis) {
                    foreach ($libName in $requiredLibs) {
                        $libEntryPath = "lib/$a/$libName"
                        $libEntry = $zip.GetEntry($libEntryPath)
                        if (-not $libEntry -or $libEntry.Length -le 0) {
                            throw "$($item.Name) is missing or empty native library: $libEntryPath"
                        }
                        if ($libName -eq 'libxray.so') {
                            $stream = $libEntry.Open()
                            try {
                                $actualSha = Get-StreamSha256Hex $stream
                            } finally {
                                $stream.Dispose()
                            }
                            if ($actualSha -ne $expectedXraySha[$a]) {
                                throw "$($item.Name) SHA-256 mismatch for $libEntryPath (expected $($expectedXraySha[$a]), got $actualSha)"
                            }
                        }
                    }
                }
            } finally {
                $zip.Dispose()
            }

            Write-Ok "Verified signature + module zip + SHA-256: $($item.Name)"
        }
    } else {
        Write-Step "Skipping verification (--no-verify)"
    }

    # 10. Summary
    $sw.Stop()
    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Green
    Write-Host (" BUILD COMPLETE ({0:mm\:ss})" -f $sw.Elapsed) -ForegroundColor Green
    Write-Host " Output directory: $distDir" -ForegroundColor White
    Write-Host "============================================================" -ForegroundColor Green
    Get-ChildItem -LiteralPath $distDir -Filter '*.apk' -File | Sort-Object Name | ForEach-Object {
        $mb = [math]::Round($_.Length / 1MB, 2)
        Write-Host ("  {0,-48} {1,7:N2} MB" -f $_.Name, $mb)
    }

    $exitCode = 0
    }
} catch {
    Write-Host ""
    Write-Host "[ERROR] $($_.Exception.Message)" -ForegroundColor Red
    $exitCode = 1
} finally {
    if ($tempKeystore -and (Test-Path -LiteralPath $tempKeystore -PathType Leaf)) {
        Remove-Item -LiteralPath $tempKeystore -Force -ErrorAction SilentlyContinue
    }
    foreach ($secVar in @('MV_KEYSTORE_PASSWORD', 'MV_KEY_PASSWORD', 'MV_KEYSTORE_BASE64', 'MV_KEY_ALIAS', 'MV_KEYSTORE')) {
        [Environment]::SetEnvironmentVariable($secVar, $null, 'Process')
    }

    $shouldPause = switch ($pauseMode) {
        'always' { $true }
        'never'  { $false }
        default  { Test-LaunchedFromExplorer }
    }
    if ($shouldPause) {
        Write-Host ""
        Read-Host "Press Enter to close..." | Out-Null
    }
}

exit $exitCode
