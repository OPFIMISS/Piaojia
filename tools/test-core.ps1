$ErrorActionPreference='Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$cache=Join-Path $HOME '.gradle\caches\modules-2\files-2.1'
$items=@('app\build\intermediates\javac\debug\compileDebugJavaWithJavac\classes','app\build\intermediates\javac\debugUnitTest\compileDebugUnitTestJavaWithJavac\classes')
foreach($file in @('org.json\json\20240303','junit\junit\4.13.2','org.hamcrest\hamcrest-core\1.3')){
 $items+=(Get-ChildItem -LiteralPath (Join-Path $cache $file) -Recurse -Filter '*.jar' | Select-Object -First 1).FullName
}
$items+=Join-Path $env:ANDROID_HOME 'platforms\android-36\android.jar'
& java '-Dfile.encoding=UTF-8' -cp ($items -join ';') org.junit.runner.JUnitCore cn.piaojia.book.TradeTest cn.piaojia.book.ReceiptTest
if($LASTEXITCODE -ne 0){throw 'Core tests failed'}

