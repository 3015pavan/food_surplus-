#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

for tool in minikube kubectl; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "$tool is required. Install Minikube and kubectl, then rerun this script." >&2
    exit 1
  fi
done

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
fi

export POSTGRES_USER="${POSTGRES_USER:-foodrescue}"
export POSTGRES_PASSWORD="${POSTGRES_PASSWORD:-foodrescue_dev_password}"
export RABBITMQ_USER="${RABBITMQ_USER:-foodrescue}"
export RABBITMQ_PASSWORD="${RABBITMQ_PASSWORD:-foodrescue_dev_password}"
export JWT_SECRET="${JWT_SECRET:-food-rescue-local-dev-secret-please-change-12345}"
export ADMIN_PASSWORD="${ADMIN_PASSWORD:-admin12345}"
export ADMIN_EMAIL="${ADMIN_EMAIL:-admin@foodrescue.local}"
export JWT_EXPIRATION_MS="${JWT_EXPIRATION_MS:-86400000}"
export CO2_PER_MEAL_KG="${CO2_PER_MEAL_KG:-2.5}"
export MINIKUBE_MEMORY="${MINIKUBE_MEMORY:-4096}"
export MINIKUBE_CPUS="${MINIKUBE_CPUS:-4}"

if [[ ${#JWT_SECRET} -lt 32 ]]; then
  echo "JWT_SECRET must contain at least 32 characters." >&2
  exit 1
fi

minikube start --driver=docker --memory="${MINIKUBE_MEMORY}" --cpus="${MINIKUBE_CPUS}"

build_image() {
  local name="$1"
  local context="$2"
  local dockerfile="$3"
  minikube image build --tag "foodrescue/${name}:local" --file "$dockerfile" "$context"
}

build_image discovery-server . discovery-server/Dockerfile
build_image api-gateway . api-gateway/Dockerfile
build_image user-service . user-service/Dockerfile
build_image offer-service . offer-service/Dockerfile
build_image reservation-service . reservation-service/Dockerfile
build_image notification-service . notification-service/Dockerfile
build_image analytics-service . analytics-service/Dockerfile
build_image frontend frontend Dockerfile

kubectl apply -f k8s/minikube/namespace.yaml
kubectl create configmap foodrescue-config \
  --namespace foodrescue \
  --from-literal="POSTGRES_USER=${POSTGRES_USER}" \
  --from-literal="RABBITMQ_USER=${RABBITMQ_USER}" \
  --from-literal="JWT_EXPIRATION_MS=${JWT_EXPIRATION_MS}" \
  --from-literal="ADMIN_EMAIL=${ADMIN_EMAIL}" \
  --from-literal="CO2_PER_MEAL_KG=${CO2_PER_MEAL_KG}" \
  --dry-run=client -o yaml | kubectl apply -f -
kubectl create secret generic foodrescue-secrets \
  --namespace foodrescue \
  --from-literal="POSTGRES_PASSWORD=${POSTGRES_PASSWORD}" \
  --from-literal="RABBITMQ_PASSWORD=${RABBITMQ_PASSWORD}" \
  --from-literal="JWT_SECRET=${JWT_SECRET}" \
  --from-literal="ADMIN_PASSWORD=${ADMIN_PASSWORD}" \
  --dry-run=client -o yaml | kubectl apply -f -

kubectl apply -f k8s/minikube/postgres.yaml
kubectl apply -f k8s/minikube/rabbitmq.yaml

for database in postgres-user postgres-offer postgres-reservation postgres-notification postgres-analytics; do
  kubectl rollout status "statefulset/${database}" --namespace foodrescue --timeout=300s
done
kubectl rollout status deployment/rabbitmq --namespace foodrescue --timeout=300s

kubectl apply -f k8s/minikube/applications.yaml
for application in discovery-server api-gateway user-service offer-service reservation-service notification-service analytics-service frontend; do
  kubectl rollout status "deployment/${application}" --namespace foodrescue --timeout=300s
done

kubectl get pods,services,pvc --namespace foodrescue
echo "Gateway: minikube service api-gateway -n foodrescue --url"
echo "Frontend: minikube service frontend -n foodrescue --url"
