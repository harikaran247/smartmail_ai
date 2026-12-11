param(
    [ValidateSet("JWT_SECRET", "AI_SERVICE_KEY", "ADMIN_BOOTSTRAP_KEY", "TOKEN_ENCRYPTION_KEY", "GMAIL_PUBSUB_VERIFICATION_TOKEN")]
    [string[]]$Names = @("JWT_SECRET", "AI_SERVICE_KEY", "ADMIN_BOOTSTRAP_KEY", "TOKEN_ENCRYPTION_KEY", "GMAIL_PUBSUB_VERIFICATION_TOKEN")
)

$random = New-Object System.Security.Cryptography.RNGCryptoServiceProvider
try {
    foreach ($name in $Names) {
        $bytes = New-Object byte[] 32
        $random.GetBytes($bytes)
        $value = [BitConverter]::ToString($bytes).Replace("-", "").ToLowerInvariant()
        Write-Output "$name=$value"
    }
}
finally {
    $random.Dispose()
}
