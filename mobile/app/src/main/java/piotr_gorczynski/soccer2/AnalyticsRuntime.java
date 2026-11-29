package piotr_gorczynski.soccer2;

import android.content.Context;
import com.google.firebase.analytics.FirebaseAnalytics;

/** Global must not instantiate Measurement merely to turn it off after a cold start. */
final class AnalyticsRuntime {
    private static FirebaseAnalytics globalInstance;
    private AnalyticsRuntime() {}

    static synchronized FirebaseAnalytics forConsent(Context context, boolean mayInitialize) {
        if (!GlobalAgePolicy.applies()) return FirebaseAnalytics.getInstance(context);
        if (globalInstance == null && mayInitialize && GlobalAgePolicy.allowsOptionalCollection(context)) {
            android.util.Log.d("TAG_Soccer", "Global Analytics initialization authorized");
            globalInstance = FirebaseAnalytics.getInstance(context);
        }
        return globalInstance;
    }

    static FirebaseAnalytics forEvents(Context context) {
        if (GlobalAgePolicy.applies() && (!GlobalAgePolicy.allowsOptionalCollection(context)
                || !ConsentUtils.hasUmpConsent(context) || !ConsentUtils.isAnalyticsAllowed(context))) return null;
        return forConsent(context, true);
    }
}
