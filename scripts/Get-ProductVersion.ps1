<#
.SYNOPSIS
  Calculates MAJOR.MINOR.PATCH.BUILD from the repository's first-parent history.

.DESCRIPTION
  The first commit is 2.0.0.0. Each later commit changes the version according
  to its message:

    MAJOR + 1, remaining parts = 0   Breaking change
    MINOR + 1, PATCH and BUILD = 0   "feat:", "feat(scope):", or subject starting "Add"
    BUILD + 1                        chore, ci, build, test, or style commit
    PATCH + 1, BUILD = 0             Any other commit

  A "Version: X.Y.Z" line in a later commit body sets the version to X.Y.Z.0.
  Android builds use this version as versionName and the first-parent commit
  count as versionCode.

.PARAMETER RepositoryRoot
  Git repository root. Defaults to the parent directory of this script.

.PARAMETER Explain
  Prints every commit with the version it produced.
#>
param(
    [string]$RepositoryRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$Ref = 'HEAD',
    [switch]$Explain
)

$ErrorActionPreference = 'Stop'
$fieldSeparator = [char]0x1f
$recordSeparator = [char]0x1e

$log = & git -C $RepositoryRoot log --first-parent --reverse "--format=%h%x1f%s%x1f%b%x1e" $Ref
if ($LASTEXITCODE -ne 0) { throw "git log failed with exit code $LASTEXITCODE." }
$records = ($log -join "`n").Split($recordSeparator) | Where-Object { $_.Trim() }
if ($records.Count -eq 0) { throw 'The repository has no commits.' }

$major = 2; $minor = 0; $patch = 0; $build = 0
$first = $true
foreach ($record in $records) {
    $fields = $record.Trim("`n", "`r").Split($fieldSeparator, 3)
    $commit = if ($fields.Count -gt 0) { $fields[0].Trim() } else { '' }
    $subject = if ($fields.Count -gt 1) { $fields[1].Trim() } else { '' }
    $body = if ($fields.Count -gt 2) { $fields[2] } else { '' }

    if ($first) {
        $first = $false
        $reason = 'first commit'
    }
    elseif ($body -match '(?m)^\s*Version:\s*(\d+)\.(\d+)\.(\d+)\s*$') {
        $major = [int]$Matches[1]; $minor = [int]$Matches[2]; $patch = [int]$Matches[3]; $build = 0
        $reason = 'Version: line'
    }
    elseif ($subject -match '^[A-Za-z]+(\([^)]*\))?!:' -or
        $subject -cmatch '^BREAKING' -or
        "$subject`n$body" -cmatch 'BREAKING CHANGE') {
        $major++; $minor = 0; $patch = 0; $build = 0
        $reason = 'breaking change'
    }
    elseif ($subject -match '^feat(ure)?(\([^)]*\))?:' -or $subject -cmatch '^Add\b') {
        $minor++; $patch = 0; $build = 0
        $reason = 'feature'
    }
    elseif ($subject -match '^(chore|ci|build|test|tests|style)(\([^)]*\))?:') {
        $build++
        $reason = 'housekeeping'
    }
    else {
        $patch++; $build = 0
        $reason = 'change'
    }

    if ($Explain) {
        '{0,-14} {1,-16} {2,-8} {3}' -f "$major.$minor.$patch.$build", $reason, $commit, $subject
    }
}

foreach ($part in $major, $minor, $patch, $build) {
    if ($part -gt 65534) {
        throw "Version $major.$minor.$patch.$build has a part above 65534, the Windows file version limit."
    }
}
if (-not $Explain) { "$major.$minor.$patch.$build" }
