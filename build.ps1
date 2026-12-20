param([string]$Sdk=$env:ANDROID_HOME,[string]$JavaHome=$env:JAVA_HOME,[string]$XposedJar)
$ErrorActionPreference='Stop'
if(!$Sdk){throw "Set ANDROID_HOME"}
if(!$JavaHome){throw "Specify -JavaHome pointing to JDK 17+"}
if(!$XposedJar){$XposedJar=(Get-ChildItem "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1\de.robv.android.xposed\api\82" -Filter api-82.jar -Recurse | Select-Object -First 1).FullName}
if(!(Test-Path $XposedJar)){throw "Supply Xposed API 82 JAR using -XposedJar"}
$env:JAVA_HOME=$JavaHome
$env:Path="$JavaHome\bin;$env:Path"
$root=$PSScriptRoot
$bt="$Sdk\build-tools\36.1.0";$jar="$Sdk\platforms\android-34\android.jar"
$build="$root\build"; New-Item -Force -ItemType Directory "$build\classes","$build\dex" | Out-Null
function Invoke-BuildStep([string]$exe,[string[]]$params){& $exe @params;if($LASTEXITCODE -ne 0){throw "Failed: $exe"}}
Invoke-BuildStep "$bt\aapt2.exe" @("compile","--dir","$root\res","-o","$build\resources.zip")
Invoke-BuildStep "$bt\aapt2.exe" @("link","-I",$jar,"--manifest","$root\AndroidManifest.xml","-A","$root\assets","-o","$build\base.apk","$build\resources.zip")
$src=@(Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object FullName)
Invoke-BuildStep "$JavaHome\bin\javac.exe" (@("-encoding","UTF-8","-source","8","-target","8","-classpath","$jar;$XposedJar","-d","$build\classes")+$src)
Invoke-BuildStep "$JavaHome\bin\jar.exe" @("cf","$build\classes.jar","-C","$build\classes",".")
Invoke-BuildStep "$bt\d8.bat" @("--min-api","26","--lib",$jar,"--classpath",$XposedJar,"--output","$build\dex","$build\classes.jar")
Copy-Item "$build\base.apk" "$build\unsigned.apk" -Force
Push-Location "$build\dex"; try {Invoke-BuildStep "$JavaHome\bin\jar.exe" @("uf","$build\unsigned.apk","classes.dex")}finally{Pop-Location}
Invoke-BuildStep "$bt\zipalign.exe" @("-f","4","$build\unsigned.apk","$build\aligned.apk")
if(!(Test-Path "$build\debug.keystore")){Invoke-BuildStep "$JavaHome\bin\keytool.exe" @("-genkeypair","-keystore","$build\debug.keystore","-storepass","android","-keypass","android","-alias","screenqr","-dname","CN=ScreenQR Development","-keyalg","RSA","-keysize","2048","-validity","10000")}
Invoke-BuildStep "$bt\apksigner.bat" @("sign","--ks","$build\debug.keystore","--ks-pass","pass:android","--key-pass","pass:android","--out","$build\ScreenQR-0.5.0.apk","$build\aligned.apk")
Invoke-BuildStep "$bt\apksigner.bat" @("verify","--verbose","$build\ScreenQR-0.5.0.apk")
