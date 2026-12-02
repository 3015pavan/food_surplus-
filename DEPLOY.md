# Deploying to an Ubuntu VM

These steps deploy the Docker Compose stack on a small Ubuntu VM (for example, an Oracle Cloud Always Free VM). Use a supported Ubuntu LTS release and allow outbound access to package repositories and container registries.

## 1. Install Docker Engine and Compose

Install Docker's official apt repository and the Compose v2 plugin:

```bash
sudo apt-get update
sudo apt-get install -y ca-certificates curl
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
  -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc

echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu \
  $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null

sudo apt-get update
sudo apt-get install -y docker-ce docker-ce-cli containerd.io \
  docker-buildx-plugin docker-compose-plugin
sudo systemctl enable --now docker

sudo docker version
sudo docker compose version
```

The examples below use `sudo docker compose` so they work without changing Docker's group permissions. Membership in the `docker` group grants root-equivalent access; add a user to that group only if appropriate for the VM.

## 2. Get the project and configure secrets

Clone the project using its repository URL, then enter the checkout:

```bash
git clone https://github.com/your-org/food-rescue.git food-rescue
cd food-rescue
cp .env.example .env
```

Replace the example clone URL with the repository's actual URL.

Edit `.env` and replace all development values. Generate a unique signing key (at least 32 characters) and strong database, RabbitMQ, and admin passwords. For example:

```bash
openssl rand -hex 32
nano .env
```

Set `JWT_SECRET`, `POSTGRES_PASSWORD`, `RABBITMQ_PASSWORD`, and `ADMIN_PASSWORD` to the new values. Keep `.env` private; it is not intended to be committed. Do not use the documented sample credentials on an Internet-facing VM.

## 3. Configure firewall rules

Publish only the ports needed by operators and users:

- **8080/tcp:** public API gateway.
- **3000/tcp:** public React frontend.
- **8761/tcp:** optional Eureka dashboard; preferably restrict to an administrator's IP.
- **15672/tcp:** optional RabbitMQ management UI; restrict to an administrator's IP or leave closed.

The Compose file binds five independent PostgreSQL containers (5432-5436/tcp by default) to loopback only for local tools such as pgAdmin; do not expose them in the cloud firewall. RabbitMQ AMQP (5672/tcp) and the five business-service ports remain on the internal Compose network. Apply equivalent rules in the cloud provider's network security list and on the VM. For UFW, an example is:

```bash
sudo ufw allow OpenSSH
sudo ufw allow 8080/tcp
sudo ufw allow 3000/tcp
# Optional examples: replace 203.0.113.10 with a trusted administrator IP.
sudo ufw allow from 203.0.113.10/32 to any port 8761 proto tcp
sudo ufw allow from 203.0.113.10/32 to any port 15672 proto tcp
sudo ufw enable
sudo ufw status
```

Do not open 8761 or 15672 to the whole Internet unless there is a specific operational need and an additional access-control layer.

## 4. Build and start the stack

From the project directory:

```bash
sudo docker compose up -d --build
sudo docker compose ps
```

The first build downloads base images and Maven dependencies and may take several minutes. Wait until the containers report healthy:

```bash
sudo docker compose ps --all
sudo docker compose logs --tail=100
```

If upgrading from the earlier single `postgres` container, back up its databases and restore them into the corresponding new PostgreSQL instances before switching services. The old `postgres_data` volume is retained but is not mounted by this layout; new service volumes otherwise initialize empty.

Follow all logs while troubleshooting:

```bash
sudo docker compose logs -f
```

## 5. Verify the deployment

Check the gateway and Eureka dashboard from the VM:

```bash
curl --fail http://localhost:8080/actuator/health
curl --fail http://localhost:8761/actuator/health
curl --fail http://localhost:3000/
curl --fail 'http://localhost:8080/api/offers?city=Pune'
```

Open `http://<vm-public-ip>:3000` for the frontend. Open `http://<vm-public-ip>:8761` only if the optional dashboard port is enabled in both firewalls. Confirm that `USER-SERVICE`, `OFFER-SERVICE`, `RESERVATION-SERVICE`, `NOTIFICATION-SERVICE`, and `ANALYTICS-SERVICE` appear in Eureka. Check PostgreSQL and RabbitMQ health through `sudo docker compose ps`; the five independent PostgreSQL containers are bound to loopback and RabbitMQ's AMQP port is internal-only.

Run the API smoke test from the VM:

```bash
./scripts/smoke-test.sh
```

The test registers test users, creates and searches an offer, reserves and collects it, checks stock, and waits for RabbitMQ-backed analytics to process the collected event. If you changed the seeded admin credentials in `.env`, export matching `ADMIN_EMAIL` and `ADMIN_PASSWORD` values in the shell before running the script.

## 6. Update and operate

To deploy a later revision:

```bash
git pull
sudo docker compose up -d --build
sudo docker compose ps
```

Inspect a specific service with `sudo docker compose logs -f <service-name>`, for example `reservation-service`. To stop the stack while retaining the PostgreSQL named volume:

```bash
sudo docker compose down
```

Do not add `-v` to the down command unless you intentionally want to remove persistent database data. Back up PostgreSQL data and test restore procedures before production use.

## Minikube deployment

For local Kubernetes, install Docker Desktop, Minikube, and `kubectl`, allocate at least 4 GiB and 4 CPUs to Minikube, then configure `.env` with non-default development credentials. From the repository root, run `.\scripts\minikube-up.ps1` on Windows or `bash ./scripts/minikube-up.sh` on Linux/macOS. The scripts build all seven service images plus the frontend into Minikube, create the namespace and runtime Secret, deploy five isolated PostgreSQL StatefulSets with persistent volume claims, RabbitMQ, and all application deployments/services, then wait for rollouts. Set `MINIKUBE_MEMORY` and `MINIKUBE_CPUS` in `.env` to adjust the defaults of 4096 MiB and 4 CPUs.

The API gateway is exposed as NodePort `30080` and the frontend as NodePort `30000`; run `minikube service api-gateway -n foodrescue --url` or `minikube service frontend -n foodrescue --url` to obtain reachable local URLs. All PostgreSQL and RabbitMQ services are ClusterIP-only. To inspect the deployment, use `kubectl get pods,services,pvc -n foodrescue` and `kubectl logs -n foodrescue deploy/<service-name>`.

The scripts create the `foodrescue-secrets` Kubernetes Secret from local `.env` values or environment variables rather than storing credentials in YAML. Kubernetes Secrets are base64-encoded and are not a substitute for a production secret manager. Persistent database claims are retained when workloads are deleted; do not remove PVCs unless data deletion is intended.

## 7. Low-memory VM notes

The Java containers have bounded heaps configured in `docker-compose.yml`. A VM with at least 2 vCPUs and 4 GiB RAM is a practical starting point for the complete stack; the initial multi-image build can need additional temporary memory and disk. On a smaller VM, add swap (for example, 2 GiB), build when the host is otherwise idle, and allow extra time for health checks. Swap can reduce abrupt out-of-memory failures but is not a substitute for adequate RAM.
