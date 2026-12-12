$toolsDirectory = 'D:\CodexTools'
$jdkDirectory = Get-ChildItem -LiteralPath $toolsDirectory -Directory -Filter 'jdk*' | Select-Object -First 1
if (-not $jdkDirectory) { throw 'Java SDK is not installed in D:\CodexTools yet.' }
$env:JAVA_HOME = $jdkDirectory.FullName
$env:ANDROID_HOME = "$toolsDirectory\android-sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:ANDROID_AVD_HOME = "$toolsDirectory\avd"
$env:PUB_CACHE = "$toolsDirectory\pub-cache"
$env:GRADLE_USER_HOME = "$toolsDirectory\gradle-cache"
$env:ANDROID_ADB_SERVER_PORT = '15037'
$env:ADB_SERVER_SOCKET = 'tcp:127.0.0.1:15037'
if ($env:JAVA_TOOL_OPTIONS -notmatch 'java.net.preferIPv4Stack') {
  $env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -Djava.net.preferIPv4Stack=true".Trim()
}
$env:PATH = "$toolsDirectory\flutter\bin;$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\emulator;$env:PATH"
