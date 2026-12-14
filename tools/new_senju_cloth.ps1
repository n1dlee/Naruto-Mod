param(
    [switch] $Inventory
)

Add-Type -AssemblyName System.Drawing
$cloth = [System.Drawing.Bitmap]::new(64, 64)
try {
    for ($y = 0; $y -lt 64; $y++) {
        for ($x = 0; $x -lt 64; $x++) {
            $weave = (($x * 73 -bxor $y * 29) % 8)
            $fold = [int](5.0 * [Math]::Cos(0.76 * $x + 0.075 * $y))
            $shade = 36 + $weave + $fold
            $cloth.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $shade, $shade + 3, $shade + 5))
        }
    }
    $cloud = @('..oo.....', '.o##o.oo.', 'o####o##o', 'o#######o', '.o#####o.', '..ooo....')
    $edge = [System.Drawing.Color]::FromArgb(255, 159, 166, 168)
    $white = [System.Drawing.Color]::FromArgb(255, 248, 247, 239)
    $columns = if ($Inventory) { @(8, 20) } else { @(4, 18) }
    $row = if ($Inventory) { 39 } else { 7 }
    foreach ($startX in $columns) {
        for ($y = 0; $y -lt $cloud.Count; $y++) {
            for ($x = 0; $x -lt $cloud[$y].Length; $x++) {
                $color = switch ($cloud[$y][$x]) {
                    'o' { $edge }
                    '#' { $white }
                }
                if ($null -ne $color) {
                    $cloth.SetPixel($startX + $x, $row + $y, $color)
                }
            }
        }
    }
    $name = if ($Inventory) { 'senju_field_preview.png' } else { 'senju_field_cloth.png' }
    $path = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot "../src/main/resources/assets/narutomod/textures/blocks/gear/$name"))
    [System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($path)) | Out-Null
    $cloth.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
}
finally {
    $cloth.Dispose()
}
