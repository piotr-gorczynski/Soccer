package piotr_gorczynski.soccer2;

import android.content.Context;

/** Local age declaration only. Never export this preference to analytics or advertising SDKs.
 * A local declaration cannot bypass the process-local Play access check.
 */
final class GlobalAgePolicy {
    enum Band { UNKNOWN, UNDER_13, TEEN, ADULT }
    private static final String PREFS = "global_age_policy_v1";
    private static final String BAND = "declared_band";

    private GlobalAgePolicy() {}

    static boolean applies() { return "global".equals(BuildConfig.FLAVOR_market); }

    static Band band(Context context) {
        try {
            return Band.valueOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString(BAND, Band.UNKNOWN.name()));
        } catch (IllegalArgumentException error) {
            return Band.UNKNOWN;
        }
    }

    static void declare(Context context, Band band) {
        // No date of birth, account ID, country or Play age signal is stored here.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(BAND, band.name()).apply();
    }

    static boolean canEnter(Context context) {
        return !applies() || (PlayAgeAccess.approved()
                && (band(context) == Band.TEEN || band(context) == Band.ADULT));
    }

    static boolean allowsOptionalCollection(Context context) {
        return !applies() || (PlayAgeAccess.approved() && band(context) == Band.ADULT);
    }
}
