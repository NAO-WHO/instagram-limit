# Build with JDK 17, Android SDK platform 35 and Build Tools 35.0.0.
param([Parameter(Mandatory=$true)][string]$Jdk,[Parameter(Mandatory=$true)][string]$Platform,[Parameter(Mandatory=$true)][string]$Tools,[Parameter(Mandatory=$true)][string]$Key,[string]$Output)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
function Run([string]$Exe,[string[]]$Params){ & $Exe @Params; if($LASTEXITCODE -ne 0){throw "Tool failed: $Exe ($LASTEXITCODE)"} }
if(!(Test-Path $Key)){throw 'Supply a keystore containing alias igquota and set IGQUOTA_STOREPASS.'}
if(!$env:IGQUOTA_STOREPASS){throw 'Set IGQUOTA_STOREPASS in the build environment.'}
$build=Join-Path $PSScriptRoot ('build/'+[Guid]::NewGuid().ToString('N'))
$jar=Join-Path $Platform android.jar
New-Item -ItemType Directory -Force $build | Out-Null
foreach($part in 'helper','root'){
    $dir=Join-Path $build $part
    New-Item -ItemType Directory -Force "$dir/classes","$dir/dex" | Out-Null
    $src=@(Get-ChildItem "src/$part","src/shared" -Recurse -Filter '*.java' | ForEach-Object FullName)
    Run "$Jdk/bin/javac.exe" (@('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',("$Tools/core-lambda-stubs.jar;"+$jar),'-d',"$dir/classes")+$src)
    Run "$Jdk/bin/jar.exe" @('cf',"$dir/classes.jar",'-C',"$dir/classes",'.')
    Run "$Jdk/bin/java.exe" @('-cp',"$Tools/lib/d8.jar",'com.android.tools.r8.D8','--min-api','34','--lib',$jar,'--output',"$dir/dex","$dir/classes.jar")
}
Run "$Jdk/bin/jar.exe" @('cMf','module/engine.jar','-C',"$build/root/dex",'classes.dex')
Run "$Tools/aapt2.exe" @('compile','--dir','src/helper/res','-o',"$build/res.zip")
Run "$Tools/aapt2.exe" @('link','-I',$jar,'--manifest','src/helper/AndroidManifest.xml','-o',"$build/helper.apk","$build/res.zip")
Run "$Jdk/bin/jar.exe" @('uf',"$build/helper.apk",'-C',"$build/helper/dex",'classes.dex')
Run "$Tools/zipalign.exe" @('-f','4',"$build/helper.apk","$build/aligned.apk")
Run "$Jdk/bin/java.exe" @('-jar',"$Tools/lib/apksigner.jar",'sign','--v4-signing-enabled','false','--ks',$Key,'--ks-key-alias','igquota','--ks-pass','env:IGQUOTA_STOREPASS','--out','module/observer.apk',"$build/aligned.apk")
Run "$Jdk/bin/java.exe" @('-jar',"$Tools/lib/apksigner.jar",'verify','--verbose','module/observer.apk')
if(Test-Path 'module/observer.apk.idsig'){Remove-Item -LiteralPath 'module/observer.apk.idsig'}
if($Output){
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $tmp=$Output+'.tmp'
    if(Test-Path $tmp){Remove-Item -LiteralPath $tmp}
    [System.IO.Compression.ZipFile]::CreateFromDirectory((Resolve-Path module).Path,$tmp)
    Move-Item -LiteralPath $tmp -Destination $Output -Force
}

