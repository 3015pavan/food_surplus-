param(
    [switch]$Stop
)

$ErrorActionPreference = 'Stop'
$workspaceRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$stateDirectory = Join-Path $env:TEMP 'food-rescue-local'
$processFile = Join-Path $stateDirectory 'processes.json'

if ($Stop) {
    if (-not (Test-Path -LiteralPath $processFile)) {
        Write-Output 'No local Food Rescue process list was found.'
        exit 0
    }

    $processes = Get-Content -LiteralPath $processFile -Raw | ConvertFrom-Json
    foreach ($entry in $processes) {
        $process = Get-Process -Id ([int]$entry.id) -ErrorAction SilentlyContinue
        if ($process -and $process.StartTime.ToUniversalTime().Ticks -eq [long]$entry.startTimeUtcTicks) {
            Stop-Process -Id $process.Id
            Write-Output "Stopped PID $($process.Id) ($($entry.name))."
        }
    }
    Remove-Item -LiteralPath $processFile -Force
    exit 0
}

$maven = Get-Command mvn.cmd -ErrorAction SilentlyContinue
if ($maven) {
    $mavenCommand = $maven.Source
} else {
    $mavenCommand = Join-Path $env:USERPROFILE 'tools\apache-maven-3.10.2\bin\mvn.cmd'
    if (-not (Test-Path -LiteralPath $mavenCommand)) {
        throw 'Maven was not found. Install Maven 3.9+ and add mvn.cmd to PATH.'
    }
}

if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    $jdk = Get-ChildItem 'C:\Program Files\Java\jdk-*' -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if ($jdk) {
        $java = Join-Path $jdk.FullName 'bin\java.exe'
    } else {
        $javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
        if (-not $javaCommand) {
            throw 'Java 17+ was not found. Set JAVA_HOME to a Java 17+ JDK.'
        }
        $java = $javaCommand.Source
    }
}

New-Item -ItemType Directory -Force -Path $stateDirectory | Out-Null
$started = New-Object System.Collections.Generic.List[object]
$services = @(
    @{ name = 'discovery-server'; port = 8761 },
    @{ name = 'api-gateway'; port = 8080 },
    @{ name = 'user-service'; port = 8081 },
    @{ name = 'offer-service'; port = 8082 },
    @{ name = 'reservation-service'; port = 8083 },
    @{ name = 'notification-service'; port = 8084 },
    @{ name = 'analytics-service'; port = 8085 }
)

function Save-ProcessList {
    $started | ConvertTo-Json -Depth 3 | Set-Content -LiteralPath $processFile -Encoding UTF8
}

function Start-LocalService($service) {
    $jar = Join-Path $workspaceRoot ($service.name + '\target\' + $service.name + '-1.0.0-SNAPSHOT.jar')
    if (-not (Test-Path -LiteralPath $jar)) {
        throw "Built jar not found for $($service.name): $jar"
    }

    $stdout = Join-Path $stateDirectory ($service.name + '.out.log')
    $stderr = Join-Path $stateDirectory ($service.name + '.err.log')
    $arguments = @('-jar', ('"{0}"' -f $jar), '--spring.profiles.active=local')
    $process = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $workspaceRoot `
        -PassThru -WindowStyle Hidden -RedirectStandardOutput $stdout -RedirectStandardError $stderr
    $entry = [pscustomobject]@{
        name = $service.name
        id = $process.Id
        startTimeUtcTicks = $process.StartTime.ToUniversalTime().Ticks
    }
    $started.Add($entry)
    Save-ProcessList
    Write-Output "Started $($service.name) (PID $($process.Id))."
}

function Wait-ForHealth($service) {
    $url = "http://localhost:$($service.port)/actuator/health"
    $deadline = [DateTime]::UtcNow.AddSeconds(150)
    while ([DateTime]::UtcNow -lt $deadline) {
        $entry = $started | Where-Object { $_.name -eq $service.name } | Select-Object -First 1
        $process = Get-Process -Id $entry.id -ErrorAction SilentlyContinue
        if (-not $process) {
            $errorLog = Join-Path $stateDirectory ($service.name + '.err.log')
            if (Test-Path -LiteralPath $errorLog) {
                Get-Content -LiteralPath $errorLog -Tail 40 | Write-Output
            }
            throw "$($service.name) exited before its health endpoint responded."
        }
        & curl.exe --silent --fail --max-time 2 $url *> $null
        if ($LASTEXITCODE -eq 0) {
            Write-Output "$($service.name) is healthy at $url."
            return
        }
        Start-Sleep -Seconds 2
    }
    throw "$($service.name) did not become healthy before the timeout."
}

function Get-HttpStatusCode($exception) {
    if ($exception.Response) {
        return [int]$exception.Response.StatusCode
    }
    return 0
}

function Wait-ForGatewayReadiness {
    $adminEmail = if ($env:ADMIN_EMAIL) { $env:ADMIN_EMAIL } else { 'admin@foodrescue.local' }
    $adminPassword = if ($env:ADMIN_PASSWORD) { $env:ADMIN_PASSWORD } else { 'admin12345' }
    $loginBody = @{
        email = $adminEmail
        password = $adminPassword
    } | ConvertTo-Json -Compress
    $deadline = [DateTime]::UtcNow.AddSeconds(150)

    while ([DateTime]::UtcNow -lt $deadline) {
        try {
            $login = Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/auth/login' `
                -Body $loginBody -ContentType 'application/json' -TimeoutSec 10
        } catch {
            if ((Get-HttpStatusCode $_.Exception) -notin @(0, 502, 503, 504)) {
                throw
            }
            Start-Sleep -Seconds 2
            continue
        }

        if (-not $login.token) {
            throw 'The local admin login did not return a JWT.'
        }

        try {
            Invoke-RestMethod -Method Get -Uri 'http://localhost:8080/api/reservations/mine' `
                -Headers @{ Authorization = "Bearer $($login.token)" } -TimeoutSec 10 | Out-Null
            Write-Output 'Gateway reservation route is ready.'
            return
        } catch {
            $statusCode = Get-HttpStatusCode $_.Exception
            if ($statusCode -eq 403) {
                Write-Output 'Gateway reservation route is ready.'
                return
            }
            if ($statusCode -notin @(0, 502, 503, 504)) {
                throw
            }
        }

        Start-Sleep -Seconds 2
    }

    throw 'Gateway did not discover the reservation service before the timeout.'
}

try {
    Push-Location $workspaceRoot
    try {
        & $mavenCommand -q clean package -DskipTests
        if ($LASTEXITCODE -ne 0) {
            throw 'Maven build failed.'
        }
    } finally {
        Pop-Location
    }

    Start-LocalService $services[0]
    Wait-ForHealth $services[0]
    foreach ($service in $services | Select-Object -Skip 1) {
        Start-LocalService $service
    }
    foreach ($service in $services | Select-Object -Skip 1) {
        Wait-ForHealth $service
    }
    Wait-ForGatewayReadiness

    Write-Output ''
    Write-Output 'Food Rescue local services are running.'
    Write-Output 'Gateway:       http://localhost:8080'
    Write-Output 'Eureka:        http://localhost:8761'
    Write-Output 'Swagger UI:    http://localhost:8081/swagger-ui.html through http://localhost:8085/swagger-ui.html'
    Write-Output 'To stop:       .\scripts\run-local.ps1 -Stop'
    Write-Output "Logs and PIDs: $stateDirectory"
} catch {
    foreach ($entry in $started) {
        $process = Get-Process -Id $entry.id -ErrorAction SilentlyContinue
        if ($process -and $process.StartTime.ToUniversalTime().Ticks -eq [long]$entry.startTimeUtcTicks) {
            Stop-Process -Id $process.Id
        }
    }
    throw
}
