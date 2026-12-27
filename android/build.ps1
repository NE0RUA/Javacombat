param([string]$Sdk="$HOME\AppData\Local\Android\Sdk",[string]$JavaHome="C:\Java\jdk-21.0.2",[string]$KotlinHome="E:\ADK\plugins\Kotlin\kotlinc",[switch]$SkipWeb)
$ErrorActionPreference='Stop'
$build="$PSScriptRoot\build"
$src="$PSScriptRoot\app\src\main"
$env:JAVA_HOME=$JavaHome
$tools="$Sdk\build-tools\36.0.0"
$jar="$Sdk\platforms\android-37.0\android.jar"
if(!(Test-Path $jar)){throw 'Install SDK Platform 37.0'}
function Invoke-Compiler([string]$Exe,[string[]]$Params){
    & $Exe @Params
    if ($LASTEXITCODE){throw "Build step failed $Exe ($LASTEXITCODE)"}
}
New-Item -ItemType Directory -Force "$build\classes","$build\dex","$PSScriptRoot\keys","$PSScriptRoot\output"|Out-Null
if(!$SkipWeb){
    $node='node'
    if(!(Get-Command node -ErrorAction SilentlyContinue)){$node='C:\Program Files\Microsoft Visual Studio\2022\Community\MSBuild\Microsoft\VisualStudio\NodeJs\node.exe'}
    Invoke-Compiler $node @("$PSScriptRoot\native-assets.mjs")

}
[xml]$manifest=Get-Content "$src\AndroidManifest.xml" -Raw
$manifest.manifest.SetAttribute('package','cn.javacombat.adventure')
$manifest.Save("$build\AndroidManifest.xml")
Invoke-Compiler "$tools\aapt2.exe" @("compile","--dir","$src\res","-o","$build\res.zip")
Invoke-Compiler "$tools\aapt2.exe" @("link","-I",$jar,"--min-sdk-version","26","--target-sdk-version","36","--version-code","120","--version-name","1.2.0","--manifest","$build\AndroidManifest.xml","-A","$build\native","-o","$build\base.apk","$build\res.zip")
$deps="$build\deps"
$lib="$KotlinHome\lib"
New-Item -ItemType Directory -Force $deps|Out-Null
function Get-AndroidDependency([string]$Url,[string]$Expected) {
    $name=$Url.Split('/')[-1]
    $target=Join-Path $deps $name
    if(!(Test-Path $target)){
        $download=Join-Path "$HOME\Downloads" $name
        if(Test-Path $download){Copy-Item -LiteralPath $download -Destination $target}
        else{Invoke-WebRequest -Uri $Url -OutFile $target}
    }
    if((Get-FileHash $target).Hash -ne $Expected){throw "Artifact checksum mismatch: $name"}
    return $target
}
$runtime=Get-AndroidDependency 'https://dl.google.com/dl/android/maven2/androidx/compose/runtime/runtime-android/1.5.4/runtime-android-1.5.4.aar' 'A7DF39BCC1327FA5A7EA5DCA2976E11B87FEEA4CA89D1968CBBB6914F983CD4C'
$core=Get-AndroidDependency 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.1/kotlinx-coroutines-core-jvm-1.8.1.jar' 'F3D4F5DE1C391BBCC20F3B3435CCBAC013521E76B6902D7D59635EC15C1F797E'
$dispatcher=Get-AndroidDependency 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-android/1.8.1/kotlinx-coroutines-android-1.8.1.jar' 'A134DACF4E6578B29B32E97AA50548D09CB45E3CB3551CE77AC27E55E265D8F5'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$aar=[IO.Compression.ZipFile]::OpenRead($runtime)
try{[IO.Compression.ZipFileExtensions]::ExtractToFile($aar.GetEntry('classes.jar'),"$deps\runtime.jar",$true)}finally{$aar.Dispose()}
$stdlib=Get-AndroidDependency 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.2.21/kotlin-stdlib-2.2.21.jar' '6558A3D233DA56A20934B32159F9DB5F86ED5816EF098F78A2C223DC6ABB79DD'
$libs=@("$deps\runtime.jar",$stdlib,$core,$dispatcher)
$rhino=Join-Path $KotlinHome '..\..\lib\intellij.libraries.rhino.jar'
if(!(Test-Path $rhino)){$rhino='E:\ADK\lib\intellij.libraries.rhino.jar'}
if((Get-FileHash $rhino).Hash -ne '571E001F6240C6D48CA8C954EE8ECC3E0F796E5A6936110D44F104008E077763'){throw 'Check Rhino 1.7.15.1'}
$libs+=$rhino
$kt=(Get-ChildItem "$PSScriptRoot\app\src\native\java\cn\javacombat\adventure\*.kt").FullName
$compiler=@('-cp',"$lib\*",'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-classpath',"$jar;$($libs -join ';')","-Xplugin=$lib\compose-compiler-plugin.jar",'-language-version','2.2','-jvm-target','1.8','-d',"$build\app.jar")
Invoke-Compiler "$JavaHome\bin\java.exe" ($compiler + $kt)
if(!(& "$JavaHome\bin\jar.exe" tf "$build\app.jar"|Select-String 'cn/javacombat/adventure/MainActivity.class')){throw "Launcher missing"}
Invoke-Compiler "$JavaHome\bin\java.exe" (@('-cp',"$tools\lib\d8.jar",'com.android.tools.r8.D8','--min-api','26','--lib',$jar,'--output',"$build\dex.zip","$build\app.jar") + $libs)
$zip=[IO.Compression.ZipFile]::OpenRead("$build\dex.zip")
$apkZip=[IO.Compression.ZipFile]::Open("$build\base.apk",[IO.Compression.ZipArchiveMode]::Update)
try {
    foreach($entry in $zip.Entries){
        if($entry.FullName -match '^classes[0-9]*\.dex$|^META-INF/services/'){
            $inputStream=$entry.Open()
            $outputStream=$apkZip.CreateEntry($entry.FullName).Open()
            try{$inputStream.CopyTo($outputStream)} finally{$outputStream.Dispose();$inputStream.Dispose()}
        }
    }
    $resources=[IO.Compression.ZipFile]::OpenRead($rhino)
    try{
        foreach($e in $resources.Entries){
            if($e.FullName -like 'org/mozilla/javascript/resources/*.properties'){
                $ins=$e.Open();$outs=$apkZip.CreateEntry($e.FullName).Open()
                try{$ins.CopyTo($outs)}finally{$ins.Dispose();$outs.Dispose()}
            }
        }
    }finally{$resources.Dispose()}
    # D8 only emits dex files. Preserve the Android main dispatcher registration.
    $serviceJar=[IO.Compression.ZipFile]::OpenRead($dispatcher)
    try{
        foreach($entry in $serviceJar.Entries){
            if($entry.Name -and $entry.FullName.StartsWith("META-INF/services/") -and !$apkZip.GetEntry($entry.FullName)){
                $stream=$entry.Open()
                $target=$apkZip.CreateEntry($entry.FullName).Open()
                try{$stream.CopyTo($target)}finally{$stream.Dispose();$target.Dispose()}
            }
        }
    }finally{$serviceJar.Dispose()}
}finally{$zip.Dispose();$apkZip.Dispose()}
Invoke-Compiler "$tools\zipalign.exe" @("-P","16","-f","4","$build\base.apk","$build\aligned.apk")
$key="$PSScriptRoot\keys\debug.keystore"
if(!(Test-Path $key)){
    Invoke-Compiler "$JavaHome\bin\keytool.exe" @("-genkeypair","-alias","androiddebugkey","-keystore",$key,"-keyalg","RSA","-keysize","2048","-validity","10000","-storepass","android","-keypass","android","-dname","CN=Android Debug,O=Android,C=US")
}
$apk="$PSScriptRoot\output\JavaCombat-Android-1.2.0.apk"
Invoke-Compiler "$JavaHome\bin\java.exe" @("-jar","$tools\lib\apksigner.jar","sign","--ks",$key,"--ks-pass","pass:android","--v4-signing-enabled","false","--out",$apk,"$build\aligned.apk")
Invoke-Compiler "$JavaHome\bin\java.exe" @("-jar","$tools\lib\apksigner.jar","verify","--verbose",$apk)
Invoke-Compiler "$tools\zipalign.exe" @("-c","-P","16","4",$apk)
Get-FileHash $apk|Format-List