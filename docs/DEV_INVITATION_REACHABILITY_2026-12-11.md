# Invitation reachability correction (DEV)

Both Android flavours use the same rule for scheduled tournament fixtures:
Invite is enabled only for an available account which is online, or has a usable
push registration. Last seen is not online. Missing/failed profile reads do not
make an offline opponent reachable. Existing active/completed match restrictions
and account/block checks remain in force.

The existing profile and presence listeners refresh the button as either changes.
The click handler rechecks the cached state. No new public token field is added.

The createInvite callable independently checks the recipient profile in its
Firestore transaction. Without a usable push target it reads server-side RTDB
status and requires `state=online`. Client-supplied reachability is ignored.
The check also applies to friendly invitations. Accepting an existing invitation
does not require push registration. A failed presence read fails closed.

Usable push means a nonblank fcmInstallationId or fcmToken, without a recognized
permanent invalid-registration error. It establishes registration availability,
not confirmed delivery or proof that the app is installed.

Controlled rejection: `opponent_unreachable`. UI text:
“This player cannot receive invitations right now.” Translated across all app
languages. No raw push targets or exception text are added to diagnostics.

Deployment required later: existing trigger 350 (createInvite), from the intended
remote branch to the matching environment. No index change or acceptInvite
deployment is required for this correction. Android UI requires a new build.
This document does not record a cloud deployment or physical-device verification.

Validation: 35 backend lifecycle/background tests passed. Translation audit reports
zero missing keys/pairs for Global and Bangladesh. Focused Android validation uses
InvitationReliabilityTest and MatchAdapterTest in each DEV flavour. An initial
multi-task Gradle invocation applied the test filter only to the last task and
started the unrelated Global suite; that run was interrupted after failures in
account/analytics tests and SDK configuration. It is not a full-suite pass.

Focused Android results: Global 21/21 passed; Bangladesh 21/21 passed.
