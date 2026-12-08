package piotr_gorczynski.soccer2;

final class InvitationAvailability {
    static boolean active(String status) { return "active".equals(status) || "playing".equals(status); }
    static boolean canInvite(String status, boolean unavailable) { return !unavailable && "scheduled".equals(status); }
    static int explanation(String status, String presence, boolean unavailable) {
        if (unavailable) return R.string.account_no_longer_available;
        if (active(status)) return R.string.invite_match_active;
        if ("completed".equals(status)) return R.string.invite_match_completed;
        if (!"scheduled".equals(status)) return R.string.invite_no_longer_available;
        if ("online".equals(presence)) return R.string.invite_online_hint;
        if ("offline".equals(presence) || "active".equals(presence)) return R.string.invite_offline_hint;
        return R.string.invite_unknown_hint;
    }
}
