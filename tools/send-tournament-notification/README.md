# Send a tournament message or notification

## Help Centre message + existing new-mail push

Use `send-tournament-message.js` for a reminder stored in the Help Centre.
It stores title and body as one unread support message and reuses the existing
`support_ticket_updated` push. Tapping the push opens the support conversation.

**Deployment prerequisite:** deploy updated `onSupportTicketCreated` from
`firebase/functions/support-tickets` before a real send. It now recognizes
`tournament_reminder` alongside post-payout feedback. Without that deployment,
the message is stored but no creation push is triggered. Deployment does not
retroactively notify existing messages. No Android changes are required.

From `C:\Users\Dom\StudioProjects\Soccer`:

```powershell
node tools/send-tournament-notification/send-tournament-message.js prod 0RL31dQEyabk3lsL2JXKMq5Vg6y1 bcxLJ4iiT4dLL52B2U8d --message-file tools/send-tournament-notification/messages/piotr-frostbite.pl.json --dry-run
```

After deploying and reviewing, remove `--dry-run` to store the message and
asynchronously trigger a push. UTF-8 JSON has `language`, `title`, `body` fields;
title and body combined must fit the Help Centre's 2000-character limit.
Membership, account, selected language, running tournament, deadline and FCM
registration are rechecked in the write transaction. Dry-run has no writes or
FCM calls. Identical UID/tournament/language/title/body return `already_exists`
without another write/push; changing text creates a separate conversation.

`message_created` confirms storage only. `pending_support_notification_trigger`
does not confirm FCM acceptance. Check
`supportTickets/<ticketId>/notificationEvents/reply-1` for the trigger outcome:
`sent: true` means FCM accepted, not device delivery. The existing trigger does
not persist an FCM message ID; this CLI does not invent one. Existing support
retention, unread counts, read receipts and user replies apply.

## Direct tournament push (alternative, no inbox message)

Standalone operator CLI. No Android changes or Cloud Function deployment required.
Uses Firebase Admin 14.3.0, matching `start-tournament`, including its FID support.
Run with Node.js 22+ from `C:\Users\Dom\StudioProjects\Soccer`.

Install dependencies once:

```powershell
npm --prefix tools/send-tournament-notification install --ignore-scripts --no-save --package-lock=false
```

Arguments:

```text
node tools/send-tournament-notification/send-tournament-notification.js <dev|test|prod> <uid> <tournamentId> --message-file <UTF-8.json> [--dry-run]
```

Credentials use the existing `secrets/serviceAccountKey.<env>.json`; credentials and
FCM targets are never printed. Message file paths are relative to the working
directory. A message file contains exactly `language`, `title`, and `body`.
Strict UTF-8 decoding accepts an optional BOM and rejects UTF-16 or damaged bytes.
Both title and body are read from the file, avoiding native PowerShell Unicode
argument conversion. To create other message files in Windows PowerShell, use
`[IO.File]::WriteAllText($path, $json, [Text.UTF8Encoding]::new($false))`.

Before each operation, including actual sends, the tool reads the tournament,
participant, selected `users.language`, current FID/legacy token, recorded FCM
error, and Auth account status. It rejects missing participants, missing/deleted/
disabled accounts, explicit reviewer/test flags, missing/mismatched language,
missing registration, any recorded FCM error, non-running tournaments and expired
or missing match deadlines. Only the base language is compared (`bn-BD` -> `bn`).
An existing registration without an error is not proof of device delivery or
notification permission. A dry-run does NOT contact FCM, even in validate-only mode,
and does NOT write any database/presence/audit fields. It is an eligibility and
payload preview, not confirmation that FCM will accept the current registration.

## Prepared reminder: dry-run first

These commands send nothing:

```powershell
node tools/send-tournament-notification/send-tournament-notification.js prod CWpZqvyQg6VBX2qgwsDyW4Hp6MA2 7FCcRetIwLaZcU3Xai2x --message-file tools/send-tournament-notification/messages/rf-shawon.en.json --dry-run
node tools/send-tournament-notification/send-tournament-notification.js prod t7JBQNRkHOgVtcmzDhdpSBKM9LD2 7FCcRetIwLaZcU3Xai2x --message-file tools/send-tournament-notification/messages/player-tcljjg.bn.json --dry-run
```

After reviewing the preview, removing `--dry-run` submits ONE actual push per
invocation. Those commands must be executed manually by an authorized operator.
The prepared files preserve the approved English/Bengali text and emoji verbatim.
No bulk send, retries, automatic scheduling, or deduplication ledger is created.
Repeated real-send commands send again. Check prior submissions before repeating;
if a network failure leaves acceptance ambiguous, do not blindly retry.

The data-only payload reuses `type=tournament_started`, `tournamentId`,
`tournamentName`, `title`, `body`, and Android high priority. TTL is bounded by the
match deadline and 24 hours. The existing app opens `TournamentLobbyActivity`
(through its existing Terms entry wrapper where applicable). Android may truncate
long text and reuse/replace the previous notification for the same tournament.

## Output

`status: "dry_run"`, `sent: false`, `writes: false`: checks passed; no FCM request.

`status: "accepted_by_fcm"`, `fcmMessageId: "projects/.../messages/..."`:
FCM accepted the submission. `deviceDeliveryConfirmed: false` always remains false;
this tool cannot confirm display, device receipt or a tap. Output includes the
recipient UID/nickname, checked language, registration type, text and destination,
but no FID/token. Errors use controlled codes and a nonzero process exit code.
Send failures do not mutate registration or presence; existing cleanup jobs remain
responsible for that. There are no writes to tournament configuration/regulations.

Tests (mocked sends only):

```powershell
node --test tools/send-tournament-notification/send-tournament-notification.test.js
```
