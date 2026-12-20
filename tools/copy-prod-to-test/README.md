# Copy Data from PROD to TEST

This script copies data from the PROD Firebase database to the TEST Firebase database.

## Match clocks during import

Before running a copy, deploy the updated `change-player-turn` functions and Firestore rules to TEST. The copy marks imported friendly and tournament moves with `copiedByEnvironmentSync: true` so their creation events cannot recalculate match clocks. Firestore rules reserve the marker for server writes.

## Notifications during import

Before copying, deploy the updated invitation and support triggers to TEST. Imported invitations, tickets, and support messages carry a fresh import marker. The triggers skip copies, including ticket overlays, and continue to handle ordinary replies on imported tickets. Notification history documents are copied as source data.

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

1. **Service Account Keys**: You need service account keys for both PROD and TEST environments in the `secrets/` directory:
   - `secrets/serviceAccountKey.prod.json`
   - `secrets/serviceAccountKey.test.json`

2. **Node.js**: Node.js version 18 or higher

3. **Dependencies**: Install dependencies before running:
   ```bash
   cd tools/copy-prod-to-test
   npm install
   ```

## Usage

### Run from project root

```bash
node tools/copy-prod-to-test/copy-prod-to-test.js
```

### Run from the script directory

```bash
cd tools/copy-prod-to-test
node copy-prod-to-test.js
```

## Options

### Dry Run Mode

Test the script without actually writing data to TEST:

```bash
node tools/copy-prod-to-test/copy-prod-to-test.js --dry-run
```

This will:
- Connect to both databases
- Read data from PROD
- Show what would be copied
- **NOT** write anything to TEST

### Clear Target Mode

Delete existing data in TEST before copying from PROD:

```bash
node tools/copy-prod-to-test/copy-prod-to-test.js --clear-target
```

⚠️ **Warning**: This will delete all existing data in the TEST database before copying, including:
- All Firestore collections (specified in the script)
- All Realtime Database paths (specified in the script)
- All Authentication users

### Clear Database Mode (Recommended)

Delete ALL Firestore collections and subcollections before copying from PROD:

```bash
node tools/copy-prod-to-test/copy-prod-to-test.js --clear-database
```

⚠️ **Warning**: This is more thorough than `--clear-target` as it:
- Deletes **ALL** collections in the Firestore database (not just predefined ones)
- Handles phantom documents (documents that don't exist but have subcollections)
- Recursively deletes all subcollections at any level
- Then copies over the data from PROD

**Use `--clear-database` when**:
- You have orphaned subcollections under phantom documents
- You want to ensure a completely clean TEST database
- Previous runs left behind data that wasn't deleted

**Use `--clear-target` when**:
- You only want to clear the specific collections defined in the script
- You have other collections in TEST that should remain untouched

### Combine Options

You can combine options, but note that `--dry-run` takes precedence:

```bash
node tools/copy-prod-to-test/copy-prod-to-test.js --dry-run --clear-target
```

## How it works

1. **Initialize Firebase Apps**: Creates two separate Firebase Admin SDK instances for PROD and TEST
2. **Clear Database (if `--clear-database` is used)**:
   - Lists all root-level collections in TEST Firestore
   - Uses `listDocuments()` to get ALL document references including phantom documents
   - Recursively deletes all documents and subcollections
   - **Handles phantom documents**: Documents that don't exist but have subcollections (e.g., missing ancestor documents)
   - More thorough than per-collection clearing
3. **Copy Firestore Collections**: 
   - If `--clear-target` is used (and not `--clear-database`), clears each collection individually before copying
   - Reads all documents from each collection in PROD
   - Uses Firestore BulkWriter API for efficient batch operations (auto-throttling and retry logic)
   - Processes documents in parallel batches of 50 for improved performance
   - Automatically handles rate limiting and retries for failed operations
   - Recursively copies all subcollections
4. **Copy Realtime Database**: 
   - If clearing is enabled, removes the entire path from TEST first
   - Reads the entire `status` path from PROD RTDB
   - Writes it to TEST RTDB (replaces existing data at that path)
5. **Copy Authentication Users**:
   - If clearing is enabled, deletes all users from TEST first
   - Lists all users from PROD Authentication
   - Exports user data including credentials, metadata, and custom claims
   - Imports users to TEST Authentication in batches (1000 users per batch)
   - Preserves password hashes when available
   - Updates existing users if they already exist in TEST
6. **Summary**: Shows a summary of what was copied

## Performance Improvements

The script has been optimized for large-scale data migrations:

- **BulkWriter API**: Uses Firestore's BulkWriter for automatic batching, throttling, and retry logic
- **Parallel Processing**: Processes up to 50 documents in parallel per batch
- **Efficient Deletes**: Batch delete operations are much faster than sequential deletes
- **Auto-retry**: Automatically retries failed operations with exponential backoff
- **Expected Performance**: 
  - ~100-500ms per document (down from 330ms-3+ minutes)
  - Thousands of documents can be processed in minutes instead of hours

## Notes

- **Database Clearing**: Two options available:
  - `--clear-database`: Deletes ALL collections in Firestore (recommended for thorough cleanup)
  - `--clear-target`: Deletes only the predefined collections before copying
- **Phantom Documents**: The `--clear-database` option properly handles phantom documents (documents that don't exist but have subcollections) by using `listDocuments()` instead of query methods. This ensures that missing ancestor documents with subcollections are properly cleaned up, preventing them from appearing in the Firebase Console as "This document does not exist"
- **BulkWriter API**: The script uses Firestore's BulkWriter API for efficient batch operations with automatic throttling and retry logic
- **Parallel Processing**: Documents are processed in parallel batches of 50 for optimal performance
- **Auto-retry**: Failed operations are automatically retried with exponential backoff
- **RTDB Behavior**: The RTDB `status` path is completely replaced (not merged)
- **Authentication Import**: Uses Firebase Admin SDK's `importUsers` API which:
  - Preserves user UIDs
  - Preserves password hashes (users can log in with same passwords)
  - Updates existing users if they already exist in TEST
  - Processes up to 1000 users per batch
  - When `--clear-target` is used, all existing users in TEST are deleted before importing from PROD
- **Large Collections**: The script efficiently handles large collections with thousands of documents
- **Error Handling**: Errors are logged but the script continues processing other collections
- **Subcollections**: All subcollections are recursively copied and deleted at any nesting level

## Safety Features

- Requires service account keys to be present before running
- Shows project IDs before copying to confirm correct databases
- Dry run mode to preview changes
- Clear summary of all operations performed

## Example Output

```
🔥 Firebase apps initialized
   PROD project: soccer-prod-123456
   TEST project: soccer-test-789012

============================================================
FIRESTORE COLLECTIONS
============================================================

📦 Copying Firestore collection: invitations
   📊 Found 42 document(s) in PROD
   ✅ Committed final batch of 42 documents
   ✅ Successfully copied 42 document(s)

📦 Copying Firestore collection: matches
   📊 Found 156 document(s) in PROD
   ✅ Committed final batch of 156 documents
   ✅ Successfully copied 156 document(s)

...

============================================================
REALTIME DATABASE
============================================================

📦 Copying RTDB path: status
   📊 Found 23 key(s) in PROD
   ✅ Successfully copied 23 key(s)

============================================================
AUTHENTICATION
============================================================

📦 Copying Authentication users
   📊 Counting users in PROD...
   📊 Found 127 user(s) in PROD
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
  ✅ users: 127 user(s) copied

✨ Done!
```

## Troubleshooting

### "Service account key not found"

Make sure you have the service account JSON files in the `secrets/` directory:
- `secrets/serviceAccountKey.prod.json`
- `secrets/serviceAccountKey.test.json`

### Permission errors

Ensure the service accounts have the following permissions:
- **Firestore**: Read access on PROD, Write access on TEST
- **Realtime Database**: Read access on PROD, Write access on TEST
- **Authentication**: Read access on PROD, Write/Import access on TEST

### Connection timeouts

For very large collections, you might need to run the script multiple times or increase Node.js timeout limits.

## Technical Details: Phantom Document Handling

### What are Phantom Documents?

Phantom documents (also called "missing ancestor documents") are a Firestore behavior where:
- A document doesn't exist (has no data)
- But it has one or more subcollections
- The document appears in the Firebase Console with the message: "This document does not exist. It will not appear in queries or snapshots."

### How They Occur

Phantom documents can occur when:
1. A document is deleted but its subcollections remain
2. Subcollections are created without creating the parent document
3. Data is copied/imported in a way that creates subcollections without parent documents

### The Fix

Previously, the script used Firestore queries (`.get()`) to find documents to delete. However, queries only return documents that actually exist - phantom documents are excluded from query results.

**Solution**: The script now uses `listDocuments()` instead of query methods:
- `collection.listDocuments()` returns references to ALL document paths, including phantoms
- This allows the script to find and process phantom documents
- The `deleteDocumentRecursive()` function then deletes the phantom's subcollections
- Even though the document doesn't exist, `bulkWriter.delete()` safely handles the non-existent document

This ensures that after running `--clear-database`, there are no phantom documents left in the Firestore database.

## Bangladesh payout schema (2026-10-03)

The copy preserves the current schema without converting or flattening it:
- `payments/{id}`: status, amount, transfer metadata and `recipientDetailsVersion`.
- `payments/{id}/private/recipient`: separate firstName, lastName, walletProvider and walletNumber.
- Payment statusHistory and notificationEvents, plus supportTickets messages and statusHistory.
- IDs, timestamps and original field values are preserved. No names or wallet details are invented.

Collection traversal uses listDocuments at every level, including missing parent documents. Both
clear modes recursively remove private data and orphaned descendants from their selected scope.
Without a clear option, documents absent from PROD remain in TEST; this is a copy, not a mirror.
The copy includes sensitive recipient data and does not anonymize it. Logs report paths/counts,
not recipient field values. Keep TEST access appropriately restricted.

Individual writes/deletes are awaited so failures are counted; transient BulkWriter retries are
bounded and a failed delete stops repeated scanning of that collection. This does not make copying
transactional: failures can leave a partial copy. Review the summary before using the resulting data.

Run `npm test` in this directory for offline regression tests. Tests use synthetic in-memory data,
not Firebase credentials or live environments. No schema migration or database copy is run by tests.

### Buffered-write regression fix (2026-10-03)

Every queued write/delete is explicitly flushed before waiting for completion. Waiting for an
individual operation before flushing a partial batch can let Node exit without a summary. Offline
tests now model buffered writes that complete only on flush/close, rather than resolving immediately.
