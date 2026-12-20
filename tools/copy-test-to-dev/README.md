# Copy Data from TEST to DEV

This script copies data from the TEST Firebase database to the DEV Firebase database.

## Match clocks during import

Before running a copy, deploy the updated `change-player-turn` functions and Firestore rules to DEV. The copy marks imported friendly and tournament moves with `copiedByEnvironmentSync: true` so their creation events cannot recalculate match clocks. Firestore rules reserve the marker for server writes.

## Notifications during import

Before copying, deploy the updated invitation and support triggers to DEV. Imported invitations, tickets, and support messages carry a fresh import marker. The triggers skip copies, including ticket overlays, and continue to handle ordinary replies on imported tickets. Notification history documents are copied as source data.

## Progress and stalled-operation diagnostics

Every 15 seconds the CLI reports completed operations, pending operations, and the oldest tracked operation with elapsed wait time. Firestore reads, batch commits, Auth cloning and RTDB copying are tracked. Timing uses a monotonic clock. A gap above 60 seconds between progress timer callbacks (for example computer sleep or process suspension) prints `[RESUMED]` and gives pending operations a fresh recovery window. This does not skip or retry writes. An operation still pending after 180 seconds with regular timer callbacks causes immediate process exit with code 2: the copy is incomplete and is not rolled back. This terminates the client; an already submitted remote operation may still finish. Do not start overlapping copy processes.

Concurrent per-document flushes share bounded commits (up to 50 writes), avoiding one commit per document. A summary containing failed copies now returns exit code 1 instead of printing an unconditional successful completion. No prior stall root cause is asserted by these diagnostics.

## Firestore writer clock resilience (2026-12-07)

Copy and recursive clearing use serialized WriteBatch commits of at most 50 operations instead of BulkWriter. This avoids the SDK wall-clock limiter error `Request time should not be before the last token refill time` after a backwards system-clock adjustment. Transient commit failures use bounded retries; permanent errors remain failures. No SDK internals, system clock or installed dependency files are modified.

If a previous run stopped during clearing, the destination is incomplete and its Auth may already be empty. Rerun the same `--clear-database` command from the start; there is no automatic rollback. The source remains read-only. Complete PROD → TEST before starting TEST → DEV.

## Safe Auth cleanup (2026-12-07)

With `--clear-target` or `--clear-database`, Auth is cleared **before** Firestore/RTDB changes using Admin SDK `deleteUsers()` batches. This intentionally does not emit individual Auth `onDelete` events, preventing `onAccountDeleted` from turning imported profiles into deleted-account tombstones. An Auth cleanup error or partial failure aborts the run; there is no fallback to `deleteUser()`.

Without either clear flag, the script overlays source data; it does not clear the destination. `--dry-run` performs no writes or deletions. The source environment is read-only.

This change does not undo earlier damaged copies or cancel already queued deletion events. Wait for old copy/deletion jobs to finish. Rebuild TEST from PROD first, check the affected profile and Auth state, and only then rebuild DEV from corrected TEST. Do not copy the already damaged TEST snapshot to DEV.

For a complete replacement of destination Firestore (including extra collections), use `--clear-database`. Only the configured RTDB paths are copied. Do not use the target apps or run concurrent copy jobs during the operation. Copying is not an atomic snapshot, and other deployed database triggers/scheduled jobs can still run.

Tests (from repository root):

```powershell
node --test tools/firebase-copy/*.test.js tools/copy-prod-to-test/copy-prod-to-test.test.js tools/copy-test-to-dev/copy-test-to-dev.test.js
```

## What it does

The script copies data from the following sources:

**Firestore Collections:**
- `invitations`
- `matches`
- `payments`
- `regulations`
- `settings`
- `supportTickets`
- `tournaments`
- `users`

**Realtime Database:**
- `status`

**Authentication:**
- All user accounts with their:
  - Email, displayName, photoURL
  - Email verification status
  - Disabled/enabled status
  - Password hashes (when available)
  - Custom claims
  - Provider data
  - Phone numbers
  - Account metadata (creation and last sign-in times)

## Prerequisites

1. **Service Account Keys**: You need service account keys for both TEST and DEV environments in the `secrets/` directory:
   - `secrets/serviceAccountKey.test.json`
   - `secrets/serviceAccountKey.dev.json`

2. **Node.js**: Node.js version 18 or higher

3. **Dependencies**: Install dependencies before running:
   ```bash
   cd tools/copy-test-to-dev
   npm install
   ```

## Usage

### Basic Usage

⚠️ **Important**: With `--clear-database`, this script will **delete existing destination data** in DEV before copying from TEST, including:
- All Firestore collections **and their subcollections** (recursively deleted)
- All Realtime Database paths
- All Authentication users

Run from project root:

```bash
node tools/copy-test-to-dev/copy-test-to-dev.js
```

Run from the script directory:

```bash
cd tools/copy-test-to-dev
node copy-test-to-dev.js
```

## Options

### Dry Run Mode

Test the script without actually writing data to DEV:

```bash
node tools/copy-test-to-dev/copy-test-to-dev.js --dry-run
```

This will:
- Connect to both databases
- Read data from TEST
- Show what would be copied
- **NOT** write anything to DEV
- **NOT** delete anything from DEV

### Combine Options

The `--dry-run` flag can be used alone. The `--clear-target` flag has been removed as clearing is now the default behavior.

## How it works

1. **Initialize Firebase Apps**: Creates two separate Firebase Admin SDK instances for TEST and DEV
2. **Clear DEV Data** (always performed unless `--dry-run` is used):
   - Deletes all Firestore collections **and their subcollections recursively**
   - Deletes all Realtime Database paths  
   - Deletes all Authentication users
3. **Copy Firestore Collections**: 
   - Reads all documents from each collection in TEST
   - **Recursively copies all subcollections** (e.g., `matches/{id}/moves`, `tournaments/{id}/matches`)
   - Writes to DEV (will merge with any remaining data)
4. **Copy Realtime Database**: 
   - Reads the entire `status` path from TEST RTDB
   - Writes it to DEV RTDB
5. **Copy Authentication Users**:
   - Lists all users from TEST Authentication
   - Exports user data including credentials, metadata, and custom claims
   - Imports users to DEV Authentication in batches (1000 users per batch)
   - Preserves password hashes when available
6. **Summary**: Shows a summary of what was copied

## Notes

- **Subcollection Handling**: The script recursively copies and deletes all subcollections to any depth
  - All subcollections in DEV are deleted recursively before copying to ensure a clean state
  - All subcollections from TEST are copied recursively
  - This prevents orphaned subcollections (e.g., old `moves` under `matches` that no longer exist in TEST)
- **Clean State**: DEV is always cleared before copying (unless using `--dry-run`) to ensure it's an exact replica of TEST
- **RTDB Behavior**: The RTDB `status` path is completely replaced
- **Authentication Import**: Uses Firebase Admin SDK's `importUsers` API which:
  - Preserves user UIDs
  - Preserves password hashes (users can log in with same passwords)
  - Processes up to 1000 users per batch
  - All existing users in DEV are deleted before importing from TEST
- **Large Collections**: The script handles large collections by processing them one document at a time with progress logging
- **Error Handling**: Errors are logged but the script continues processing other collections

## Safety Features

- Requires service account keys to be present before running
- Shows project IDs before copying to confirm correct databases
- Dry run mode to preview changes
- **Always clears DEV before copying** to ensure clean state and prevent orphaned subcollections
- Clear summary of all operations performed

## Example Output

```
🔥 Firebase apps initialized
   TEST project: soccer-test-789012
   DEV project: soccer-dev-345678

⚠️  CLEAR AND COPY MODE - Existing data in DEV will be deleted before copying

============================================================
FIRESTORE COLLECTIONS
============================================================

🗑️  Clearing DEV collection: invitations
   ✅ Cleared 35 document(s) with subcollections from DEV

📦 Copying Firestore collection: invitations
   📊 Found 42 document(s) in TEST
   ✅ Successfully copied 42 document(s) with subcollections

🗑️  Clearing DEV collection: matches
   ✅ Cleared 120 document(s) with subcollections from DEV

📦 Copying Firestore collection: matches
   📊 Found 156 document(s) in TEST
   ✅ Successfully copied 156 document(s) with subcollections

...

============================================================
REALTIME DATABASE
============================================================

🗑️  Clearing DEV RTDB path: status
   ✅ Cleared path from DEV

📦 Copying RTDB path: status
   📊 Found 23 key(s) in TEST
   ✅ Successfully copied 23 key(s)

============================================================
AUTHENTICATION
============================================================

🗑️  Clearing DEV Authentication users
   📊 Counting users in DEV...
   📊 Found 98 user(s) in DEV
   ✅ Successfully deleted 98 user(s)

📦 Copying Authentication users
   📊 Counting users in TEST...
   📊 Found 127 user(s) in TEST
   ✅ Imported batch of 127 user(s)
   ✅ Successfully copied 127 user(s)

============================================================
SUMMARY
============================================================

Firestore Collections:
  ✅ invitations: 42 document(s) copied
  ✅ matches: 156 document(s) copied
  ✅ regulations: 3 document(s) copied
  ✅ settings: 1 document(s) copied
  ✅ tournaments: 8 document(s) copied
  ✅ users: 67 document(s) copied

Realtime Database:
  ✅ status: 23 key(s) copied

Authentication:
  🗑️  cleared: 98 user(s) deleted
  ✅ users: 127 user(s) copied

✨ Done!
```

## Troubleshooting

### "Service account key not found"

Make sure you have the service account JSON files in the `secrets/` directory:
- `secrets/serviceAccountKey.test.json`
- `secrets/serviceAccountKey.dev.json`

### Permission errors

Ensure the service accounts have the following permissions:
- **Firestore**: Read access on TEST, Write access on DEV
- **Realtime Database**: Read access on TEST, Write access on DEV
- **Authentication**: Read access on TEST, Write/Import access on DEV

### Connection timeouts

For very large collections, you might need to run the script multiple times or increase Node.js timeout limits.

## Bangladesh payout schema (2026-10-03)

The copy preserves the current schema without converting or flattening it:
- `payments/{id}`: status, amount, transfer metadata and `recipientDetailsVersion`.
- `payments/{id}/private/recipient`: separate firstName, lastName, walletProvider and walletNumber.
- Payment statusHistory and notificationEvents, plus supportTickets messages and statusHistory.
- IDs, timestamps and original field values are preserved. No names or wallet details are invented.

Collection traversal uses listDocuments at every level, including missing parent documents. Both
clear modes recursively remove private data and orphaned descendants from their selected scope.
Without a clear option, documents absent from TEST remain in DEV; this is a copy, not a mirror.
The copy includes sensitive recipient data and does not anonymize it. Logs report paths/counts,
not recipient field values. Keep DEV access appropriately restricted.

Individual writes/deletes are awaited so failures are counted; transient BulkWriter retries are
bounded and a failed delete stops repeated scanning of that collection. This does not make copying
transactional: failures can leave a partial copy. Review the summary before using the resulting data.

Run `npm test` in this directory for offline regression tests. Tests use synthetic in-memory data,
not Firebase credentials or live environments. No schema migration or database copy is run by tests.

### Buffered-write regression fix (2026-10-03)

Every queued write/delete is explicitly flushed before waiting for completion. Waiting for an
individual operation before flushing a partial batch can let Node exit without a summary. Offline
tests now model buffered writes that complete only on flush/close, rather than resolving immediately.
