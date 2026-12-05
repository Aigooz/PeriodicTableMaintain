param(
    [string]$Repository = "Aigooz/PeriodicTableMaintain",
    [string]$Branch = "main",
    [int]$Concurrency = 6
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path -LiteralPath (Join-Path $PSScriptRoot "..")).Path
Push-Location $root
try {
    $dirty = git status --porcelain
    if (-not [string]::IsNullOrWhiteSpace(($dirty -join ""))) {
        throw "The worktree must be clean before uploading a Git snapshot."
    }
    $head = (git rev-parse HEAD).Trim()
    $message = (@(git log -1 --pretty=%B) -join "`n").Trim()
    $token = (gh auth token).Trim()
    if ([string]::IsNullOrWhiteSpace($token)) {
        throw "gh is not authenticated."
    }

    $headers = @{
        Authorization = "Bearer $token"
        Accept = "application/vnd.github+json"
        "X-GitHub-Api-Version" = "2022-11-28"
        "User-Agent" = "PeriodicTableMaintain-Uploader"
    }
    $apiRoot = "https://api.github.com/repos/$Repository"

    $treeLines = @(git -c core.quotePath=false ls-tree -r HEAD)
    $files = foreach ($line in $treeLines) {
        $match = [regex]::Match(
            $line,
            "^(?<mode>[0-9]{6}) blob (?<sha>[0-9a-f]{40})\t(?<path>.+)$"
        )
        if (-not $match.Success) {
            throw "Unable to parse git tree entry: $line"
        }
        [pscustomobject]@{
            Mode = $match.Groups["mode"].Value
            Sha = $match.Groups["sha"].Value
            Path = $match.Groups["path"].Value
        }
    }

    $blobs = $files | ForEach-Object -ThrottleLimit $Concurrency -Parallel {
        $file = $_
        $localPath = [System.IO.Path]::Combine($using:root, $file.Path.Replace("/", "\"))
        if (-not (Test-Path -LiteralPath $localPath -PathType Leaf)) {
            throw "Missing worktree file: $($file.Path)"
        }
        $git = [System.Diagnostics.ProcessStartInfo]::new("git")
        $git.WorkingDirectory = $using:root
        $git.UseShellExecute = $false
        $git.RedirectStandardOutput = $true
        $git.RedirectStandardError = $true
        $null = $git.ArgumentList.Add("cat-file")
        $null = $git.ArgumentList.Add("blob")
        $null = $git.ArgumentList.Add($file.Sha)
        $process = [System.Diagnostics.Process]::new()
        $process.StartInfo = $git
        if (-not $process.Start()) {
            throw "Could not read Git blob for $($file.Path)."
        }
        $content = [System.IO.MemoryStream]::new()
        $process.StandardOutput.BaseStream.CopyTo($content)
        $errorText = $process.StandardError.ReadToEnd()
        $process.WaitForExit()
        $exitCode = $process.ExitCode
        $process.Dispose()
        if ($exitCode -ne 0) {
            $content.Dispose()
            throw "Could not read Git blob for $($file.Path): $errorText"
        }
        $blobBytes = $content.ToArray()
        $content.Dispose()

        $body = @{
            content = [Convert]::ToBase64String($blobBytes)
            encoding = "base64"
        } | ConvertTo-Json -Compress
        $uri = "$using:apiRoot/git/blobs"
        $headers = @{
            Authorization = "Bearer $using:token"
            Accept = "application/vnd.github+json"
            "X-GitHub-Api-Version" = "2022-11-28"
            "User-Agent" = "PeriodicTableMaintain-Uploader"
        }

        $response = $null
        for ($attempt = 1; $attempt -le 4; $attempt++) {
            try {
                $response = Invoke-RestMethod `
                    -Uri $uri `
                    -Method Post `
                    -Headers $headers `
                    -ContentType "application/json" `
                    -Body $body
                break
            } catch {
                if ($attempt -eq 4) {
                    throw "Uploading blob $($file.Path) failed: $($_.Exception.Message)"
                }
                Start-Sleep -Seconds ($attempt * 2)
            }
        }
        [pscustomobject]@{
            Path = $file.Path
            Mode = $file.Mode
            Sha = $response.sha
        }
    }

    if (@($blobs).Count -ne $files.Count) {
        throw "GitHub blob count did not match the local tree."
    }

    $treeBody = @{
        tree = @(
            $blobs | Sort-Object Path | ForEach-Object {
                @{
                    path = $_.Path
                    mode = $_.Mode
                    type = "blob"
                    sha = $_.Sha
                }
            }
        )
    } | ConvertTo-Json -Depth 8 -Compress
    $tree = Invoke-RestMethod `
        -Uri "$apiRoot/git/trees" `
        -Method Post `
        -Headers $headers `
        -ContentType "application/json" `
        -Body $treeBody

    $remoteRef = $null
    $remoteHead = $null
    try {
        $encodedRef = [uri]::EscapeDataString("heads/$Branch")
        $remoteRef = Invoke-RestMethod `
            -Uri "$apiRoot/git/ref/$encodedRef" `
            -Headers $headers
        $remoteHead = $remoteRef.object.sha
    } catch {
        if ($_.Exception.Response.StatusCode.value__ -ne 404) {
            throw
        }
    }

    $parents = [System.Collections.Generic.List[string]]::new()
    if ($remoteHead) {
        $parents.Add([string]$remoteHead)
    }
    $commitPayload = [ordered]@{
        message = $message
        tree = $tree.sha
        parents = [object[]]$parents.ToArray()
    }
    $commit = Invoke-RestMethod `
        -Uri "$apiRoot/git/commits" `
        -Method Post `
        -Headers $headers `
        -ContentType "application/json" `
        -Body ($commitPayload | ConvertTo-Json -Depth 5 -Compress)

    if ($remoteHead) {
        $refPayload = @{
            sha = $commit.sha
            force = $false
        } | ConvertTo-Json -Compress
        $updated = Invoke-RestMethod `
            -Uri "$apiRoot/git/refs/heads/$Branch" `
            -Method Patch `
            -Headers $headers `
            -ContentType "application/json" `
            -Body $refPayload
    } else {
        $refPayload = @{
            ref = "refs/heads/$Branch"
            sha = $commit.sha
        } | ConvertTo-Json -Compress
        $updated = Invoke-RestMethod `
            -Uri "$apiRoot/git/refs" `
            -Method Post `
            -Headers $headers `
            -ContentType "application/json" `
            -Body $refPayload
    }

    Write-Host "Uploaded $($files.Count) files as GitHub commit $($commit.sha)."
    Write-Host "Local HEAD: $head"
    Write-Host "Remote ref: $($updated.ref)"
} finally {
    Pop-Location
}
