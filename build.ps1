param([switch]$SkipTests)
$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
$buildPath=$null
try {
    $target=[IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'target'))
    $buildPath=Join-Path $target ('thu-thanh-build-'+[Guid]::NewGuid().ToString('N'))
    $classes=Join-Path $buildPath 'classes'
    $testClasses=Join-Path $buildPath 'test-classes'
    $jarPath=Join-Path $buildPath 'ThuThanh.jar'
    New-Item -ItemType Directory -Path $classes,$testClasses,dist -Force | Out-Null
    $sources=@(Get-ChildItem src -Recurse -File -Filter *.java | ForEach-Object FullName)
    & javac --release 17 -encoding UTF-8 -d $classes @sources
    if($LASTEXITCODE -ne 0){throw 'Java compilation failed'}
    Copy-Item -LiteralPath src/resources -Destination $classes -Recurse
    & jar --create --file $jarPath --main-class main.Main -C $classes .
    if($LASTEXITCODE -ne 0){throw 'JAR packaging failed'}
    if(!$SkipTests) {
        $tests=@(Get-ChildItem tests -Recurse -File -Filter *.java)
        & javac --release 17 -encoding UTF-8 -cp $jarPath -d $testClasses @($tests.FullName)
        if($LASTEXITCODE -ne 0){throw 'Test compilation failed'}
        $classPath=$testClasses+[IO.Path]::PathSeparator+$jarPath
        foreach($test in $tests) {
            $text=Get-Content -LiteralPath $test.FullName -Raw
            if($text -match '(?m)^\s*package\s+([\w.]+)\s*;'){$class=$Matches[1]+'.'+$test.BaseName}else{throw "Missing test package: $($test.Name)"}
            & java -ea '-Djava.awt.headless=true' -cp $classPath $class
            if($LASTEXITCODE -ne 0){throw "Test failed: $class"}
        }
    }
    Copy-Item -LiteralPath $jarPath -Destination dist/ThuThanh.jar -Force
    Write-Host 'Built dist/ThuThanh.jar (Java 17 bytecode).'
} finally {
    try {
        if($null -ne $buildPath -and (Test-Path -LiteralPath $buildPath)) {
            $resolved=(Resolve-Path -LiteralPath $buildPath).ProviderPath
            if((Split-Path -Parent $resolved) -ne $target -or (Split-Path -Leaf $resolved) -notmatch '^thu-thanh-build-[0-9a-f]{32}$') {
                throw 'Invalid temporary build path'
            }
            Remove-Item -LiteralPath $resolved -Recurse -Force
        }
    } finally { Pop-Location }
}
