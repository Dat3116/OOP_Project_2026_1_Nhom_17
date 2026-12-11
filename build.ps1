param([switch]$SkipTests)

$ErrorActionPreference = 'Stop'
$jdkBin = if ($env:JAVA_HOME) {
    Join-Path $env:JAVA_HOME 'bin'
} else {
    $compiler = Get-Command javac.exe -CommandType Application -ErrorAction SilentlyContinue
    if (!$compiler) { throw 'Add a JDK to PATH or set JAVA_HOME to its installation directory.' }
    Split-Path -Parent $compiler.Source
}
$javac = Join-Path $jdkBin 'javac.exe'
$java = Join-Path $jdkBin 'java.exe'
$jar = Join-Path $jdkBin 'jar.exe'
foreach ($tool in $javac, $java, $jar) {
    if (!(Test-Path -LiteralPath $tool -PathType Leaf)) { throw "JDK tool missing at $tool" }
}
$version = & $javac -version
if ($LASTEXITCODE -ne 0 -or $version -notmatch '^javac\s+(\d+)' -or [int]$Matches[1] -lt 17) {
    throw "A JDK version 17 or higher is required. Found $version"
}

$root = Join-Path $PSScriptRoot 'target'
$work = Join-Path $root ('thu-thanh-build-' + [Guid]::NewGuid().ToString('N'))
$classes = Join-Path $work 'classes'
$testClasses = Join-Path $work 'tests'
$package = Join-Path $work 'ThuThanh.jar'

Push-Location -LiteralPath $PSScriptRoot
try {
    New-Item -ItemType Directory -Path $classes, $testClasses, dist -Force | Out-Null
    $sources = @(Get-ChildItem -LiteralPath src -Recurse -File -Filter '*.java' | Resolve-Path -Relative)
    & $javac --release 17 -encoding UTF-8 -d $classes @sources
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
    Copy-Item -LiteralPath 'src/resources' -Destination $classes -Recurse
    & $jar --create --file $package --main-class main.Main -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'JAR creation failed.' }

    if (!$SkipTests) {
        $tests = @(Get-ChildItem -LiteralPath tests -Recurse -File -Filter '*.java')
        & $javac --release 17 -encoding UTF-8 -cp $package -d $testClasses @($tests.FullName)
        if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
        $classPath = $testClasses + [IO.Path]::PathSeparator + $package
        foreach ($test in $tests | Where-Object Name -Like '*Check.java') {
            $definition = Get-Content -LiteralPath $test.FullName -Raw
            $class = if ($definition -match '(?m)^\s*package\s+([\w.]+)\s*;') {
                $Matches[1] + '.' + $test.BaseName
            } else { $test.BaseName }
            & $java -ea '-Djava.awt.headless=true' -cp $classPath $class
            if ($LASTEXITCODE -ne 0) { throw "Test failed for $class" }
        }
    }
    Copy-Item -LiteralPath $package -Destination 'dist/ThuThanh.jar' -Force
    Write-Host 'Built dist/ThuThanh.jar (Java 17 bytecode).'
} finally {
    try {
        if (Test-Path -LiteralPath $work) {
            $resolved = (Resolve-Path -LiteralPath $work).ProviderPath
            if ((Split-Path -Parent $resolved) -ne $root -or
                (Split-Path -Leaf $resolved) -notmatch '^thu-thanh-build-[0-9a-f]{32}$') {
                throw "Unexpected build directory $resolved"
            }
            Remove-Item -LiteralPath $resolved -Recurse -Force
        }
    } finally {
        Pop-Location
    }
}
