# SyncRepo - Couchbase Lite Sync Bug Repro

Minimal reproduction environment for Couchbase Lite sync issues with 3 independent database instances syncing to Sync Gateway.

## Requirements

- Docker & Docker Compose
- Android Studio / Android Emulator
- ADB

## Setup

### 1. Start Backend

```bash
make up          # Start Couchbase Server + Sync Gateway
```

Wait ~30s for Couchbase to initialize. Verify with:
```bash
make test-sg     # Should return Sync Gateway info
```

### 2. Setup Emulator

```bash
make adb-reverse-all   # Forward ports so emulator can reach localhost
```

### 3. Run App

Open in Android Studio and run on emulator.

## Usage

- Each column has its own Couchbase Lite database
- Click **Start** to begin syncing to Sync Gateway
- Add items with Apple/Banana/Orange buttons
- Modify quantities with +/- buttons
- Delete items with × button

## Logs

```bash
make pull-logs EMU=emulator-5554   # Pull CBL logs
make clear-logs EMU=emulator-5554  # Clear CBL logs
```

Logs are written to: `/storage/emulated/0/Android/data/com.example.syncrepo/files/Download/couchbase-logs/`

## Reset

```bash
make clean   # Stop services and delete volumes
make reset   # Full reset and restart
```

## Ports

| Service | Port |
|---------|------|
| Couchbase Admin UI | http://localhost:8091 |
| Sync Gateway | ws://localhost:4984/syncrepo |
| Sync Gateway Admin | http://localhost:4985 |
