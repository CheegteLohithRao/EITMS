$ErrorActionPreference = 'Stop'

$configDirectory = Join-Path $env:USERPROFILE '.eitms'
$configPath = Join-Path $configDirectory 'db.properties'
$jdbcUrl = 'jdbc:mysql://localhost:3306/eitms_v2_validation?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'

New-Item -ItemType Directory -Path $configDirectory -Force | Out-Null

$username = Read-Host 'MySQL username for eitms_v2_validation'
if ([string]::IsNullOrWhiteSpace($username) -or $username.Contains("`r") -or $username.Contains("`n")) {
    throw 'A single-line MySQL username is required.'
}

$securePassword = Read-Host 'MySQL password (input is hidden)' -AsSecureString
$passwordBstr = [IntPtr]::Zero
try {
    $passwordBstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordBstr)
    if ([string]::IsNullOrEmpty($password) -or $password.Contains("`r") -or $password.Contains("`n")) {
        throw 'A non-empty, single-line MySQL password is required.'
    }

    $builder = New-Object System.Text.StringBuilder
    foreach ($character in $password.ToCharArray()) {
        $code = [int]$character
        if ($character -eq '\') {
            [void]$builder.Append('\\')
        } elseif ($character -eq ' ') {
            [void]$builder.Append('\ ')
        } elseif ($character -eq ':' -or $character -eq '=' -or $character -eq '#' -or $character -eq '!') {
            [void]$builder.Append('\').Append($character)
        } elseif ($code -lt 32 -or $code -gt 126) {
            [void]$builder.Append('\u').Append($code.ToString('x4'))
        } else {
            [void]$builder.Append($character)
        }
    }

    $content = @(
        "db.url=$jdbcUrl"
        "db.username=$username"
        "db.password=$($builder.ToString())"
    ) -join "`r`n"
    [System.IO.File]::WriteAllText($configPath, $content + "`r`n", [System.Text.Encoding]::ASCII)
    Write-Output "External database configuration written to $configPath."
} finally {
    if ($passwordBstr -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordBstr)
    }
    if ($null -ne $securePassword) {
        $securePassword.Dispose()
    }
    Remove-Variable password,content -ErrorAction SilentlyContinue
}
