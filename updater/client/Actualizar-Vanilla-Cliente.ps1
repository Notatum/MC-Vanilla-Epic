param(
    [Parameter(Mandatory=$true)][string]$GameDir,
    [Parameter(Mandatory=$true)][string]$CacheDir,
    [Parameter(Mandatory=$true)][string]$PackUrl,
    [ValidateSet('Client','Server')][string]$Side='Client',
    [ValidateSet('Incremental','Strict')][string]$Mode='Incremental',
    [switch]$NoLaunch
)
$ErrorActionPreference='Stop'
[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12
if(!('VanillaAssetStore' -as [type])) {
    $assetSource=Join-Path $PSScriptRoot 'AssetStore.cs'
    if(!(Test-Path -LiteralPath $assetSource)){$assetSource=Join-Path $PSScriptRoot '..\launcher\AssetStore.cs'}
    Add-Type -Path $assetSource -ReferencedAssemblies System.Web.Extensions,System.Core
}
$utf8=[Text.UTF8Encoding]::new($false)
$root=[IO.Path]::GetFullPath($GameDir).TrimEnd('\')
$cache=[IO.Path]::GetFullPath($CacheDir).TrimEnd('\')
function Child([string]$Base,[string]$Relative) {
    if([IO.Path]::IsPathRooted($Relative) -or $Relative -match '(^|[\\/])\.\.([\\/]|$)'){throw 'Ruta relativa inválida.'}
    $value=[IO.Path]::GetFullPath((Join-Path $Base $Relative))
    if(!$value.StartsWith($Base+'\',[StringComparison]::OrdinalIgnoreCase)){throw 'Ruta fuera de la instalación.'}
    $cursor=$value
    while($cursor -and $cursor.Length -ge $Base.Length){
        if((Test-Path -LiteralPath $cursor) -and ((Get-Item -LiteralPath $cursor -Force).Attributes -band [IO.FileAttributes]::ReparsePoint)){throw 'La instalación no admite enlaces de archivos o carpetas.'}
        $cursor=Split-Path -Parent $cursor
    }
    return $value
}
function Atomic-Json([string]$Path,$Data){
    New-Item -ItemType Directory -Path (Split-Path -Parent $Path) -Force | Out-Null
    $temp=$Path+'.new-'+[guid]::NewGuid().ToString('N')
    [IO.File]::WriteAllText($temp,($Data | ConvertTo-Json -Depth 100),$utf8)
    Publish-File $temp $Path
}
function Publish-File([string]$Temporary,[string]$Destination){
    for($attempt=0;$attempt -lt 20;$attempt++){
        try {
            if(Test-Path -LiteralPath $Destination){[IO.File]::Replace($Temporary,$Destination,[NullString]::Value)}else{[IO.File]::Move($Temporary,$Destination)}
            return
        } catch {
            $cause=$_.Exception
            while($cause.InnerException){$cause=$cause.InnerException}
            if($cause -isnot [IO.IOException] -or $attempt -eq 19){throw ('No se pudo publicar '+[IO.Path]::GetFileName($Destination)+': '+$cause.Message)}
            Start-Sleep -Milliseconds 250
        }
    }
}
if($root -eq [IO.Path]::GetPathRoot($root).TrimEnd('\')){throw 'La instalación no puede ser la raíz de un disco.'}
if(([uri]$PackUrl).Scheme -notin @('http','https')){throw 'El origen debe usar HTTP o HTTPS.'}
New-Item -ItemType Directory -Path $root,$cache -Force | Out-Null
$null=Child $root 'mods';$null=Child $cache 'objects'
$lock=$null;$operations=[Collections.Generic.List[object]]::new();$committed=$false
try {
    # The server manager holds this exact lock for the lifetime of Java.
    $lockName=if($Side -eq 'Server'){'server.lock'}else{'update.lock'}
    $lock=[IO.File]::Open((Join-Path $root $lockName),[IO.FileMode]::OpenOrCreate,[IO.FileAccess]::ReadWrite,[IO.FileShare]::None)
    $text=(Invoke-WebRequest -UseBasicParsing -Uri $PackUrl -TimeoutSec 45).Content
    $pack=$text | ConvertFrom-Json
    if($pack.schema -ne 1 -or $pack.minecraft -ne '1.21.1' -or $pack.fabric -notmatch '^\d+\.\d+\.\d+$' -or $pack.profile -notmatch '^[A-Za-z0-9_.-]+$'){throw 'Publicación incompatible o inválida.'}
    $statePath=Join-Path $root '.vanilla-client-release.json'
    $previous=$null
    if(Test-Path -LiteralPath $statePath){$previous=Get-Content -Raw -Encoding UTF8 -LiteralPath $statePath | ConvertFrom-Json}
    $includedSides=@('both',$Side.ToLowerInvariant())
    $entries=@($pack.files | Where-Object {$_.side -in $includedSides})
    $paths=@{};$prepared=[Collections.Generic.List[object]]::new()
    foreach($entry in $entries){
        if($entry.path -notmatch '^(mods/[A-Za-z0-9_.+() -]+\.jar|shaderpacks/[A-Za-z0-9_.+() -]+\.zip)$' -or $entry.sha256 -notmatch '^[a-f0-9]{64}$' -or $paths.ContainsKey($entry.path)){throw 'Archivo o hash inválido en el pack.'}
        if(([uri]$entry.url).Scheme -ne 'https'){throw 'Los mods deben proceder de un origen HTTPS.'}
        $paths[$entry.path]=$true
        $target=Child $root $entry.path
        $object=Child $cache ('objects/'+$entry.sha256)
        [VanillaAssetStore]::Ensure($entry.url,$object,$entry.sha256,$target)
        $prepared.Add(@{entry=$entry;target=$target;source=$object})
    }
    $metadata=@{}
    foreach($name in @('minecraft.json','fabric.json')){
        $record=$pack.metadata.$name
        if($record.path -ne ('runtime/'+$name) -or $record.sha256 -notmatch '^[a-f0-9]{64}$'){throw 'Metadatos de runtime inválidos.'}
        $object=Child $cache ('objects/'+$record.sha256)
        [VanillaAssetStore]::Ensure(([uri]::new([uri]$PackUrl,$record.path)).ToString(),$object,$record.sha256,$null)
        $metadata[$name]=Get-Content -Raw -Encoding UTF8 -LiteralPath $object | ConvertFrom-Json
    }
    $defaultsHashes=@{}
    foreach($entry in $pack.defaults){
        if($entry.side -notin $includedSides){continue}
        if($entry.path -notmatch '^(config/[A-Za-z0-9_.-]+\.(toml|json|properties)|shaderpacks/[A-Za-z0-9_.+() -]+\.zip\.txt)$' -or $entry.sha256 -notmatch '^[a-f0-9]{64}$'){throw 'Configuración predeterminada inválida.'}
        $target=Child $root $entry.path
        $defaultsHashes[$entry.path]=$entry.sha256
        $storedHash=$null
        if($previous -and $previous.defaultsHashes){$property=$previous.defaultsHashes.PSObject.Properties[$entry.path];if($property){$storedHash=$property.Value}}
        if($previous -and ($previous.defaultsRevision -eq $pack.defaultsRevision -or $storedHash -eq $entry.sha256) -and (Test-Path -LiteralPath $target)){continue}
        $object=Child $cache ('objects/'+$entry.sha256)
        [VanillaAssetStore]::Ensure(([uri]::new([uri]$PackUrl,$entry.source)).ToString(),$object,$entry.sha256,$null)
        $effective=$entry
        if($entry.path -eq 'config/DistantHorizons.toml' -and (Test-Path -LiteralPath $target)){
            # Keep the existing DH server identity when applying a visual profile.
            $oldText=[IO.File]::ReadAllText($target,$utf8);$identity=[Collections.Generic.List[string]]::new()
            foreach($name in @('serverId','serverKey','levelKeyPrefix')){
                $match=[regex]::Match($oldText,('(?m)^[ \t]*'+$name+'[ \t]*=[ \t]*([^\r\n]+)'))
                if($match.Success){$identity.Add($name+' = '+$match.Groups[1].Value)}
            }
            if($identity.Count){
                $merged=[IO.File]::ReadAllText($object,$utf8).Replace('[server]',('[server]'+"`n"+($identity -join "`n")))
                $object=Child $cache ('merged-defaults/'+[guid]::NewGuid().ToString('N')+'.toml')
                New-Item -ItemType Directory -Path (Split-Path -Parent $object) -Force | Out-Null
                [IO.File]::WriteAllText($object,$merged,$utf8)
                $effective=@{path=$entry.path;sha256=(Get-FileHash -LiteralPath $object -Algorithm SHA256).Hash.ToLowerInvariant()}
            }
        }
        $prepared.Add(@{entry=$effective;target=$target;source=$object})
    }
    if($metadata['minecraft.json'].id -ne $pack.minecraft -or $metadata['fabric.json'].inheritsFrom -ne $pack.minecraft){throw 'Las versiones de Minecraft y Fabric no coinciden.'}
    $backup=Join-Path $root ('.vanilla-backups/'+(Get-Date -Format 'yyyyMMdd-HHmmss')+'-'+[guid]::NewGuid().ToString('N').Substring(0,6))
    $changed=0;$kept=0
    foreach($item in $prepared){
        $entry=$item.entry;$target=$item.target
        if((Test-Path -LiteralPath $target) -and (Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash -eq $entry.sha256){$kept++;continue}
        $old=$null
        if(Test-Path -LiteralPath $target){$old=Child $backup $entry.path;New-Item -ItemType Directory -Path (Split-Path -Parent $old) -Force | Out-Null;[IO.File]::Copy($target,$old)}
        $operations.Add(@{target=$target;old=$old})
        New-Item -ItemType Directory -Path (Split-Path -Parent $target) -Force | Out-Null
        $temp=$target+'.new-'+[guid]::NewGuid().ToString('N');[IO.File]::Copy($item.source,$temp)
        Publish-File $temp $target
        $changed++
    }
    if($previous){foreach($oldEntry in $previous.files){
        if($paths.ContainsKey([string]$oldEntry.path)){continue}
        if($oldEntry.path -notmatch '^(mods/[A-Za-z0-9_.+() -]+\.jar|shaderpacks/[A-Za-z0-9_.+() -]+\.zip)$'){throw 'El estado anterior contiene una ruta inválida.'}
        $oldTarget=Child $root $oldEntry.path
        if(!(Test-Path -LiteralPath $oldTarget)){continue}
        $saved=Child $backup $oldEntry.path;New-Item -ItemType Directory -Path (Split-Path -Parent $saved) -Force | Out-Null
        [IO.File]::Copy($oldTarget,$saved);$operations.Add(@{target=$oldTarget;old=$saved})
        [IO.File]::Delete($oldTarget)
    }}
    if($Side -eq 'Client'){
        $profile=$metadata['minecraft.json'];$fabric=$metadata['fabric.json']
        $profile.id=$pack.profile;$profile.mainClass=$fabric.mainClass
        $profile.libraries=@($fabric.libraries)+@($profile.libraries)
        $profile.arguments.jvm=@($profile.arguments.jvm)+@($fabric.arguments.jvm)
        $profile.arguments.game=@($profile.arguments.game)+@($fabric.arguments.game)
        $profileDir=Child $root ('versions/'+$pack.profile)
        New-Item -ItemType Directory -Path $profileDir -Force | Out-Null
        [VanillaAssetStore]::Ensure($profile.downloads.client.url,(Join-Path $profileDir ($pack.profile+'.jar')),$profile.downloads.client.sha1,$null)
        Atomic-Json (Join-Path $profileDir ($pack.profile+'.json')) $profile
        $shader=($entries | Where-Object {$_.path -like 'shaderpacks/*'} | Select-Object -First 1)
        $shaderName=[IO.Path]::GetFileName($shader.path)
        Atomic-Json (Child $root 'config/vanilla-managed-client.json') @{profile=$pack.profile;minecraft=$pack.minecraft;fabric=$pack.fabric;mandatoryShaders=$false;shaderPack=$shaderName}
        $options=Join-Path $root 'options.txt'
        if(!(Test-Path -LiteralPath $options)){[IO.File]::WriteAllText($options,"lang:es_ar`nrenderDistance:12`nsimulationDistance:6`nmaxFps:120`nguiScale:3`nfullscreen:false`n",$utf8)}
        $iris=Child $root 'config/iris.properties'
        if(!(Test-Path -LiteralPath $iris)){[IO.File]::WriteAllText($iris,"enableShaders=true`nshaderPack=$shaderName`n",$utf8)}
        $shaderOptions=Child $root ('shaderpacks/'+$shaderName+'.txt')
        if(!(Test-Path -LiteralPath $shaderOptions)){[IO.File]::WriteAllText($shaderOptions,"profile=MEDIUM`n",$utf8)}
    }
    Atomic-Json $statePath @{schema=1;release=$pack.release;minecraft=$pack.minecraft;fabric=$pack.fabric;files=$entries;origin=$PackUrl;defaultsRevision=$pack.defaultsRevision;defaultsHashes=$defaultsHashes}
    $committed=$true
    Write-Host ('VANILLA_STATUS|Pack '+$pack.release+': '+$kept+' archivos conservados; '+$changed+' instalados o reparados.')
} finally {
    if(!$committed){
        for($i=$operations.Count-1;$i -ge 0;$i--){$op=$operations[$i];if($op.old){[IO.File]::Copy($op.old,$op.target,$true)}elseif(Test-Path -LiteralPath $op.target){[IO.File]::Delete($op.target)}}
    }
    if($lock){$lock.Dispose()}
}
