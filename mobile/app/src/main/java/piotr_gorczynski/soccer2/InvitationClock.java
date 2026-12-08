package piotr_gorczynski.soccer2;

/** Deadline anchored to server time and elapsedRealtime, never the device wall clock. */
final class InvitationClock {
    private long remaining, observedAt;
    void synchronize(long expiresAt, long serverNow, long elapsedNow) {
        remaining = Math.max(0, expiresAt - serverNow); observedAt = elapsedNow;
    }
    long remaining(long elapsedNow) { return Math.max(0, remaining - Math.max(0, elapsedNow - observedAt)); }
    static String format(long remaining) {
        long seconds = Math.max(0, (remaining + 999) / 1000);
        return String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }
}
