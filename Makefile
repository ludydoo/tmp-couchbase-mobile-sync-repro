PROJECT_NAME = syncrepo-backend
DOCKER_DIR = docker

.PHONY: up down restart logs status clean reset

# Start all services
up:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml up -d

# Stop all services
down:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml down

# Restart all services
restart: down up

# View logs (follow mode)
logs:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml logs -f

# View logs for specific service
logs-cb:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml logs -f couchbase-server

logs-sg:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml logs -f sync-gateway

logs-setup:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml logs couchbase-setup

# Check status of services
status:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml ps

# Stop and remove volumes (full reset)
clean:
	docker compose -p $(PROJECT_NAME) -f $(DOCKER_DIR)/docker-compose.yml down -v

# Full reset - removes volumes and rebuilds
reset: clean up

# Open Couchbase Web UI
open-cb:
	open http://localhost:8091

# Test Sync Gateway endpoint
test-sg:
	curl -s http://localhost:4984 | head -20

# Show Sync Gateway database info
sg-info:
	curl -s http://localhost:4985/syncrepo/ | python3 -m json.tool 2>/dev/null || curl -s http://localhost:4985/syncrepo/
