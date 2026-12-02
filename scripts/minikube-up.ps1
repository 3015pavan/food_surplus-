$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

foreach ($tool in @('minikube', 'kubectl')) {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) {
        throw "$tool is required. Install Minikube and kubectl, then rerun this script."
    }
}

$dockerBin = Join-Path $env:ProgramFiles 'Docker\Docker\resources\bin'
if (-not (Get-Command docker -ErrorAction SilentlyContinue) -and (Test-Path (Join-Path $dockerBin 'docker.exe'))) {
    $env:PATH = "$dockerBin;$env:PATH"
}

$envFile = Join-Path $root '.env'
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=(.*)$') {
            $key = $matches[1].Trim()
            $value = $matches[2].Trim()
            [Environment]::SetEnvironmentVariable($key, $value, 'Process')
        }
    }
}

if (-not $env:POSTGRES_USER) { $env:POSTGRES_USER = 'foodrescue' }
if (-not $env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD = 'foodrescue_dev_password' }
if (-not $env:RABBITMQ_USER) { $env:RABBITMQ_USER = 'foodrescue' }
if (-not $env:RABBITMQ_PASSWORD) { $env:RABBITMQ_PASSWORD = 'foodrescue_dev_password' }
if (-not $env:JWT_SECRET) { $env:JWT_SECRET = 'food-rescue-local-dev-secret-please-change-12345' }
if (-not $env:ADMIN_PASSWORD) { $env:ADMIN_PASSWORD = 'admin12345' }
if (-not $env:ADMIN_EMAIL) { $env:ADMIN_EMAIL = 'admin@foodrescue.local' }
if (-not $env:JWT_EXPIRATION_MS) { $env:JWT_EXPIRATION_MS = '86400000' }
if (-not $env:CO2_PER_MEAL_KG) { $env:CO2_PER_MEAL_KG = '2.5' }
if (-not $env:MINIKUBE_MEMORY) { $env:MINIKUBE_MEMORY = '4096' }
if (-not $env:MINIKUBE_CPUS) { $env:MINIKUBE_CPUS = '4' }
if ($env:JWT_SECRET.Length -lt 32) { throw 'JWT_SECRET must contain at least 32 characters.' }

minikube start --driver=docker "--memory=$($env:MINIKUBE_MEMORY)" "--cpus=$($env:MINIKUBE_CPUS)"
if ($LASTEXITCODE -ne 0) { throw 'Minikube could not start.' }

$images = @(
    @{ Name = 'discovery-server'; Dockerfile = 'discovery-server/Dockerfile'; Context = '.' },
    @{ Name = 'api-gateway'; Dockerfile = 'api-gateway/Dockerfile'; Context = '.' },
    @{ Name = 'user-service'; Dockerfile = 'user-service/Dockerfile'; Context = '.' },
    @{ Name = 'offer-service'; Dockerfile = 'offer-service/Dockerfile'; Context = '.' },
    @{ Name = 'reservation-service'; Dockerfile = 'reservation-service/Dockerfile'; Context = '.' },
    @{ Name = 'notification-service'; Dockerfile = 'notification-service/Dockerfile'; Context = '.' },
    @{ Name = 'analytics-service'; Dockerfile = 'analytics-service/Dockerfile'; Context = '.' },
    @{ Name = 'frontend'; Dockerfile = 'Dockerfile'; Context = 'frontend' }
)

foreach ($image in $images) {
    minikube image build --tag "foodrescue/$($image.Name):local" --file $image.Dockerfile $image.Context
    if ($LASTEXITCODE -ne 0) { throw "Image build failed: $($image.Name)" }
}

kubectl apply -f k8s/minikube/namespace.yaml
if ($LASTEXITCODE -ne 0) { throw 'Failed to create the foodrescue namespace.' }
kubectl create configmap foodrescue-config `
    --namespace foodrescue `
    --from-literal="POSTGRES_USER=$env:POSTGRES_USER" `
    --from-literal="RABBITMQ_USER=$env:RABBITMQ_USER" `
    --from-literal="JWT_EXPIRATION_MS=$env:JWT_EXPIRATION_MS" `
    --from-literal="ADMIN_EMAIL=$env:ADMIN_EMAIL" `
    --from-literal="CO2_PER_MEAL_KG=$env:CO2_PER_MEAL_KG" `
    --dry-run=client -o yaml | kubectl apply -f -
if ($LASTEXITCODE -ne 0) { throw 'Failed to create the foodrescue ConfigMap.' }

kubectl create secret generic foodrescue-secrets `
    --namespace foodrescue `
    --from-literal="POSTGRES_PASSWORD=$env:POSTGRES_PASSWORD" `
    --from-literal="RABBITMQ_PASSWORD=$env:RABBITMQ_PASSWORD" `
    --from-literal="JWT_SECRET=$env:JWT_SECRET" `
    --from-literal="ADMIN_PASSWORD=$env:ADMIN_PASSWORD" `
    --dry-run=client -o yaml | kubectl apply -f -
if ($LASTEXITCODE -ne 0) { throw 'Failed to create the foodrescue Kubernetes Secret.' }

kubectl apply -f k8s/minikube/postgres.yaml
if ($LASTEXITCODE -ne 0) { throw 'Failed to apply the PostgreSQL workloads.' }
kubectl apply -f k8s/minikube/rabbitmq.yaml
if ($LASTEXITCODE -ne 0) { throw 'Failed to apply RabbitMQ.' }

foreach ($database in @('postgres-user', 'postgres-offer', 'postgres-reservation', 'postgres-notification', 'postgres-analytics')) {
    kubectl rollout status "statefulset/$database" --namespace foodrescue --timeout=300s
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL did not become ready: $database" }
}
kubectl rollout status deployment/rabbitmq --namespace foodrescue --timeout=300s
if ($LASTEXITCODE -ne 0) { throw 'RabbitMQ did not become ready.' }

kubectl apply -f k8s/minikube/applications.yaml
if ($LASTEXITCODE -ne 0) { throw 'Failed to apply application workloads.' }
foreach ($application in @('discovery-server', 'api-gateway', 'user-service', 'offer-service', 'reservation-service', 'notification-service', 'analytics-service', 'frontend')) {
    kubectl rollout status "deployment/$application" --namespace foodrescue --timeout=300s
    if ($LASTEXITCODE -ne 0) { throw "Application did not become ready: $application" }
}

kubectl get pods,services,pvc --namespace foodrescue
Write-Output 'Gateway: minikube service api-gateway -n foodrescue --url'
Write-Output 'Frontend: minikube service frontend -n foodrescue --url'
