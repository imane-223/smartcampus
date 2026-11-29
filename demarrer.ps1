param(
    [ValidateSet('backend', 'frontend')]
    [string]$Service = 'backend',
    [switch]$CourrielsLocaux
)

$ErrorActionPreference = 'Stop'
Push-Location -LiteralPath $PSScriptRoot

try {
    if ($Service -eq 'frontend') {
        Set-Location -LiteralPath (Join-Path $PSScriptRoot 'frontend')
        if (-not (Test-Path -LiteralPath 'node_modules\vite\package.json')) {
            npm.cmd ci
            if ($LASTEXITCODE -ne 0) { throw 'Installation du frontend impossible.' }
        }
        npm.cmd run dev
        exit $LASTEXITCODE
    }

    $conteneur = docker container ls --all --filter 'name=^/smartcampus-db$' --format '{{.Names}}'
    if ($LASTEXITCODE -ne 0) { throw 'Ouvre Docker Desktop et attends que Docker soit prêt.' }

    $env:DB_NAME = 'smartcampus_demo'
    if (-not $env:DB_PORT) { $env:DB_PORT = '5433' }
    if ($conteneur -eq 'smartcampus-db') {
        $running = docker container inspect --format '{{.State.Running}}' $conteneur
        if ($LASTEXITCODE -ne 0) { throw "L'état du conteneur est inaccessible." }
        if ($running -ne 'true') {
            docker start $conteneur | Out-Null
            if ($LASTEXITCODE -ne 0) { throw 'Démarrage de PostgreSQL impossible.' }
        }
    }
    else {
        docker compose up -d --wait postgres
        if ($LASTEXITCODE -ne 0) { throw 'Impossible de démarrer PostgreSQL avec Docker Compose.' }
        $conteneur = 'smartcampus-postgres'
    }

    $ports = docker port $conteneur 5432/tcp
    if ($LASTEXITCODE -ne 0 -or -not ($ports | Where-Object { $_ -match ":$($env:DB_PORT)$" })) {
        throw "Le port interne 5432 du conteneur doit être publié sur le port $($env:DB_PORT) du poste."
    }

    $configuration = docker container inspect --format '{{range .Config.Env}}{{println .}}{{end}}' $conteneur
    if ($LASTEXITCODE -ne 0) { throw 'La configuration du conteneur PostgreSQL est inaccessible.' }
    $identifiants = @{}
    foreach ($ligne in $configuration) {
        $cle, $valeur = $ligne -split '=', 2
        if ($cle -eq 'POSTGRES_USER' -or $cle -eq 'POSTGRES_PASSWORD') {
            $identifiants[$cle] = $valeur
        }
    }

    $env:DB_HOST = '127.0.0.1'
    $env:DB_USER = if ($identifiants['POSTGRES_USER']) { $identifiants['POSTGRES_USER'] } else { 'postgres' }
    if (-not $env:DB_PASSWORD) { $env:DB_PASSWORD = $identifiants['POSTGRES_PASSWORD'] }
    if (-not $env:DB_PASSWORD) { throw 'Renseigne DB_PASSWORD dans le terminal, puis relance la commande.' }

    for ($tentative = 0; $tentative -lt 30; $tentative++) {
        docker exec $conteneur pg_isready -q -h 127.0.0.1 -U $env:DB_USER -d postgres
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Seconds 1
    }
    if ($tentative -eq 30) { throw 'PostgreSQL ne répond pas.' }

    $base = docker exec $conteneur psql -U $env:DB_USER -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname = 'smartcampus_demo'"
    if ($LASTEXITCODE -ne 0) { throw 'Impossible de vérifier la base de démonstration.' }
    if ("$base".Trim() -ne '1') {
        docker exec $conteneur createdb -U $env:DB_USER smartcampus_demo
        if ($LASTEXITCODE -ne 0) { throw 'Impossible de créer la base de démonstration.' }
    }

    if ($CourrielsLocaux) {
        docker compose --profile courriels up -d mailpit
        if ($LASTEXITCODE -ne 0) { throw 'Impossible de démarrer la boîte de courriels Mailpit.' }
        $env:SMARTCAMPUS_COURRIEL_ENABLED = 'true'
        $env:SMTP_FROM = 'smartcampus@example.test'
        $env:SMTP_HOST = '127.0.0.1'
        $env:SMTP_PORT = '1025'
        $env:SMTP_AUTH = 'false'
        $env:SMTP_TLS = 'false'
        Remove-Item Env:SMTP_USER, Env:SMTP_PASSWORD -ErrorAction SilentlyContinue
        Write-Host 'Boîte de courriels de démonstration : http://localhost:8025'
    }

    if (-not $env:SMARTCAMPUS_DEMO_DATA_ENABLED) { $env:SMARTCAMPUS_DEMO_DATA_ENABLED = 'true' }
    $env:SERVER_ADDRESS = '127.0.0.1'
    if (-not $env:SERVER_PORT) { $env:SERVER_PORT = '8081' }
    $env:DEBUG = 'false'

    $javaLocal = Join-Path $PSScriptRoot 'target\local-tools\java17-campus'
    if (Test-Path -LiteralPath (Join-Path $javaLocal 'bin\java.exe')) {
        $env:JAVA_HOME = $javaLocal
    }

    & .\mvnw.cmd -B '-Dsmartcampus.build.dir=target/demo' spring-boot:run
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
