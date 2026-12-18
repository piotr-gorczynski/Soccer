# Bangladesh ERROR_INVALID_CERT_HASH investigation — 15 December 2026

## Result

The recorded BD Play certificate and local release certificate are accepted by
PROD Firebase Auth. The separately confirmed missing DEV release certificate was
subsequently repaired with owner approval; release and debug now validate HTTP200.
The remote production failures are not yet attributed to a specific APK signer.
Only DEV Bangladesh certificate registration changed in the authorized follow-up.
No TEST/PROD configuration, production data or authentication accounts changed.
Historical PROD issue priority: **low-priority monitoring**, superseding P0.

## Production errors

BigQuery daily exports, 15 November–14 December, BD `sign_up_error` with
`code=ERROR_INVALID_CERT_HASH`:

| Version | Date | Events | Identifiable installations within group | Android | install_source |
|---|---|---:|---:|---|---|
| 17.31-BD | 28 November | 3 | 1 | 11 | manual_install |
| 17.36-BD | 13 December | 2 | 1 | 11 | manual_install |

Follow-up origin review confirms two distinct installation IDs. Brand and marketing
model are null, but hardware model is sdk_gphone_arm64 on both. Both approximately
seven-minute US/en-US sessions explored all five decline reasons and anonymous
onboarding; they are likely automated test activity, operator unconfirmed, not
confirmed Samsung owner tests or confirmed genuine-player failures. No Play-labelled
installation appears in this error query; this does not prove absence of unmeasured
failures. See the [five-event origin review](BD_CERT_ERROR_ORIGIN_REVIEW_2026-12-15.md).

## Signing and OAuth comparison

Package: `piotr_gorczynski.soccer2.bd`.

Registration state before the authorized DEV repair:

| Certificate | SHA-1 | PROD registered | DEV registered |
|---|---|---|---|
| BD Play, recorded from Play on 9 November | `94a9a24a56ccc3e50b295fcff2d44093cdddfdcf` | Yes | No |
| Local release/upload | `68d65ddbca91c1ac1359fd8da656caf63ea32f3d` | Yes | No |
| Local debug | `8da652889d39bf993165895ae478ec9f716ae491` | Yes | Yes |

The current Play signing screen's Digital Asset Links SHA-256 is
`451ad58133f68d4c51e2c37e8ee2d3952ca08160c258023e8dd11c513eda5002`.
It matches the BD Play SHA-256 in the repository registration script and PROD
Firebase. Do not confuse this with the Global Play key or the upload key.

Play now displays quantum-ready signing at 0% install base and a previous key at
100%. Browser certificate download/clipboard extraction was unavailable. On
16 December the owner supplied both fingerprints from the previous-key section:
SHA-1 `94a9a24a56ccc3e50b295fcff2d44093cdddfdcf`, SHA-256
`451ad58133f68d4c51e2c37e8ee2d3952ca08160c258023e8dd11c513eda5002`.
These exactly match the recorded BD Play certificate. Fresh read-only PROD
Firebase reads confirmed both registered; the BD Android OAuth client
`249008569891-581df8r507p7jsnglip8jmvistj60pac.apps.googleusercontent.com`
matches this package/SHA-1. Public Firebase Auth certificate validation returned
HTTP200. The previous-key fingerprint comparison is complete, using owner-supplied
Play fingerprints rather than an independently downloaded DER file. The new
quantum-ready certificates were not independently verified. No API was enabled,
permissions expanded or PROD/TEST configuration changed.

Live PROD Firebase SDK configuration contains Android OAuth clients for BD Play
`94a9…`, upload `68d6…` and Global Play `57ac…`; no Android OAuth client for debug
`8da6…` appears in that response. DEV SDK configuration contains no OAuth clients.
Local ignored google-services files also contain empty OAuth client lists.
This alone is not established as the cause: the app uses Firebase
`OAuthProvider("google.com")`, not native Credential Manager/default_web_client_id.

Google provider is enabled on PROD, TEST and DEV, using the same web client in
project 690882718361. A legacy getProjects call explicitly passing that web client
returns `INVALID_OAUTH_CLIENT_ID : Client does not match API key` in PROD and DEV.
This is a distinct check/error from the observed certificate error and is not an
end-to-end provider login test. Do not replace the shared provider configuration
solely on this result; its cross-project configuration/redirects require review
before any migration. Existing successful physical provider tests are not invalidated.

API key metadata: identitytoolkit and securetoken services are allowed; Android
restriction allowedApplications is empty. No missing per-certificate API-key
allowlist was found. No key strings, tokens or client secrets were printed.

## Direct read-only Firebase Auth certificate checks (before DEV repair)

Official `GET https://identitytoolkit.googleapis.com/v1/projects`, using each
environment's configured API key in memory, `androidPackageName` and `sha1Cert`:

| Environment | BD Play recorded | Local release/upload | Debug |
|---|---|---|---|
| PROD | HTTP 200 | HTTP 200 | HTTP 200 |
| DEV | HTTP 400 INVALID_CERT_HASH | HTTP 400 INVALID_CERT_HASH | HTTP 200 |

This validates the public Auth configuration check, not successful user login.

## Applied and verified DEV repair

`gcp/cloud-build/repair_bd_dev_certificates.py` is deliberately separate from the
existing production Play registration workflow. Fixed DEV project/app/package;
no caller-supplied target, deletions, OAuth changes or PROD writes. Registers only
the verified local release/debug signing fingerprints when explicitly applied.
Default is read-only. The authorized repair added the three previously missing
entries: release SHA-1, release SHA-256 and debug SHA-256. Final dry-run confirms
no missing certificates. Both DEV release/debug Auth config checks now return
HTTP200. Five repair tests pass, including independently verified persistence
after a partial API error. TEST and PROD read-back certificate sets are unchanged.

From repository root:

```powershell
python gcp/cloud-build/repair_bd_dev_certificates.py
# Applied once with owner authorization; idempotent on subsequent runs:
python gcp/cloud-build/repair_bd_dev_certificates.py --apply
```

The public configuration checks passed after applying on DEV. A genuine Google
login using a locally release-signed BD DEV APK remains a separate live test. A debug-only login is insufficient
to verify the missing release certificate. This does not require backend deployment
or version bump. Do not add unknown production APK signatures to bypass validation.

## Remaining production diagnosis

The previous-key fingerprint comparison is complete as of 16 December. Obtain
the affected APK's actual signer or sanitized device-side signing diagnostic
before claiming the historical errors' root cause.
FirebaseAuthManager already logs public SHA-1/SHA-256 locally on this failure;
those hashes are not included in the observed GA4 events. Do not infer the remote
signature from a different local APK. A genuine Play-installed BD Google login
and exact signer comparison remain necessary to close the production issue.

## Official references

- [Firebase Google authentication setup](https://firebase.google.com/docs/auth/android/google-signin)
- [Play signing versus upload certificates](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)
- [Public Auth configuration certificate/client validation](https://docs.cloud.google.com/identity-platform/docs/reference/rest/v1/TopLevel/getProjects)
- [Generated APK signing metadata](https://developers.google.com/android-publisher/api-ref/rest/v3/generatedapks/list)
