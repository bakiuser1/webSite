# start-all.ps1 - Start every service of the website, each one in its own window.
#
# Usage (run it yourself in a PowerShell window):
#   powershell -ExecutionPolicy Bypass -File D:\workBuddyCache\webSite\scripts\start-all.ps1
#
# Services started this way are independent of any editor / AI session: they keep
# running until you close their windows. Services that are already running are skipped.
# The jars must exist; after changing backend code run this first:
#   cd D:\workBuddyCache\webSite\backend ; mvn clean install -DskipTests
# (stop the running java services before "clean", otherwise Windows file locks fail)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = 'D:\App\java\java25'

function Test-Port([int]$Port) {
    return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

# --- Middleware: MySQL (3307) / Redis (6379) / Elasticsearch (9200) run as Docker containers inside WSL ---
if (-not (Test-Port 3307) -or -not (Test-Port 6379) -or -not (Test-Port 9200)) {
    Write-Host '[middleware] docker compose up in WSL ...'
    wsl -d Ubuntu-24.04 -- docker compose -f ~/infra/middleware/docker-compose.yml up -d
    Start-Sleep -Seconds 15
}

# --- Services: name, port to check, command to run in the new window ---
$env:MINIO_ROOT_USER = 'minioadmin'
$env:MINIO_ROOT_PASSWORD = 'minioadmin'

$services = @(
    @{ Name = 'MinIO';    Port = 9000; Cmd = "& 'D:\Applications\minio\minio.exe' server 'D:\minio-data' --console-address ':9001'" },
    @{ Name = 'auth';     Port = 8081; Cmd = "java -jar $root\backend\auth\target\website-auth-1.0.0.jar" },
    @{ Name = 'gateway';  Port = 8080; Cmd = "java -jar $root\backend\gateway\target\website-gateway-1.0.0.jar" },
    @{ Name = 'file';     Port = 8082; Cmd = "java -jar $root\backend\file\target\website-file-1.0.0.jar" },
    @{ Name = 'ai';       Port = 8083; Cmd = "java -jar $root\backend\ai\target\website-ai-1.0.0.jar" },
    @{ Name = 'frontend'; Port = 5173; Cmd = "cd '$root\frontend'; npm run dev" }
)

foreach ($s in $services) {
    if (Test-Port $s.Port) {
        Write-Host "[skip]   $($s.Name)  (port $($s.Port) already in use)"
        continue
    }
    $inner = "`$host.UI.RawUI.WindowTitle = '$($s.Name)'; $($s.Cmd)"
    Start-Process -FilePath 'powershell.exe' -WorkingDirectory $root `
        -ArgumentList '-NoExit', '-Command', "`"$inner`""
    Write-Host "[start]  $($s.Name)  -> port $($s.Port)"
}

Write-Host ''
Write-Host 'Java services need about 20-30 seconds to boot. Then open: http://localhost:5173'
Write-Host 'To stop everything: close the service windows (or run scripts\stop-all.ps1).'
