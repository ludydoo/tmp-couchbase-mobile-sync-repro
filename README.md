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

## Bug Reproduction Scenario

### Test Setup

Three instances ("dev1", "dev2", "dev3") are connected to Sync Gateway and operating on the same document.

### Steps to Reproduce

1. All devices are online. dev1 adds an item to the order — the document syncs correctly to all devices.
2. dev2 and dev3 go offline (click **Stop**).
3. dev2 modifies the order.
4. dev3 independently modifies the order.
5. dev2 comes back online; its changes sync correctly to dev1 and dev2.
6. dev3 comes back online. It receives some changes, but its local state diverges from dev1/dev2.

### Observed Outcomes

- If **dev3** performs another mutation, the document eventually converges across all devices.
- If **dev1 or dev2** performs a mutation after dev3 comes online, the document **never converges again** — all devices remain in divergent states.

### Recordings

- [Recording 1](Screen%20Recording%202026-01-28%20at%209.54.00%E2%80%AFAM.mov)
- [Recording 2](Screen%20Recording%202026-01-28%20at%209.54.42%E2%80%AFAM.mov)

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
