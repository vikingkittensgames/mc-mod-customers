param([string]$ClientJar)

$ErrorActionPreference = 'Stop'

if (-not $ClientJar) {
    $properties = Join-Path $PSScriptRoot '../gradle.properties'
    $versionSetting = Select-String -LiteralPath $properties -Pattern '^minecraft_version=(.+)$'
    $version = $versionSetting.Matches[0].Groups[1].Value.Trim()
    $ClientJar = Join-Path $env:APPDATA ".minecraft/versions/$version/$version.jar"
}

$jarPath = (Resolve-Path -LiteralPath $ClientJar).Path
$reference = Join-Path $PSScriptRoot 'reference'
$textureRoot = 'assets/minecraft/textures/entity/villager/'
$texturePattern = '^' + [regex]::Escape($textureRoot) +
    '(villager\.png|(?:type|profession|profession_level)/[a-z0-9_]+\.png(?:\.mcmeta)?)$'

Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($jarPath)
try {
    if (-not $archive.GetEntry("${textureRoot}villager.png")) {
        throw "No villager base texture was found in $jarPath. Pass a Minecraft Java Edition client JAR."
    }

    foreach ($entry in $archive.Entries) {
        if ($entry.FullName -cmatch $texturePattern) {
            $destination = Join-Path $reference $Matches[1]
            [System.IO.Directory]::CreateDirectory((Split-Path -Parent $destination)) | Out-Null
            if (-not (Test-Path -LiteralPath $destination)) {
                [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $destination)
            }
        }
    }
} finally {
    $archive.Dispose()
}

$modelPath = Join-Path $reference 'villager.jem'
if (-not (Test-Path -LiteralPath $modelPath)) {
    $modelUrl = 'https://raw.githubusercontent.com/ewanhowell5195/cemTemplateModels/main/' +
        'assets/minecraft/optifine/cem/villager.jem'
    $download = Invoke-WebRequest -Uri $modelUrl -UseBasicParsing
    [System.IO.File]::WriteAllText($modelPath, $download.Content)
}
Write-Output "Open $modelPath in Blockbench."
