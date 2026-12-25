$ErrorActionPreference='Stop'
if(!$env:JAVA_HOME -or !$env:ANDROID_HOME){ throw 'Set JAVA_HOME and ANDROID_HOME first.' }
$env:Path="$env:JAVA_HOME\bin;$env:ANDROID_HOME\build-tools\34.0.0;$env:Path"
$jar="$env:ANDROID_HOME\platforms\android-34\android.jar"
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force "$env:USERPROFILE\.android" | Out-Null
if(!(Test-Path "$env:USERPROFILE\.android\debug.keystore")){
    & keytool -genkeypair -keystore "$env:USERPROFILE\.android\debug.keystore" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -validity 10000 -dname "CN=Android Debug"
    if($LASTEXITCODE){throw 'Key generation failed'}
}
New-Item -ItemType Directory -Force classes,dex | Out-Null
function Invoke-BuildStep { & $args[0] @($args[1..($args.Length-1)])
if($LASTEXITCODE){throw $args[0]} }
Invoke-BuildStep javac -encoding UTF-8 -source 8 -target 8 '-g:none' -classpath "$jar;lib/*" -d classes Main.java Calc.java Store.java Daily.java Vault.java Recent.java FilePage.java FileIndex.java
Invoke-BuildStep jar cf code.jar -C classes .
Invoke-BuildStep d8.bat --release --min-api 30 --lib $jar --output dex code.jar lib/api.jar lib/shared.jar lib/provider.jar lib/aidl.jar
Invoke-BuildStep aapt2 compile --dir res -o resources.zip
Invoke-BuildStep aapt2 link resources.zip -I $jar --manifest AndroidManifest.xml -o base.apk
Invoke-BuildStep jar uf base.apk LICENSE-Shizuku -C dex classes.dex
Invoke-BuildStep zipalign -f 4 base.apk aligned.apk
Invoke-BuildStep apksigner.bat sign --ks "$env:USERPROFILE\.android\debug.keystore" --ks-pass pass:android --ks-key-alias androiddebugkey --out StorageLite.apk aligned.apk
Invoke-BuildStep apksigner.bat verify StorageLite.apk
Get-Item StorageLite.apk | Select-Object Length
