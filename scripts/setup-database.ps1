# Creates the MySQL database and user named in .env. Asks for the MySQL root password.
# Run from anywhere: powershell -ExecutionPolicy Bypass -File scripts\setup-database.ps1
param([string]$EnvFile = "$PSScriptRoot\..\.env")

$ErrorActionPreference = 'Stop'

$settings = @{}
foreach ($line in Get-Content $EnvFile) {
    if ($line -match '^\s*([A-Z_]+)=(.*)$') { $settings[$Matches[1]] = $Matches[2].Trim() }
}
if ($settings.DB_URL -notmatch '^jdbc:mysql://([\w.-]+):(\d+)/(\w+)') { throw 'DB_URL in .env is not valid.' }
$server = @("--host=$($Matches[1])", "--port=$($Matches[2])", '--protocol=TCP')
$database = $Matches[3]
$user = $settings.DB_USERNAME
$password = $settings.DB_PASSWORD
if ($user -notmatch '^\w+$') { throw 'DB_USERNAME may contain only letters, digits and _.' }
if (-not $password -or $password -eq 'change-me' -or $password -match "['\\]") {
    throw "Set DB_PASSWORD in .env. It must not contain ' or \."
}

$sql = @"
CREATE DATABASE IF NOT EXISTS $database CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS '$user'@'localhost' IDENTIFIED BY '$password';
GRANT ALL PRIVILEGES ON $database.* TO '$user'@'localhost';
"@
# With MYSQL_PWD set, mysql does not need to ask.
# The outer @() keeps a single option an array; a plain string would be split into letters.
$ask = @(if (-not $env:MYSQL_PWD) { '--password' })
$sql | mysql @server --user=root @ask
if ($LASTEXITCODE -ne 0) { throw 'MySQL refused the setup. See the message above.' }

$previous = $env:MYSQL_PWD
try {
    $env:MYSQL_PWD = $password
    mysql @server --user=$user --execute='SELECT 1' $database | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "The user '$user' already existed with another password. Put that password in .env."
    }
} finally {
    $env:MYSQL_PWD = $previous
}
Write-Host "Database '$database' is ready for user '$user'."
