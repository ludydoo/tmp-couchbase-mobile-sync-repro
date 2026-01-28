PROJECT_NAME = syncrepo-backend
DOCKER_DIR = docker

.PHONY: up down restart logs status clean reset adb-reverse adb-reverse-all adb-reverse-list adb-reverse-clear pull-logs clear-logs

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

# Setup reverse port forwarding for emulator (so emulator can reach host's localhost)
# Usage: make adb-reverse EMU=emulator-5554
adb-reverse:
	adb -s $(EMU) reverse tcp:4984 tcp:4984
	adb -s $(EMU) reverse tcp:4985 tcp:4985
	@echo "Reverse port forwarding set up for $(EMU)"

# Setup reverse port forwarding for all connected emulators
adb-reverse-all:
	@for emu in $$(adb devices | grep emulator | cut -f1); do \
		echo "Setting up reverse ports for $$emu..."; \
		adb -s $$emu reverse tcp:4984 tcp:4984; \
		adb -s $$emu reverse tcp:4985 tcp:4985; \
	done
	@echo "Reverse port forwarding set up for all emulators"

# List current reverse port forwards
adb-reverse-list:
	@for emu in $$(adb devices | grep emulator | cut -f1); do \
		echo "$$emu:"; \
		adb -s $$emu reverse --list; \
	done

# Remove reverse port forwarding for all emulators
adb-reverse-clear:
	@for emu in $$(adb devices | grep emulator | cut -f1); do \
		echo "Clearing reverse ports for $$emu..."; \
		adb -s $$emu reverse --remove-all; \
	done

# Pull Couchbase logs from emulator
# Usage: make pull-logs EMU=emulator-5554
pull-logs:
	adb -s $(EMU) pull /storage/emulated/0/Android/data/com.example.syncrepo/files/Download/couchbase-logs ./couchbase-logs

# Clear Couchbase logs on emulator
# Usage: make clear-logs EMU=emulator-5554
clear-logs:
	adb -s $(EMU) shell rm -rf /storage/emulated/0/Android/data/com.example.syncrepo/files/Download/couchbase-logs/*
