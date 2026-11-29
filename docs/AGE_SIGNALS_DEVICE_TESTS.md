# Controlled Age Signals device tests

Use only DEV Global debug on the adult test handset SM-A505FN (ADB serial omitted).
Do not run these commands on the supervised child's installation or a production device.

`src/debug` contains the test Activity and FakeAgeSignalsManager factory.
`src/release` contains a separate factory that always creates the real Play client;
the test Activity is declared only in the debug manifest. DEV/Global checks also
prevent the test entry from changing other debug environment/market combinations.

Start a scenario after force-stopping the app, for example:

```powershell
adb -s YOUR_DEVICE_SERIAL shell am force-stop piotr_gorczynski.soccer2
adb -s YOUR_DEVICE_SERIAL shell am start -n piotr_gorczynski.soccer2/.AgeSignalsTestActivity --es scenario under13
```

The entry displays `DEBUG SIMULATION`, saves the prior local age declaration once,
and resets only that local declaration for each controlled scenario. It does not
clear app data, sign out, modify the Google account or change real Play responses.
Scenario state survives process restart for reproducibility. It must be removed
after testing.

| Scenario | Expected result |
|---|---|
| under13 | No entry, Close only; remains blocked after restart |
| teen13 / teen16 | Local declaration with adult option disabled; eligible teen may enter, no ads/optional Analytics |
| adult | Eligible local declaration; existing adult consent still required |
| optional | Neutral local declaration, no preselection, Continue disabled |
| mandatory_not_shared / mandatory_verify | Play verification/sharing guidance, Retry, Open Play, Close; no local age bypass |
| pending / declined | Parent-review guidance; no local age bypass |
| approved | Eligible teen path |
| network | Controlled failure and Retry; no access |
| timeout | No client callback; the real ViewModel reaches failure after 30 seconds |

After testing, use scenario `real`, then force-stop and relaunch. This restores
the original local declaration, removes the simulation preferences and uses the
real service. The original consent selection must remain unchanged throughout.

These are SDK-simulated integration tests, not real age verification or parental
approval. Real Play testing and the supervised under-13 restart check are recorded
separately in GLOBAL_AGE_PROTECTION.md.

## Results — 27 November 2026, SM-A505FN

DEV Global debug 17.32/code 68 updated the existing debug installation without
uninstalling or clearing account data. Observed device results:

- under13: unavailable message and Close only.
- teen13 and teen16: no preselection; adult choice disabled; Continue disabled
  until a choice; selecting 13–17 reaches Menu. teen16 persists across process
  restart and opens GameActivity for Android practice.
- teen privacy: measurement_enabled and measurement_enabled_from_api are false,
  consent_settings G100; Firebase logs explicitly say events are not sent because
  measurement is disabled. No fatal marker observed in the inspected processes.
  This is not a complete network traffic audit or proof about every ad SDK call.
- mandatory_not_shared and mandatory_verify: verification/sharing message,
  Retry/Open Play/Close, without local declaration choices.
- pending and declined: parent-review guidance, without local declaration choices.
- network: controlled failure with Retry/Close, without access.
- adult: adult choice enabled, local Continue reaches Menu; existing lack of
  consent remains respected (measurement flags false, consent G100). No consent
  grant was added during this run.
- approved: teen path can continue to Menu, adult choice remains disabled.
- optional: neutral unselected declaration with Continue disabled.

Cleanup verified: simulation preferences empty; original TEEN declaration restored;
Menu visible; real Google Play feature/access service callbacks completed again.
The supervised SM-A405FN was not modified during these tests.

Automated: 19 tests passed, zero failures/errors (3 debug factory scenarios groups,
6 Activity tests, 10 Play client tests). Release manifest generation succeeded;
AgeSignalsTestActivity is absent from its merged manifest. Source-set separation
ensures the release factory uses the real client; no new release AAB was built here.

Not live-verified: Google SHARED age bounds, actual mandatory-region verification,
real parental approval/revocation. The results above are explicitly simulated.

## Follow-up: stale consent, restored entry and timeout — 27 November

- Added an unresolved debug-client scenario to exercise the production ViewModel's
  actual 30-second timeout on SM-A505FN. Checking UI transitioned to the controlled
  error with Try again/Close; no Menu access. Try again returned to Checking UI.
- During timeout, Firebase measurement_enabled remained false and consent G100.
- Focused automated run: 39 passed, zero failures/errors. Includes stored-adult
  declaration with unresolved Play access overriding prior enabled collection;
  restrictive age bands; cached-ad denial for teens; restored BaseActivity routing
  to the age gate; notification-entry routing before Auth/conversation access;
  timeout and late-callback guards; existing notification and Activity regression.
- Opened the real adult UMP form but did not grant consent. A user confirmation was
  requested because it is actual consent involving advertising partners; none was
  received during this run. The physical upgrade-from-granted-UMP scenario remains
  untested in this run, rather than being inferred from mocked tests.
- No new consent grant, account sign-out or app-data reset occurred. Restored the
  original TEEN declaration and removed the simulation preferences again.

## Physical follow-up with actual UMP consent — 27 November

The user subsequently explicitly authorized the temporary real UMP consent test.
On adult test handset SM-A505FN, using DEV Global debug:

1. Simulated adult eligibility, selected 18+, opened Settings and the actual UMP
   form, and selected Consent. Firebase measurement flags became true, consent G111.
2. Restarted into the debug unresolved/timeout scenario without removing the saved
   UMP purpose consent. Once the checking screen was visible, measurement flags
   were false and consent G100; UMP storage purpose consent remained granted.
3. Simulated shared 13–15, selected 13–17 and entered Menu. Measurement flags
   remained false / G100 while UMP storage consent remained granted.
4. Returned through the adult scenario to Settings, selected Do not consent in
   the actual UMP form, and verified UMP storage consent denied, measurement false,
   G100. Disabled simulation and restored the original TEEN declaration.

Startup caveat: immediately after launching the unresolved scenario, an on-disk
preference read still showed the prior true/G111 values before app initialization
completed. The same process log contains an initial 'App measurement collection
enabled' message followed by setAnalyticsCollectionEnabled(false). No event-logging
or uploading messages were found before the first disable in the inspected log.
This verifies steady-state enforcement, not absence of every startup/network race.
Do not report a full startup traffic audit or a production upgrade from 17.31 as
completed on the strength of this same-build scenario test.

### SDK startup log inspection

The retained test-process log establishes this order on 27 November:

- 21:05:20.966: `App measurement collection enabled`.
- 21:05:21.093: `Setting app measurement enabled (FE): false`.
- 21:05:21.122: storage consent denied.
- 21:05:21.795: `Event not sent since app measurement is disabled`.

The enabled-to-disabled interval is 127 ms. No event-logging/upload entries or
upload-request/scheduling indicators were found before disable in that process log.
Firebase documentation states setAnalyticsCollectionEnabled persists across app
executions and overrides the manifest default. Application.onCreate executes after
the initialization provider, explaining why a saved adult enabled state can be
observed first. No data transmission was proven, but a strict pre-age-check
startup guarantee has not been established. Review startup initialization before
claiming that default-disabled manifest metadata alone closes this upgrade case.

https://developers.google.com/tag-platform/security/guides/app-consent?consentmode=basic&platform=android

## Startup initialization fix and retest — 27 November

Global now removes the eager AnalyticsConnectorRegistrar metadata and routes direct
SDK requests through AnalyticsRuntime. Unknown/teen processes do not instantiate
Measurement merely to disable it. Already-created SDK instances are disabled and
have identity cleared when eligibility/consent is withdrawn. Bangladesh retains
its registrar and original SDK access. Firebase core services are not removed.

Trade-off: the automatic Analytics connector is absent throughout Global, including
for adults. Analytics-derived Crashlytics breadcrumbs and Analytics-backed experiment
integration are therefore unavailable; direct app Analytics and standalone crash
diagnostics remain. This choice must not be described as all Firebase integrations
being unchanged.

Physical upgrade test on SM-A505FN:

- Before replacement: actual UMP Consent on the previous debug APK; SDK flags true,
  consent G111. Force-stopped and updated with adb install -r, preserving app data.
- New APK, unresolved scenario: checking UI visible, prior UMP purpose consent still
  granted, zero Measurement initialized/collection-enabled markers, zero Measurement
  Dynamite module-load markers, zero authorization markers, zero fatal markers in
  the inspected process. Persisted SDK preferences need not change when no SDK runs.
- New APK, teen13 scenario, selected 13–17 and entered Menu: zero Measurement init
  and authorization markers in that process, no fatal markers observed.
- Adult control: zero Measurement initialization before adult selection. After 18+
  selection, authorization logged at 21:33:00.884, collection enabled at 21:33:01.357,
  Measurement initialized at 21:33:01.368; true/G111 flags and an event-logging marker.
- GA4 DEV Realtime query did not independently establish the new upload: only an
  older session_start (28 minutes ago) was visible. Do not call that a new-event proof.
- Cleanup: actual UMP Do not consent restored false/G100; simulation cleared and
  original TEEN declaration restored. No production publication or backend mutation.

Automated corrected run: Global 37 passed/1 skipped, Bangladesh 27 passed/11 skipped,
zero failures/errors. The initial run detected identity-clearing regressions, fixed
by accessing an existing instance without starting a new one. Tests verify no cold
initialization, adult eligibility+consent, withdrawal, identity and BD regression.
Manifest inspection: Global registrar absent, BD registrar present; both core
FirebaseInitProvider declarations retained.

These checks address the observed foreground startup race. They are not a complete
network traffic audit or real Google SHARED/parental approval validation.
