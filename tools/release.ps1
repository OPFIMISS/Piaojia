$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$env:JAVA_HOME=$env:JAVA_HOME.TrimEnd('\')
$buildTools=Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
$keys=Join-Path $HOME '.android\piaojia-signing'
New-Item -ItemType Directory -Path $keys -Force|Out-Null
$keyfile=Join-Path $keys 'piaojia.jks'
$secret=Join-Path $keys 'pass.dpapi'
if(!(Test-Path -LiteralPath $keyfile)){
  $salt=New-Object byte[] 32
  [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($salt)
  $env:PJ_PASS=[Convert]::ToBase64String($salt)
  ConvertTo-SecureString -String $env:PJ_PASS -AsPlainText -Force | ConvertFrom-SecureString | Set-Content $secret
  & keytool.exe -genkeypair -alias piaojia -keystore $keyfile -storepass:env PJ_PASS -keypass:env PJ_PASS -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Piaojia, O=Piaojia'
  if($LASTEXITCODE -ne 0){throw 'Signing key failed'}
}else{
  $secure=Get-Content $secret -Raw | ForEach-Object { ConvertTo-SecureString $_.Trim() }
  $env:PJ_PASS=[Net.NetworkCredential]::new('',$secure).Password
}
try{
 New-Item -ItemType Directory -Force '交付' | Out-Null
 $apk=(Get-ChildItem 'app\build\outputs\apk\release\*unsigned.apk' | Select-Object -First 1).FullName
 if(!$apk){throw 'Build the release variant first'}
 $metadata=Get-Content -LiteralPath (Join-Path (Split-Path $apk -Parent) 'output-metadata.json') -Raw | ConvertFrom-Json
 $version=$metadata.elements[0].versionName
 if($version -notmatch '^\d+\.\d+\.\d+$'){throw 'Invalid release version'}
 $out=Join-Path $PWD "交付\票夹-$version.apk"
 & "$buildTools\apksigner.bat" sign --v4-signing-enabled false --ks $keyfile --ks-key-alias piaojia --ks-pass env:PJ_PASS --out $out $apk
 if($LASTEXITCODE -ne 0){throw 'Signing failed'}
 & "$buildTools\apksigner.bat" verify --verbose $out
 if($LASTEXITCODE -ne 0){throw 'Signature verification failed'}
 Get-Item $out | Select-Object FullName,Length
}finally{Remove-Item Env:\PJ_PASS -ErrorAction SilentlyContinue}
