# The installation and JDK are operator-owned. Native Windows containment is not implemented in E01-A.
$ErrorActionPreference = 'Stop'
if ([string]::IsNullOrEmpty($env:JAVA_HOME) -or ![IO.Path]::IsPathFullyQualified($env:JAVA_HOME)) {
    [Console]::Error.WriteLine('Se necesita JAVA_HOME absoluto de confianza con JDK 25.'); exit 1
}
$java = Join-Path $env:JAVA_HOME 'bin/java.exe'
$homeDir = Split-Path -Parent $PSScriptRoot
$invoke = [Diagnostics.ProcessStartInfo]::new()
$invoke.FileName = $java
$invoke.UseShellExecute = $false
foreach ($key in 'CLASSPATH','JDK_JAVA_OPTIONS','JAVA_TOOL_OPTIONS','_JAVA_OPTIONS') {
    $invoke.Environment.Remove($key) | Out-Null
}
foreach ($value in @('--disable-@files','--enable-native-access=ALL-UNNAMED','-cp',(Join-Path $homeDir 'lib/*'),'org.bedrock2java.e01.app.Main') + $args) {
    $invoke.ArgumentList.Add([string]$value)
}
$child = [Diagnostics.Process]::Start($invoke)
$child.WaitForExit()
exit $child.ExitCode
