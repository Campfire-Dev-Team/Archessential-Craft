$ErrorActionPreference = 'Stop'
$localJdk = Join-Path $PSScriptRoot '.toolchains\jdk-17.0.21+9'
$jdk = if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $env:JAVA_HOME
} elseif (Test-Path -LiteralPath (Join-Path $localJdk 'bin\java.exe')) {
    $localJdk
} else {
    throw 'Install JDK 17 and set JAVA_HOME, or configure the project-local .toolchains JDK.'
}
$javaVersion = & (Join-Path $jdk 'bin\java.exe') -version 2>&1 | Out-String
if ($javaVersion -notmatch 'version "17[.\"]') {
    throw "JDK 17 is required. Selected JAVA_HOME: $jdk"
}
$env:JAVA_HOME = $jdk
if (-not $env:GRADLE_USER_HOME) {
    $env:GRADLE_USER_HOME = Join-Path $PSScriptRoot '.gradle-home'
}
$env:PATH = "$(Join-Path $jdk 'bin');$env:PATH"
& (Join-Path $PSScriptRoot 'gradlew.bat') @args
exit $LASTEXITCODE
