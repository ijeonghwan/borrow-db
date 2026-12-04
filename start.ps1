param([switch]$Build,[switch]$Test)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
if(Test-Path '.env.ps1'){. (Join-Path $PSScriptRoot '.env.ps1')}
$jdk=Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot '.tools') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
if($jdk){$env:JAVA_HOME=$jdk.FullName;$env:PATH=(Join-Path $jdk.FullName 'bin')+';'+$env:PATH}
$maven=Join-Path $PSScriptRoot '.tools\apache-maven-3.9.11\bin\mvn.cmd'
if(-not (Test-Path -LiteralPath $maven)){throw 'Project runtime missing. Install Java 17+ and Maven, then run mvn test package exec:java.'}
if($Test){& $maven '-Dmaven.repo.local=.tools/repository' test;exit $LASTEXITCODE}
if($Build -or -not (Test-Path 'target\classes\kr\campus\Main.class')){
 & $maven '-Dmaven.repo.local=.tools/repository' package dependency:copy-dependencies '-DincludeScope=runtime'
 if($LASTEXITCODE -ne 0){throw 'Build failed.'}
}
Write-Host 'Open http://localhost:8080/app/catalog (Ctrl+C to stop)'
& (Join-Path $env:JAVA_HOME 'bin\java.exe') '-Dfile.encoding=UTF-8' '-cp' 'target/classes;target/dependency/*' 'kr.campus.Main'
