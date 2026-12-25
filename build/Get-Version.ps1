<#
.SYNOPSIS
  Calculates the product version MAJOR.MINOR.PATCH.BUILD from the commit history, starting at 1.0.0.0.

.DESCRIPTION
  Walks one timeline from the oldest commit. The first commit is 1.0.0.0. Every later commit can hold items of
  several kinds; each kind it holds raises its part once, highest first, and a raised part resets the lower ones:

    MAJOR + 1   a breaking change: a line starting "BREAKING CHANGE:", a subject starting "BREAKING", or a type
                with "!" such as "feat!:" or "fix(api)!:". The new version is always X.0.0.0: the commit's other
                sections raise nothing more
    MINOR + 1   a "Features:" section
    PATCH + 1   a "Changes:", "Fixes:" or "Security:" section
    BUILD + 1   a "Build/CI:" section
    nothing     a "Docs:" section: documents are not project code
    BUILD + 1   product files changed but no section raises a part (for example a "docs:" commit that also
                edits code), so every build has its own version

  Example: Features, Fixes and Build/CI items take 2.22.1.1 to 2.23.0.0, then 2.23.1.0, then 2.23.1.1.

  The kinds come from the body sections (see the version-management skill). A commit without sections is
  read from its subject type instead: "feat" or "Add" = Features; "chore", "ci", "build", "test" or "style" =
  Build/CI; "docs" = nothing; any other type = Changes.

  A commit that changes only files outside the product (see $nonProductPaths: docs/, Markdown files, IDE settings
  in .idea/ and .run/, .gitmessage, .gitignore, .gitattributes, .claude/) leaves the version unchanged, whatever its message.
  The Build workflow does not run for a push that changes only such files (its "paths" filter lists the same files).

  A line "Version: X.Y.Z" in a commit message sets MAJOR.MINOR.PATCH to that value (BUILD = 0) instead.

  The timeline is the first-parent history of HEAD, plus the commits listed in build/source-history.txt: the
  source repositories merged into this one, commits inside merged branches and
  commits on other branches. Each listed commit goes in before the first first-parent commit dated after it
  (author date). Listed commits count towards the version only; they are not part of HEAD's first-parent line.
  Their original messages have no sections, so the file names each one's sections ("none" = no product change).

.PARAMETER Explain
  Prints every commit with the version it produced instead of only the final version.
#>
param(
    [string]$RepositoryRoot = [IO.Path]::GetDirectoryName($PSScriptRoot),
    [switch]$Explain
)

$ErrorActionPreference = 'Stop'
$root = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($RepositoryRoot)
$fieldSeparator = [char]0x1f
$recordSeparator = [char]0x1e

# Files that are not part of the product: changing only these does not change the version. Keep it in step
# with the "paths" filter in the build workflow (.github/workflows/).
$nonProductPaths = '^docs/', '\.md$', '^\.idea/', '^\.run/', '^\.gitmessage$', '^\.gitignore$', '^\.gitattributes$', '^\.claude/'
$nonProduct = $nonProductPaths -join '|'

# Which version part each body section raises (Docs: none, documents are not project code).
$sectionPart = @{ 'Features' = 'MINOR'; 'Changes' = 'PATCH'; 'Fixes' = 'PATCH'; 'Security' = 'PATCH'; 'Docs' = ''; 'Build/CI' = 'BUILD' }

# This script runs on every build, so it uses one git call and plain language features instead of pipelines.

# The parts (MINOR, PATCH, BUILD) a commit raises, from its sections or, without sections, its subject type.
function Get-Parts([string]$Subject, [string]$Body, [string]$Sections) {
    $names = @(
        if ($Sections) { foreach ($name in $Sections.Split(',')) { if ($name.Trim()) { $name.Trim() } } }
        else { foreach ($match in [regex]::Matches($Body, '(?m)^(Features|Changes|Fixes|Security|Docs|Build/CI):\s*$')) { $match.Groups[1].Value } }
    )
    if ($names.Count) {
        if ($names -contains 'none') { return }
        foreach ($name in $names) {
            if (-not $sectionPart.ContainsKey($name)) { throw "Unknown section '$name' for commit: $Subject" }
            if ($sectionPart[$name]) { $sectionPart[$name] }
        }
        return
    }
    if ($Subject -match '^feat(ure)?(\([^)]*\))?!?:' -or $Subject -cmatch '^Add\b') { return 'MINOR' }
    if ($Subject -match '^docs(\([^)]*\))?!?:') { return }
    if ($Subject -match '^(chore|ci|build|test|tests|style)(\([^)]*\))?!?:') { return 'BUILD' }
    'PATCH'
}

# One record per first-parent commit, oldest first, with the files it changed (a merge: compared with its first parent).
$log = & git -C $root log --first-parent --reverse --diff-merges=first-parent --name-only --date=format:'%Y-%m-%d %H:%M' "--format=%x1e%h%x1f%ad%x1f%s%x1f%b%x1f" HEAD
if ($LASTEXITCODE -ne 0) { throw "git log failed with exit code $LASTEXITCODE." }

# Version-only commits, oldest first; the same date keeps the file's order.
$listed = @()
$historyFile = [IO.Path]::Combine($root, 'build', 'source-history.txt')
if ([IO.File]::Exists($historyFile)) {
    $index = 0
    $entries = foreach ($line in [IO.File]::ReadAllLines($historyFile)) {
        if ($line -match '^\s*#' -or -not $line.Trim()) { continue }
        $f = $line.Split([char[]]'|', 5)
        if ($f.Count -lt 5 -or $f[0] -notmatch '^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$' -or -not $f[4].Trim()) { throw "Invalid line in build/source-history.txt: $line" }
        $index++
        [pscustomobject]@{ Date = $f[0]; Origin = $f[1].Trim(); Commit = $f[2].Trim(); Subject = $f[3].Trim(); Body = ''; Sections = $f[4].Trim(); Files = @(); Index = $index }
    }
    $listed = @($entries | Sort-Object Date, Index)
}

$next = 0
$timeline = @(
    foreach ($record in ($log -join "`n").Split($recordSeparator)) {
        if (-not $record.Trim()) { continue }
        $fields = $record.Split($fieldSeparator)
        $date = $fields[1].Trim()
        while ($next -lt $listed.Count -and [string]::CompareOrdinal($listed[$next].Date, $date) -lt 0) { $listed[$next]; $next++ }
        [pscustomobject]@{
            Commit = $fields[0].Trim(); Date = $date; Origin = ''; Sections = ''; Subject = $fields[2].Trim(); Body = $fields[3]
            Files = $fields[4].Split([char[]]"`n", [StringSplitOptions]::RemoveEmptyEntries)
        }
    }
    while ($next -lt $listed.Count) { $listed[$next]; $next++ }
)
if ($timeline.Count -eq 0) { throw 'The repository has no commits.' }

$major = 1; $minor = 0; $patch = 0; $build = 0
$first = $true
foreach ($item in $timeline) {
    $subject = $item.Subject; $body = $item.Body

    # Files outside the product only (or no file at all)?
    $productFile = [bool]$item.Origin
    foreach ($file in $item.Files) { if ($file.Trim() -notmatch $nonProduct) { $productFile = $true; break } }

    if ($first) {
        $first = $false
        $reason = 'first commit'
    }
    elseif ($body -match '(?m)^\s*Version:\s*(\d+)\.(\d+)\.(\d+)\s*$') {
        $major = [int]$Matches[1]; $minor = [int]$Matches[2]; $patch = [int]$Matches[3]; $build = 0
        $reason = 'Version: line'
    }
    elseif (-not $productFile -or $item.Sections -eq 'none') {
        $reason = 'no product change'
    }
    elseif ($subject -match '^[A-Za-z]+(\([^)]*\))?!:' -or $subject -cmatch '^BREAKING' -or $body -cmatch '(?m)^BREAKING CHANGE:') {
        # A breaking change starts a clean X.0.0.0, whatever else the commit holds.
        $major++; $minor = 0; $patch = 0; $build = 0
        $reason = 'MAJOR'
    }
    else {
        $parts = @(Get-Parts $subject $body $item.Sections)
        $raised = @()
        if ($parts -contains 'MINOR') { $minor++; $patch = 0; $build = 0; $raised += 'MINOR' }
        if ($parts -contains 'PATCH') { $patch++; $build = 0; $raised += 'PATCH' }
        if ($parts -contains 'BUILD') { $build++; $raised += 'BUILD' }
        $reason = $raised -join '+'
        # Product files changed but no section raises a part (e.g. only Docs): BUILD + 1, so every build has its own version.
        if (-not $raised) { $build++; $reason = 'BUILD (product files)' }
    }

    if ($Explain) {
        $origin = if ($item.Origin) { "[$($item.Origin)] " } else { '' }
        '{0,-14} {1,-22} {2,-8} {3}{4}' -f "$major.$minor.$patch.$build", $reason, $item.Commit, $origin, $subject
    }
}

foreach ($part in $major, $minor, $patch, $build) {
    if ($part -gt 65534) { throw "Version $major.$minor.$patch.$build has a part above 65534, the Windows file version limit." }
}
if (-not $Explain) { "$major.$minor.$patch.$build" }
