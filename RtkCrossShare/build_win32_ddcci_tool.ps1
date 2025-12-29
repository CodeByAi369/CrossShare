Write-Host "Compile ddcci test tool..."
$output = "ddcci.exe"

$win32Sources = @(
    "main.cpp",
    "testStringPattern.hpp",
    "utils/displayUtils.cpp",
    "utils/strUtils.cpp",
    "utils/utils.cpp",
    "utils/crossShareVcpCtrl.cpp"
)

$includePaths = @(
    "-Iutils"
)

$compiler = "g++"
$arguments = @("-o", $output) + $win32Sources + $includePaths + "-lDxva2" + "-static" + "-static-libgcc" + "-static-libstdc++"

cd "ddccitest"
& $compiler $arguments

if ($LASTEXITCODE -eq 0) {
    Write-Host "build ddcci.exe succ!"
} else {
    Write-Host "build ddcci.exe fail!"
}

cd ..
Write-Host "ddcci tool Compile Done"
