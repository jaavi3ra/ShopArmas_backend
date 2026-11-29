param([switch]$AllowMavenDownloads, [switch]$CheckoutE2E)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$javaHome = 'C:\Program Files\Java\jdk-21'
$maven = Join-Path $env:USERPROFILE '.m2\wrapper\dists\apache-maven-3.9.16\0daed3be3ebd1c706f0e69e8b07c6b73f5cc4ea3dfce72a8d0ec2e849ca2ddb0'
$java = Join-Path $javaHome 'bin\java.exe'
$launcher = Get-ChildItem (Join-Path $maven 'boot') -Filter 'plexus-classworlds-*.jar' | Select-Object -First 1
if (!(Test-Path $java) -or !$launcher) { throw 'Se requiere JDK 21 y Maven 3.9.16 en las rutas verificadas.' }
if (Get-ChildItem (Join-Path $root '.mvn') -File | Where-Object Name -In 'jvm.config','maven.config','extensions.xml') {
    throw 'La ejecución aislada requiere que .mvn no inyecte argumentos o extensiones.'
}

function DockerLocal {
    & docker --context desktop-linux @args
    if ($LASTEXITCODE -ne 0) { throw 'Falló una operación del motor Docker local.' }
}

if ($env:DOCKER_HOST -or ((& docker context show) -ne 'desktop-linux') -or
    ((& docker context inspect desktop-linux --format '{{.Endpoints.docker.Host}}') -ne 'npipe:////./pipe/dockerDesktopLinuxEngine')) {
    throw 'Se requiere el contexto desktop-linux local y sin DOCKER_HOST heredado.'
}
if ((DockerLocal info --format '{{.OSType}}|{{.OperatingSystem}}') -ne 'linux|Docker Desktop') {
    throw 'Se requiere el motor Linux local de Docker Desktop.'
}
$image = DockerLocal image inspect docker.io/library/postgres@sha256:2006493727bd5277eece187319af1ef82b4cf82cf4fc1ed00da0775b646ac2a4 --format '{{.Id}}'
$run = [guid]::NewGuid().ToString('N')
$name = "shoparmas-pg-it-$run"
$db = "shoparmas_it_$run"
$user = "shoparmas_it_$($run.Substring(0,16))"
$password = [guid]::NewGuid().ToString('N')
$id = $null

function InspectOwned {
    $container = DockerLocal container inspect $id | ConvertFrom-Json
    if ($container.Id -cne $id -or $container.Name -cne "/$name" -or
        $container.Config.Labels.'com.shoparmas.postgres-it' -cne $run -or $container.Image -cne $image) {
        throw 'La identidad del contenedor no corresponde a esta ejecución.'
    }
    $container
}

function InvokeIsolatedMaven([string[]]$goals, [hashtable]$connection) {
    $start = [System.Diagnostics.ProcessStartInfo]::new($java)
    $start.UseShellExecute = $false
    $start.WorkingDirectory = $root
    $start.Environment.Clear()
    foreach ($key in 'SystemRoot','WINDIR','USERPROFILE','TEMP','TMP','LOCALAPPDATA','APPDATA','ComSpec') {
        $value = [Environment]::GetEnvironmentVariable($key)
        if ($value) { $start.Environment[$key] = $value }
    }
    $start.Environment['PATH'] = "$javaHome\bin;$env:SystemRoot\System32"
    $start.Environment['JAVA_HOME'] = $javaHome
    foreach ($key in $connection.Keys) { $start.Environment[$key] = $connection[$key] }
    foreach ($argument in @("-Dmaven.home=$maven", "-Dclassworlds.conf=$maven\bin\m2.conf",
        "-Dmaven.multiModuleProjectDirectory=$root", '-classpath', $launcher.FullName,
        'org.codehaus.plexus.classworlds.launcher.Launcher') + $goals) {
        $start.ArgumentList.Add($argument)
    }
    $process = [System.Diagnostics.Process]::Start($start)
    try {
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { throw "Maven terminó con código $($process.ExitCode)." }
    } finally { $process.Dispose() }
}

try {
    $saved = @{}
    $variables = @{POSTGRES_DB=$db; POSTGRES_USER=$user; POSTGRES_PASSWORD=$password}
    try {
        foreach ($key in $variables.Keys) {
            $saved[$key] = [Environment]::GetEnvironmentVariable($key)
            [Environment]::SetEnvironmentVariable($key, $variables[$key])
        }
        $id = DockerLocal create --pull never --name $name --label "com.shoparmas.postgres-it=$run" `
            --network bridge --publish '127.0.0.1::5432/tcp' --tmpfs '/var/lib/postgresql/data:rw' `
            --health-cmd 'pg_isready -q -h 127.0.0.1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' `
            --health-interval 1s --health-timeout 3s --health-retries 60 `
            --env POSTGRES_DB --env POSTGRES_USER --env POSTGRES_PASSWORD $image
    } finally {
        foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key, $saved[$key]) }
    }
    if ($id -cnotmatch '^[0-9a-f]{64}$') { throw 'Docker no devolvió un ID de contenedor verificable.' }
    $null = InspectOwned
    DockerLocal start $id | Out-Null
    $deadline = [DateTime]::UtcNow.AddSeconds(75)
    do {
        $container = InspectOwned
        if (!$container.State.Running -or $container.State.Health.Status -eq 'unhealthy') {
            throw 'PostgreSQL no está saludable.'
        }
        if ($container.State.Health.Status -eq 'healthy') { break }
        Start-Sleep -Seconds 1
    } while ([DateTime]::UtcNow -lt $deadline)
    if ($container.State.Health.Status -ne 'healthy') { throw 'Tiempo de espera de PostgreSQL agotado.' }

    $ports = @($container.NetworkSettings.Ports.PSObject.Properties)
    $binding = @($container.NetworkSettings.Ports.'5432/tcp')
    $networks = @($container.NetworkSettings.Networks.PSObject.Properties.Name)
    if ($ports.Count -ne 1 -or $binding.Count -ne 1 -or $binding[0].HostIp -cne '127.0.0.1' -or
        $binding[0].HostPort -notmatch '^\d{1,5}$' -or [int]$binding[0].HostPort -in 0,5432 -or
        @($container.Mounts | Where-Object Type -ne 'tmpfs').Count -ne 0 -or
        !$container.HostConfig.Tmpfs.'/var/lib/postgresql/data' -or
        $networks.Count -ne 1 -or $networks[0] -cne 'bridge' -or
        @($variables.Keys | Where-Object { $container.Config.Env -cnotcontains "$_=$($variables[$_])" }).Count) {
        throw 'No se pudo verificar el aislamiento y la configuración de PostgreSQL.'
    }

    $tables = DockerLocal exec $id psql -X -A -t -U $user -d $db -v ON_ERROR_STOP=1 -c `
        "select count(*) from pg_catalog.pg_tables where schemaname = 'public'"
    if ("$tables".Trim() -ne '0') { throw 'La base temporal debe estar vacía antes de iniciar Flyway.' }
    $port = $binding[0].HostPort
    Write-Host "PostgreSQL 17.7 saludable en loopback:$port para $name."
    InvokeIsolatedMaven @('-o','-v') @{}
    $connection = @{
        SHOPARMAS_IT_RUN = $run
        SHOPARMAS_IT_CONTAINER = $id
        SHOPARMAS_IT_PORT = $port
        SHOPARMAS_IT_USER = $user
        SHOPARMAS_IT_PASSWORD = $password
        SHOPARMAS_IT_JWT = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    }
    $goals = @('-B','-ntp','-Ppostgres-it','clean','verify')
    if (!$AllowMavenDownloads) { $goals = @('-o') + $goals }
    InvokeIsolatedMaven $goals $connection
    if ($CheckoutE2E) {
        $node = (Get-Command node.exe -CommandType Application | Select-Object -First 1).Source
        $inicio = [System.Diagnostics.ProcessStartInfo]::new($node)
        $inicio.UseShellExecute = $false
        $inicio.WorkingDirectory = $root
        $inicio.Environment.Clear()
        foreach ($key in 'SystemRoot','WINDIR','USERPROFILE','TEMP','TMP','LOCALAPPDATA','APPDATA','ComSpec') {
            $value = [Environment]::GetEnvironmentVariable($key)
            if ($value) { $inicio.Environment[$key] = $value }
        }
        foreach ($key in $connection.Keys) { $inicio.Environment[$key] = $connection[$key] }
        $inicio.ArgumentList.Add((Join-Path $PSScriptRoot 'CheckoutE2E.cjs'))
        $proceso = [System.Diagnostics.Process]::Start($inicio)
        try {
            $proceso.WaitForExit()
            if ($proceso.ExitCode -ne 0) { throw "E2E checkout terminó con código $($proceso.ExitCode)." }
        } finally { $proceso.Dispose() }
    }
} finally {
    if ($id -and $id -cmatch '^[0-9a-f]{64}$') {
        try {
            $null = InspectOwned
            DockerLocal rm --force $id | Out-Null
            if (DockerLocal ps -a --filter "label=com.shoparmas.postgres-it=$run" --format '{{.ID}}') {
                throw 'Quedan contenedores con la etiqueta de esta ejecución.'
            }
            Write-Host "Contenedor temporal eliminado: $name."
        } catch {
            Write-Warning "No se pudo confirmar la limpieza de $name ($id). Verificar su etiqueta com.shoparmas.postgres-it antes de eliminarlo."
            throw
        }
    }
}
