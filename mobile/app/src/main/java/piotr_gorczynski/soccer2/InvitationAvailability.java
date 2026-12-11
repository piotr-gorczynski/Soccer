package piotr_gorczynski.soccer2;

final class InvitationAvailability {
    static boolean active(String status) { return "active".equals(status) || "playing".equals(status); }
    static boolean canInvite(String status, String presence, boolean pushAvailable, boolean unavailable) {
        return !unavailable && "scheduled".equals(status) && ("online".equals(presence) || pushAvailable);
    }
    static boolean pushAvailable(String installationId, String token, String error) {
        if ("NotRegistered".equals(error) || "InvalidRegistration".equals(error)
                || "messaging/registration-token-not-registered".equals(error)
                || "messaging/installation-id-not-registered".equals(error)
                || "messaging/invalid-registration-token".equals(error)) return false;
        return (installationId != null && !installationId.trim().isEmpty())
                || (token != null && !token.trim().isEmpty());
    }
    static int explanation(String status, String presence, boolean pushAvailable, boolean unavailable) {
        if (unavailable) return R.string.account_no_longer_available;
        if (active(status)) return R.string.invite_match_active;
        if ("completed".equals(status)) return R.string.invite_match_completed;
        if (!"scheduled".equals(status)) return R.string.invite_no_longer_available;
        if (!"online".equals(presence) && !pushAvailable) return R.string.invite_opponent_unreachable;
        if ("online".equals(presence)) return R.string.invite_online_hint;
        if ("offline".equals(presence) || "active".equals(presence)) return R.string.invite_offline_hint;
        return R.string.invite_unknown_hint;
    }
}
