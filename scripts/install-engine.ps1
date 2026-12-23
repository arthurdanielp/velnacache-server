$ErrorActionPreference = 'Stop'
$revision = '6aabbfdc87c04c3fe383c391a2174f9d3f7b6b3c'
$source = Join-Path $PSScriptRoot "../target/engine-$revision"
if (!(Test-Path $source)) {
    git init -q $source
    git -C $source fetch --depth 1 https://github.com/arthurdanielp/velnacache.git $revision
    if ($LASTEXITCODE) { throw 'Fetch failed' }
    git -C $source checkout --detach FETCH_HEAD
}
if ((git -C $source rev-parse HEAD) -ne $revision -or (git -C $source status --porcelain)) {
    throw 'Unexpected engine revision or local modifications'
}
& "$PSScriptRoot/../mvnw.cmd" -B -ntp -f "$source/pom.xml" clean install
if ($LASTEXITCODE) { throw 'Engine build failed' }
