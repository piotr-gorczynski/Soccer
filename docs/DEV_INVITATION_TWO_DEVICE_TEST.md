# DEV invitation reliability: two-device acceptance test

Source:91055678. Backend target:soccer-dev-1744877837. This procedure is for DEV only. Version is unchanged:Global17.34 / Bangladesh17.34-BD, code70. Automated backend smoke tests do not establish device delivery or on-device UI behavior.

## Setup

1. Use two physical phones A and B. Use Android Studio build variant `_devGlobalDebug` on both for the first pass, then `_devBangladeshDebug` on both for the second pass. Do not select test/prod variants. Debug APKs are in:
   - `mobile/app/build/outputs/apk/_devGlobal/debug/app-_dev-global-debug.apk`
   - `mobile/app/build/outputs/apk/_devBangladesh/debug/app-_dev-bangladesh-debug.apk`
2. DEV uses the same package names as PROD (`piotr_gorczynski.soccer2`, `.bd`). Check the selected build and Firebase project before installing. Do not uninstall a production anonymous account to make room for a debug build; use dedicated test devices/accounts if signatures conflict.
3. Sign into two dedicated DEV accounts (A and B), complete existing age/Terms/nickname steps normally, allow notifications and verify usable FCM registration in DEV. Use a separate pair of accounts for the Bangladesh pass so one app cannot replace the other flavour's current push registration. Use consenting adult test profiles for analytics; repeat the consent/under-18 negative check separately.
4. Use a synthetic DEV tournament with status `running`, a future matches deadline, both accounts as participants, and their fixture `scheduled`. Do not modify real tournament fixtures/dates. Confirm neither account has another active match or pending outgoing invitation. If no such fixture exists, prepare an isolated DEV test fixture before starting; the CLI smoke test cleans up its own temporary fixtures and does not leave a playable tournament behind.
5. A uses English; B uses Bengali for the BD pass. Record start time, app flavour/version, fixture path, and the new invitation IDs privately for DEV diagnostics. Never record FCM tokens or account identifiers in GA4.

Run scenarios below in order. Cancel or expire each pending invitation before creating the next one. Keep the fixture scheduled until the final acceptance/completion test. If accepted earlier, use a fresh synthetic fixture; never reset an active/completed real fixture.

## Scenarios and exact expected results

### 1. Both players online — sending and waiting (do not accept yet)

- Open the tournament lobby on A and B. On A tap Invite several times quickly.
- Expect immediate blocking sending overlay, disabled relevant controls and exactly one created pending invitation. A opens one waiting screen showing B and a countdown near03:00.
- B should see the incoming invitation. A creation success alone is not delivery confirmation.
- Press Home on A, wait10 seconds and reopen the app. Expect the same invitation and reduced countdown, not another invitation or automatic cancellation.
- Rotate/recreate A's Activity where supported (UI is portrait), then background/foreground again. Expect the same pending invitation.
- On A press Back, then No:keep waiting. Press Back, then Yes:invitation becomes cancelled and waiting closes. B must not be able to accept it.

### 2. B backgrounded — notification destination and identity

- Put B in the background using Home. A sends a fresh invitation. Keep B's notification without tapping it.
- A cancels explicitly, then sends a new invitation. Keep both notification entries if Android displays both.
- On B tap the older cancelled invitation:expect unavailable/cancelled guidance, never automatic acceptance or a game.
- Tap the newer notification:expect InvitationsActivity through existing authentication/Terms checks; the correct row is focused/highlighted, with A and remaining lifetime. No automatic acceptance.
- A cancels this invitation. Confirm no stale waiting screen remains; B's backend acceptance must be rejected even if a stale row is still visible.

### 3. B ordinarily closed and offline

- Close B normally (leave/remove the task; do not force-stop initially). A sends a fresh invitation. Expect sending/waiting to work; offline/unknown opponent gets an explanation and Invite stays visible where backend rules permit.
- Open B within three minutes and inspect incoming invitations; delivery timing depends on Android/FCM. Do not accept in this round; A cancels.
- Put B in airplane mode, send another invitation from A, wait30 seconds and reconnect B. Open the notification/list within three minutes. Expect the still-valid invitation and server-based remaining time. Cancel from A.
- Optional force-stop control:force-stop B, send a fresh invitation, then manually launch B. Do not require push delivery while force-stopped. Confirm backend invitation/list recovery is still safe. Cancel from A.

### 4. Expiry and incorrect device time

- Send a fresh invitation while B remains offline. Do not cancel. Wait more than three minutes.
- A must leave waiting or report expired after server confirmation; the server must reject acceptance. Bring B online and tap any retained old notification:expired/unavailable, no game.
- In a separate fresh round, temporarily set A's wall clock ahead/behind (restore automatic time afterwards). Countdown uses server/elapsed time; no premature backend expiry. Do not accept during this control; cancel it. A large clock error can itself prevent TLS/authentication, which is not an invitation-expiry result.

### 5. Network failure/retry on A

- Disable A's network before a send or initial waiting read. Confirm bounded failure/Retry rather than an indefinite spinner (UI timeout30 seconds; OS transport can fail sooner).
- Re-enable network and retry. A timed-out callable may already have committed:expect reuse/recovery of one invitation, not duplicates.
- While waiting, disable and restore the network. Retry as prompted; same pending invitation recovers if still valid. No automatic cancellation or duplicate game launch. Cancel when done.

### 6. Process recreation and cancellation elsewhere

- Send a fresh invitation. On A press Home and kill only the app process using development tools (do not clear app data or sign out). Relaunch from launcher before expiry. Menu should restore the existing pending outgoing invitation.
- Cancel through another authenticated session of A (or the approved DEV test harness). Original waiting screen closes when its listener receives the terminal state. Do not use B to cancel:A-only cancellation authorization must remain enforced.
- If a second session is unavailable, mark this cross-session check pending rather than substituting an unauthorized cancellation.

### 7. Auth/Terms gate

- With a fresh invitation notification on B, exercise the existing signed-out/Terms-required route using a dedicated account/session. Complete required onboarding normally; return to the correct invitation.
- Repeat with expiry while onboarding:show expired/unavailable, never auto-accept. Do not remove required consent to arrange the test.
- This route may need a fresh synthetic participant account, because signing out an anonymous account can lose its identity. Do not sacrifice a real account for this test.

### 8. Accept and finish a match (last, because fixture becomes terminal)

- Both phones online. A sends a new invitation. B taps the current notification and explicitly accepts (try a quick second tap).
- Expect exactly one game on each phone, the same match path, `active` state and one initial move. No reinitialization of turn, clock or moves by repeated acceptance.
- Play until the game ends. Confirm completed fixture, recorded result, match completion diagnostics and no UI crash.
- Return to the lobby:the completed fixture cannot be invited again; show a meaningful explanation. Backend rejection/idempotency was separately exercised by CLI smoke tests.

### 9. Telemetry and crash regression

- Inspect DEV DebugView/Cloud Logging around the recorded times. Expect attempted→created; backend fcm_submitted (acceptance/skipped/error, not delivery); opened/viewed; accepted; match_started; match_completed. Cancel/expiry/failure paths should have their corresponding controlled result/source.
- Client and backend observations are separate; do not sum them as exact invitation counts. A server-active game is not proof of a first played move.
- Check parameters:flavour, environment=dev, SDK version, tournament_id, stage/outcome/reason/type/source. No UID/nickname/email/token/exception text added to analytics.
- With analytics denied or Global13–17 protections, optional invitation events must not be collected. Do not expect exact event parity with consenting adult profiles.
- Background/foreground the tournament-start dialog and recreate its host. No BadToken crash or duplicate shown reminder. Look in Crashlytics for the test build; absence in a small sample is not a stability guarantee.

Record each case PASS/FAIL/PENDING, device/build/time, observed UI and authoritative invitation/match state. Repeat for both flavours. Device push delivery, live notification focus, live Auth/Terms return and physical process recreation remain unverified until this procedure is executed.
