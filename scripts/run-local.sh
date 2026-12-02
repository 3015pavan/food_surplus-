#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STATE_DIR="${TMPDIR:-/tmp}/food-rescue-local"
PID_FILE="$STATE_DIR/processes.tsv"
SERVICES=(discovery-server api-gateway user-service offer-service reservation-service notification-service analytics-service)
PORTS=(8761 8080 8081 8082 8083 8084 8085)

stop_services() {
  if [[ ! -f "$PID_FILE" ]]; then
    echo "No local Food Rescue process list was found."
    return 0
  fi
  while IFS=$'\t' read -r pid jar; do
    [[ "$pid" =~ ^[0-9]+$ ]] || continue
    if kill -0 "$pid" 2>/dev/null && ps -p "$pid" -o args= | grep -F -- "$jar" >/dev/null; then
      kill "$pid"
      echo "Stopped PID $pid."
    fi
  done < "$PID_FILE"
  rm -f -- "$PID_FILE"
}

cleanup_on_failure() {
  local status=$?
  if [[ "$status" -ne 0 && -f "$PID_FILE" ]]; then
    stop_services
  fi
}

if [[ "${1:-}" == "--stop" ]]; then
  stop_services
  exit 0
fi

command -v mvn >/dev/null || { echo "Maven 3.9+ is required on PATH." >&2; exit 1; }
command -v java >/dev/null || { echo "Java 17+ is required on PATH." >&2; exit 1; }
command -v curl >/dev/null || { echo "curl is required on PATH." >&2; exit 1; }

mkdir -p "$STATE_DIR"
cd "$ROOT"
mvn -q clean package -DskipTests
: > "$PID_FILE"
trap cleanup_on_failure EXIT

start_service() {
  local service="$1"
  local port="$2"
  local jar="$ROOT/$service/target/$service-1.0.0-SNAPSHOT.jar"
  [[ -f "$jar" ]] || { echo "Built jar not found: $jar" >&2; exit 1; }
  nohup java -jar "$jar" --spring.profiles.active=local \
    >"$STATE_DIR/$service.out.log" 2>"$STATE_DIR/$service.err.log" </dev/null &
  local pid=$!
  printf '%s\t%s\n' "$pid" "$jar" >> "$PID_FILE"
  echo "Started $service (PID $pid)."
}

wait_for_health() {
  local service="$1"
  local port="$2"
  local pid="$3"
  local url="http://localhost:$port/actuator/health"
  for _ in $(seq 1 150); do
    if ! kill -0 "$pid" 2>/dev/null; then
      tail -n 40 "$STATE_DIR/$service.err.log" >&2 || true
      stop_services
      echo "$service exited before its health endpoint responded." >&2
      exit 1
    fi
    if curl --silent --fail --max-time 2 "$url" >/dev/null; then
      echo "$service is healthy at $url."
      return 0
    fi
    sleep 2
  done
  stop_services
  echo "$service did not become healthy before the timeout." >&2
  exit 1
}

wait_for_gateway_readiness() {
  local admin_email="${ADMIN_EMAIL:-admin@foodrescue.local}"
  local admin_password="${ADMIN_PASSWORD:-admin12345}"
  local login_payload login_response login_status login_body token route_status
  login_payload="$(printf '{"email":"%s","password":"%s"}' "$admin_email" "$admin_password")"

  for _ in {1..75}; do
    login_response="$(printf '%s' "$login_payload" |
      curl --silent --max-time 10 --write-out $'\n%{http_code}' \
        --request POST --header 'Content-Type: application/json' --data-binary @- \
        'http://localhost:8080/api/auth/login' 2>/dev/null || true)"
    login_status="${login_response##*$'\n'}"
    login_body="${login_response%$'\n'*}"

    if [[ "$login_status" != "200" ]]; then
      case "$login_status" in
        ''|000|502|503|504) sleep 2; continue ;;
        *) echo "Admin login failed with HTTP $login_status." >&2; return 1 ;;
      esac
    fi

    token="$(printf '%s' "$login_body" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
    if [[ -z "$token" ]]; then
      echo "Local admin login did not return a JWT." >&2
      return 1
    fi

    route_status="$(curl --silent --output /dev/null --write-out '%{http_code}' \
      --max-time 10 --header "Authorization: Bearer $token" \
      'http://localhost:8080/api/reservations/mine' 2>/dev/null || true)"
    case "$route_status" in
      200|403) echo "Gateway reservation route is ready."; return 0 ;;
      ''|000|502|503|504) sleep 2 ;;
      *) echo "Reservation readiness probe failed with HTTP $route_status." >&2; return 1 ;;
    esac
  done

  echo "Gateway did not discover the reservation service before the timeout." >&2
  return 1
}

start_service "${SERVICES[0]}" "${PORTS[0]}"
discovery_pid="$(head -n 1 "$PID_FILE" | cut -f1)"
wait_for_health "${SERVICES[0]}" "${PORTS[0]}" "$discovery_pid"

for i in "${!SERVICES[@]}"; do
  [[ "$i" == "0" ]] && continue
  start_service "${SERVICES[$i]}" "${PORTS[$i]}"
done

line=1
for i in "${!SERVICES[@]}"; do
  [[ "$i" == "0" ]] && continue
  line=$((line + 1))
  pid="$(sed -n "${line}p" "$PID_FILE" | cut -f1)"
  wait_for_health "${SERVICES[$i]}" "${PORTS[$i]}" "$pid"
done
wait_for_gateway_readiness

echo
echo "Food Rescue local services are running."
echo "Gateway:       http://localhost:8080"
echo "Eureka:        http://localhost:8761"
echo "Swagger UI:    http://localhost:8081/swagger-ui.html through http://localhost:8085/swagger-ui.html"
echo "To stop:       scripts/run-local.sh --stop"
echo "Logs and PIDs: $STATE_DIR"
