$ErrorActionPreference = 'Stop'

$repo = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$plan = Join-Path $repo 'docs/visual-production'
$cards = Join-Path $plan 'jutsu'
$registry = Join-Path $repo 'src/main/java/com/sekwah/narutomod/abilities/NarutoAbilities.java'
$references = Get-Content -LiteralPath (Join-Path $plan 'REFERENCES.md') -Raw -Encoding UTF8
$catalog = Get-Content -LiteralPath (Join-Path $plan 'CATALOG.md') -Raw -Encoding UTF8
$steps = Get-Content -LiteralPath (Join-Path $plan 'IMPLEMENTATION_STEPS.md') -Raw -Encoding UTF8
$failures = [System.Collections.Generic.List[string]]::new()

$registered = @(
    [regex]::Matches((Get-Content -LiteralPath $registry -Raw -Encoding UTF8), 'ABILITY\.register\(\s*"([a-z0-9_]+)"') |
        ForEach-Object { $_.Groups[1].Value }
)
if ($registered.Count -eq 0) {
    throw 'Unable to read any player abilities from NarutoAbilities.java'
}

$expected = @($registered + 'bijudama')
$actual = @(Get-ChildItem -LiteralPath $cards -Filter '*.md' -File | ForEach-Object BaseName)
$listed = @(
    [regex]::Matches($catalog, '\]\(jutsu/([a-z0-9_]+)\.md\)') |
        ForEach-Object { $_.Groups[1].Value }
)

foreach ($set in @($expected, $listed)) {
    $set | Group-Object | Where-Object Count -GT 1 | ForEach-Object {
        $failures.Add("Duplicate plan entry: $($_.Name)")
    }
}
foreach ($difference in (Compare-Object ($expected | Sort-Object) ($actual | Sort-Object))) {
    $failures.Add("Card mismatch $($difference.SideIndicator): $($difference.InputObject)")
}
foreach ($difference in (Compare-Object ($actual | Sort-Object) ($listed | Sort-Object))) {
    $failures.Add("Catalog mismatch $($difference.SideIndicator): $($difference.InputObject)")
}

$stepRows = [regex]::Matches($steps,
    '(?m)^\|\s*(\d{3})\s*\|\s*\[[^\r\n]+\]\(jutsu/([a-z0-9_]+)\.md\)\s*\|')
$scheduled = @($stepRows | ForEach-Object { $_.Groups[2].Value })
for ($i = 0; $i -lt $stepRows.Count; $i++) {
    if ([int]$stepRows[$i].Groups[1].Value -ne $i + 1) {
        $failures.Add("Unexpected step number for $($scheduled[$i])")
    }
}
foreach ($difference in (Compare-Object ($expected | Sort-Object) ($scheduled | Sort-Object))) {
    $failures.Add("Implementation step mismatch $($difference.SideIndicator): $($difference.InputObject)")
}

$sections = @('## Канон и текущая версия', '## Активная постановка', '## Инженерная часть', '**Ассеты.**', '## Приёмка')
foreach ($id in $actual) {
    $card = Get-Content -LiteralPath (Join-Path $cards "$id.md") -Raw -Encoding UTF8
    foreach ($section in $sections) {
        if (!$card.Contains($section)) {
            $failures.Add("Missing in ${id}: $section")
        }
    }
    if (!$card.Contains(('JUTSU-' + $id))) {
        $failures.Add("Expected individual acceptance check in $id")
    }
    if ($card -notmatch '(?m)^ID: `' + [regex]::Escape($id) + '`') {
        $failures.Add("Wrong ability ID in $id")
    }
    $canon = @([regex]::Matches($card, '\.\./REFERENCES\.md#(c\d{2})\)'))
    if ($canon.Count -eq 0) {
        $failures.Add("Missing canon reference in $id")
    }
    foreach ($source in $canon) {
        if ($references -notmatch ('(?m)^### ' + $source.Groups[1].Value + '\s*$')) {
            $failures.Add("Unknown canon reference in ${id}: $($source.Groups[1].Value)")
        }
    }
}

foreach ($doc in (Get-ChildItem -LiteralPath $plan -Filter '*.md' -File -Recurse)) {
    $body = Get-Content -LiteralPath $doc.FullName -Raw -Encoding UTF8
    foreach ($link in [regex]::Matches($body, '\]\(([^)\s]+)\)')) {
        $target = $link.Groups[1].Value
        if ($target -match '^(https?://|#)') {
            continue
        }
        $relative = $target.Split('#')[0]
        if (!(Test-Path -LiteralPath (Join-Path $doc.DirectoryName $relative))) {
            $failures.Add("Missing link in $($doc.Name): $target")
        }
    }
}

if ($failures.Count -gt 0) {
    throw ($failures -join [Environment]::NewLine)
}
Write-Output "Visual production plan: $($registered.Count) registered player abilities, 1 beast attack, $($actual.Count) cards, $($stepRows.Count) ordered steps. Coverage and links passed."
