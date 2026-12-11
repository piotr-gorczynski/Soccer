package piotr_gorczynski.soccer2;

import com.google.firebase.functions.FirebaseFunctionsException;
import java.util.Map;
import java.util.Set;

final class InvitationErrors {
    private InvitationErrors() {}
    static final Set<String> REASONS = Set.of("none", "unknown", "network", "timeout", "temporary_failure",
            "authentication_required", "opponent_unreachable", "opponent_unavailable", "account_unavailable", "invites_blocked", "opponent_playing",
            "opponent_busy", "match_already_active", "match_already_completed", "invitation_pending",
            "invitation_expired", "invitation_cancelled", "invitation_missing", "tournament_not_running",
            "tournament_not_found", "invalid_match_state", "not_participant", "not_match_player",
            "invalid_invitation", "invalid_opponent", "player_blocked", "not_recipient", "not_invitation_party", "not_expired");
    static String reason(Throwable error) {
        if (error instanceof FirebaseFunctionsException failure) {
            if (failure.getDetails() instanceof Map<?, ?> details && details.get("reason") instanceof String value
                    && REASONS.contains(value)) return value;
            String message = String.valueOf(failure.getMessage());
            if (message.startsWith("tournament_not_running:")) return "tournament_not_running";
            if (message.startsWith("tournament_match_already_completed:") || message.equals("match_already_completed")) return "match_already_completed";
            if (message.equals("sender_busy")) return "invitation_pending";
            if (message.equals("target_busy")) return "opponent_busy";
            if (message.equals("User account no longer available")) return "opponent_unavailable";
            if (message.equals("invites_blocked") || message.endsWith(" blocked invites")) return "invites_blocked";
            if (message.equals("Invitation has expired")) return "invitation_expired";
            return switch (failure.getCode()) {
                case UNAVAILABLE -> "network";
                case DEADLINE_EXCEEDED -> "timeout";
                case UNAUTHENTICATED -> "authentication_required";
                default -> "temporary_failure";
            };
        }
        return "temporary_failure";
    }
    static int message(String reason) {
        return switch (reason) {
            case "match_already_active" -> R.string.invite_match_active;
            case "match_already_completed" -> R.string.invite_match_completed;
            case "opponent_playing", "opponent_busy" -> R.string.target_player_busy;
            case "opponent_unreachable" -> R.string.invite_opponent_unreachable;
            case "invites_blocked" -> R.string.user_blocked_invites;
            case "opponent_unavailable", "account_unavailable", "player_blocked" -> R.string.account_no_longer_available;
            case "invitation_pending" -> R.string.invite_already_sent;
            case "invitation_expired" -> R.string.invite_expired;
            case "invitation_cancelled" -> R.string.invite_was_cancelled;
            case "authentication_required" -> R.string.please_log_in_to_continue;
            case "timeout" -> R.string.invite_send_uncertain;
            case "network", "temporary_failure" -> R.string.invite_connection_retry;
            case "tournament_not_running" -> R.string.invite_tournament_closed;
            default -> R.string.invite_no_longer_available;
        };
    }
}
