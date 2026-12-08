package piotr_gorczynski.soccer2;

import android.content.Context;
import android.os.Bundle;
import java.util.Set;

/** Fixed vocabulary only; never records account fields or exception messages. */
final class InvitationDiagnostics {
    private static final Set<String> STAGES = Set.of("attempted", "created", "opened", "viewed", "accepted", "cancelled", "expired", "failed", "match_started", "match_completed");
    static void record(Context context, String tournamentId, String stage, String outcome, String reason, String source) {
        if (!STAGES.contains(stage) || !GlobalAgePolicy.allowsOptionalCollection(context)
                || !ConsentUtils.hasUmpConsent(context) || !ConsentUtils.isAnalyticsAllowed(context)) return;
        try {
            var analytics = AnalyticsRuntime.forEvents(context);
            if (analytics == null) return;
            Bundle values = new Bundle();
            values.putString("stage", stage);
            values.putString("outcome", Set.of("submit", "success", "failure", "shown").contains(outcome) ? outcome : "failure");
            values.putString("reason", InvitationErrors.REASONS.contains(reason) ? reason : "unknown");
            values.putString("invitation_type", TournamentPromotion.validId(tournamentId) ? "tournament" : "friendly");
            if (TournamentPromotion.validId(tournamentId)) values.putString("tournament_id", tournamentId);
            values.putString("cancellation_source", Set.of("back", "button", "timer", "notification", "list").contains(source) ? source : "none");
            analytics.logEvent("invitation_lifecycle", values);
        } catch (RuntimeException ignored) { /* Telemetry cannot break a match. */ }
    }
}
