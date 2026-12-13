package piotr_gorczynski.soccer2;

import android.content.Context;
import com.google.firebase.analytics.FirebaseAnalytics;

/** Firebase initialization is independent of permission to collect Analytics. */
final class AnalyticsRuntime {
    private static FirebaseAnalytics globalInstance;
    private static boolean consentUpdated;
    private AnalyticsRuntime() {}

    static synchronized FirebaseAnalytics forConsent(Context context, boolean mayInitialize) {
        if (globalInstance == null && mayInitialize && consentUpdated
                && GlobalAgePolicy.allowsOptionalCollection(context)) {
            android.util.Log.d("TAG_Soccer", "Analytics initialization authorized");
            globalInstance = FirebaseAnalytics.getInstance(context);
        }
        return globalInstance;
    }

    static synchronized void consentInfoUpdated() { consentUpdated = true; }
    static synchronized boolean hasCurrentConsentInfo() { return consentUpdated; }

    static FirebaseAnalytics forEvents(Context context) {
        if (!hasCurrentConsentInfo() || !GlobalAgePolicy.allowsOptionalCollection(context)
                || !ConsentUtils.hasUmpConsent(context) || !ConsentUtils.isAnalyticsAllowed(context)) return null;
        return forConsent(context, true);
    }
}
