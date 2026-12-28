# Bangladesh UMP Everywhere — production activation and verification

## Authorization and result

The owner accepted the English-only form and explicitly authorized activating
Everywhere for Bangladesh PROD, retaining Global's configuration and existing
refusals. This supersedes the earlier DEV-only authorization in the
[prototype report](BD_UMP_EVERYWHERE_DEV_2026-12-27.md).

The new message was published in AdMob and its saved settings reopened for
read-back verification. The UI showed27 December2026 as the last-modified date;
it did not expose a precise server publish timestamp. Follow-up device verification
began at2026-12-28T10:54:02Z. Do not equate that observation time with publication.

| Application | AdMob App ID | Published message | Geography |
| --- | --- | --- | --- |
| Global | `ca-app-pub-9113152787055223~3266191463` | Soccer 2 GDPR Consent | EEA, UK and Switzerland; Everywhere remains off |
| Bangladesh PROD | `ca-app-pub-9113152787055223~6764582760` | Gridline Soccer Bangladesh PROD - Everywhere - English | Everywhere |
| Isolated Bangladesh DEV test entry | `ca-app-pub-9113152787055223~4743485661` | BD DEV ONLY - Everywhere consent verification | Everywhere; unchanged |

Production BD message settings: English(en), Consent on, Manage options on,
Do not consent on for all regions including Everywhere else, close-as-refusal
off. Existing BD privacy policy URL retained. Default purpose/vendor disclosures
were retained; no account-wide consent-mode, vendor or ad-partner settings changed.

## Separating BD without changing Global's behavior

The original published Soccer 2 GDPR Consent message served both market App IDs.
The new BD-only message was fully prepared and saved before changing assignments.
An initial publication attempt reported an existing published message; automatic
replacement was cancelled to avoid affecting the shared Global message.

Only the BD checkbox was removed from the original message; Global remained
selected. That assignment change was published, then the prepared BD-only message
was published. The original message's last-modified date changed because of the
BD detachment, **not** because Global's content, scope or controls were changed.
The two commits to AdMob were separate operations, not an atomic switch; no
zero-duration transition guarantee is claimed.

Final read-back confirmed:

- All three messages Published, each assigned to its intended application.
- Global retained its original heading/body, English, Consent/Do not consent/
  Manage options, close option off and EEA/UK/Switzerland selected.
- BD PROD retained English, its three controls and Everywhere selected.
- No changes to the isolated DEV message or account-wide consent switches.

No Android release, backend deployment, version change, Firebase PROD data write,
Google Ads campaign/budget/conversion change or notification was performed.
The existing production BD App ID already references AdMob; the change is served
remotely. AdMob warns publication may take up to an hour to reach devices.

## Refusal preservation

No production user's local storage, UMP record or consent preference was reset or
cleared. No blanket advertising grant was introduced. Runtime consent handling
and age protections are unchanged. Existing explicit UMP denials take precedence
over the storage-only NOT_REQUIRED fallback in ConsentUtils; retained TCF refusal
also blocks that fallback. Any future grant must result from a user's choice.
UMP may decide a form is required again; re-prompting is not permission and must
not be reported as a successful grant.

Previous physical DEV tests, including the verified Bangladesh-IP VPN path,
confirmed returning refusal and withdrawal persistence. That evidence does not
prove every production installation's state or successful Google Ads matching.

### Follow-up no-reset check on SM-A505FN

At2026-12-28T10:54:02Z the existing BD DEV fixture retained UMP2224, all four
denials and Measurement disabled. A standard signed DEV debug APK78 was installed
in place **without clearing data**. Packaged manifest confirmed production BD
AdMob App ID6764582760, while packaged Google-services resources confirmed
`soccer-dev-1744877837` / DEV Firebase App ID. This allows checking the published
AdMob message without installing a Firebase PROD build or generating PROD events.

The in-place replacement retained UMP2224, TCF refusal and stored denials. Initial
verification was paused because the phone was locked; diagnostics were restored
while waiting. The owner subsequently unlocked it and left BD DEV on the menu.

**PASS — final refresh completed28 December2026, 11:56:21–25Z
(12:56:21–25 Europe/Warsaw).** Device identity was rechecked as SM-A505FN. Before
the cold start, UMP2224 and TCF00000000000 were present, Measurement disabled.
No reset, clear-data, consent write or choice interaction was performed.

Actual current-process SDK evidence after the normal cold-start UMP request:

| Observation | Result |
| --- | --- |
| UMP refresh | Success at12:56:21.978; form available=true |
| Stored UMP result |2224 retained; three advertiser choices explicitly denied |
| ANALYTICS_STORAGE |SDK API denied at12:56:22.440 |
| AD_STORAGE |SDK API denied at12:56:22.440 |
| AD_USER_DATA |SDK API denied at12:56:22.442 and22.452 |
| AD_PERSONALIZATION |SDK `_npa=1` at12:56:22.444 and22.452 |
| Collection |App consent callback collection=false; SDK measurement enabled=false |
| Identifier/events |SDK reported no app-instance ID while Analytics storage denied and event not sent while collection disabled |
| Automatic form display |Form loaded at12:56:23.849, existing decision recognized: consent not required; menu remained visible |

Post-refresh whitelisted preferences were unchanged: UMP2224, explicit TCF refusal,
personalisation=false, collection=false and advertiser-data denial. This confirms
the tested returning installation did not silently gain consent when it refreshed
against the published production BD AdMob configuration. It is not a census of
all production devices or Google Ads attribution verification. Measurement SDK
initialization itself occurred in disabled state; do not describe it as absent.

The phone retains the standard DEV APK with Firebase DEV and production BD AdMob
App ID; no data was cleared. Temporary FA verbosity restored afterward to empty,
Analytics debug app.none., pre-existing FA-SVC VERBOSE. No production data was
changed by this device verification.

## Measurement follow-up

Treat the publication/propagation interval as a transition, not a clean before/
after attribution boundary. Exact server timestamp is unavailable from the UI
used; preserve that limitation rather than inventing one. For daily comparisons,
keep27–28 December separate from established baseline days unless a more precise
change timestamp is recovered. Verify genuine production consent, identifiable
first_open/first_win and GA4/Ads attribution separately after propagation and
normal reporting delays. Do not synthesize installs/clicks/conversions or infer
attribution success from this configuration change alone.

The owner subsequently authorized committing and pushing the complete investigation,
test results and production activation documentation to dev.

References:

- [AdMob message creation and geographic targeting](https://support.google.com/admob/answer/10113207)
- [Edit/format message settings](https://support.google.com/admob/answer/10114015)
- [UMP lifecycle and stored consent refresh](https://developers.google.com/admob/android/privacy)
