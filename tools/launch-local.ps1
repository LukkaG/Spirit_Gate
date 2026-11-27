[CmdletBinding()]
param(
    [ValidateSet('Rpg', 'Sprites', 'Studio', 'Map', 'Mobs', 'PrivateClient')][string]$Mode = 'Rpg',
    [string]$MapFolder = '',
    [string]$EndpointConfig = '',
    [switch]$Geometric,
    [switch]$BuildOnly
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
try {
    $project = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
    # Resolve antes da troca de diretório para aceitar caminhos externos relativos ao operador.
    if ($Mode -eq 'PrivateClient') {
        if (-not $EndpointConfig -or -not (Test-Path -LiteralPath $EndpointConfig -PathType Leaf)) {
            throw 'Informe -EndpointConfig com o arquivo properties do ensaio autorizado.'
        }
        $EndpointConfig = (Resolve-Path -LiteralPath $EndpointConfig).Path
    }
    Set-Location -LiteralPath $project
    # O cache compara somente fontes/recursos: trocar o endpoint externo não recompila.
    $build = & (Join-Path $PSScriptRoot 'compile-local.ps1') -PassThru
    if ($BuildOnly) { Write-Host '[Spirit Gate] Compilacao concluida.'; exit 0 }
    $javaArguments = @()
    switch ($Mode) {
        'PrivateClient' {
            $entry = 'com.projetok.multiplayer.RpgNetworkClientLauncher'
            $clientArguments = @('--endpoint-config', $EndpointConfig)
        }
        'Mobs' { $entry = 'com.projetok.rpg.MobPlaytest'; $clientArguments = @() }
        'Studio' { $entry = 'com.projetok.studio.WorldStudio'; $clientArguments = @('--project', $project) }
        'Map' {
            if (-not $MapFolder -or -not (Test-Path -LiteralPath $MapFolder -PathType Container)) {
                throw 'Informe a pasta de mapa exportada: testar-mapa-rpg.cmd "pasta-exportada"'
            }
            $entry = 'com.projetok.studio.StudioPlaytest'
            $clientArguments = @([IO.Path]::GetFullPath($MapFolder), $project)
        }
        default {
            $entry = 'com.projetok.prototype.rpg.RpgLauncher'
            $clientArguments = @()
            if ($Mode -eq 'Sprites' -and -not $Geometric) {
                $scale = if ($env:SPIRIT_GATE_SPRITE_SCALE) { $env:SPIRIT_GATE_SPRITE_SCALE } else { '1.0' }
                $frame = if ($env:SPIRIT_GATE_FRAME_MS) { $env:SPIRIT_GATE_FRAME_MS } else { '125' }
                $javaArguments += @("-Dspiritgate.rpg.spriteScale=$scale", "-Dspiritgate.rpg.spriteFrameMillis=$frame")
                $clientArguments = @('--experimental-player-sprites')
            }
            if ($Geometric) { $javaArguments += '-Dspiritgate.rpg.experimentalSprites=false' }
        }
    }
    Write-Host '[Spirit Gate] Abrindo cliente...'
    & $build.Java @javaArguments -cp $build.Classes $entry @clientArguments
    if ($LASTEXITCODE -ne 0) { throw "O cliente terminou com codigo $LASTEXITCODE." }
    exit 0
} catch {
    if (-not $_.Exception.Data.Contains('SpiritGateErrorReport')) {
        $details = ($_ | Out-String) + "`n" + $_.ScriptStackTrace
        & (Join-Path $PSScriptRoot 'registrar-erro-local.ps1') -Contexto "execucao local ($Mode)" -Detalhes $details
    }
    Write-Host "[Spirit Gate] ERRO: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}
