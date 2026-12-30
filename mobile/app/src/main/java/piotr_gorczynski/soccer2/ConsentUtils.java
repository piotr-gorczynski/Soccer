package piotr_gorczynski.soccer2;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import androidx.preference.PreferenceManager;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.UserMessagingPlatform;
import java.util.EnumMap;
import java.util.Map;

public class ConsentUtils {
    // Documented by Google: ad_storage, ad_user_data, ad_personalization, analytics_storage.
    // 0=not ready, 1=granted, 2=denied, 3=not applicable, 4=not configured.
    static Boolean umpChoice(String values, int index) {
        if (values == null || values.isEmpty()) return null;
        if (!values.matches("[0-4]{4}")) return false;
        return switch (values.charAt(index)) {
            case '1' -> true;
            case '0', '2' -> false;
            default -> null; // Neither not-applicable nor not-configured is permission.
        };
    }

    private static SharedPreferences preferences(Context ctx) {
        return PreferenceManager.getDefaultSharedPreferences(ctx);
    }

    private static Boolean umpChoice(Context ctx, int index) {
        return umpChoice(preferences(ctx).getString("UMP_consentModeValues", null), index);
    }

    public static boolean isPersonalisedAllowed(Context ctx) {
        if (!GlobalAgePolicy.allowsOptionalCollection(ctx) || !hasUmpConsent(ctx)) return false;
        Boolean choice = umpChoice(ctx, 2);
        if (choice != null) return choice;
        String purposes = preferences(ctx).getString("IABTCF_PurposeConsents", "");
        // Preserve an existing explicit choice; NOT_REQUIRED alone never personalizes ads.
        return purposes != null && purposes.length() >= 4 && purposes.charAt(3) == '1';
    }

    public static boolean isAnalyticsAllowed(Context ctx) {
        return storageAllowed(ctx, 3, 0);
    }

    static boolean hasStoredAnalyticsGrant(Context ctx) {
        if (GlobalAgePolicy.applies() && GlobalAgePolicy.band(ctx) != GlobalAgePolicy.Band.ADULT) return false;
        Boolean choice = umpChoice(ctx, 3);
        if (choice != null) return choice;
        String purposes = preferences(ctx).getString("IABTCF_PurposeConsents", "");
        return purposes != null && purposes.startsWith("1");
    }

    static boolean isAdStorageAllowed(Context ctx) {
        return storageAllowed(ctx, 0, 3);
    }

    private static boolean storageAllowed(Context ctx, int modeIndex, int legacyPurpose) {
        if (!GlobalAgePolicy.allowsOptionalCollection(ctx) || !hasUmpConsent(ctx)) return false;
        Boolean choice = umpChoice(ctx, modeIndex);
        if (choice != null) return choice;
        String values = preferences(ctx).getString("UMP_consentModeValues", null);
        // Malformed configured data must not accidentally fall through to a grant.
        if (values != null && !values.isEmpty() && !values.matches("[0-4]{4}")) return false;
        String purposes = preferences(ctx).getString("IABTCF_PurposeConsents", "");
        if (purposes != null && !purposes.isEmpty())
            return purposes.length() > legacyPurpose && purposes.charAt(legacyPurpose) == '1';
        // Retain the application's existing storage-only regional fallback. This
        // is not a grant for advertiser user data or personalized advertising.
        return UserMessagingPlatform.getConsentInformation(ctx).getConsentStatus()
                == ConsentInformation.ConsentStatus.NOT_REQUIRED;
    }

    /** Resolved UMP status, not proof that any individual purpose was accepted. */
    public static boolean hasUmpConsent(Context ctx) {
        try {
            int status = UserMessagingPlatform.getConsentInformation(ctx).getConsentStatus();
            return status == ConsentInformation.ConsentStatus.OBTAINED
                    || status == ConsentInformation.ConsentStatus.NOT_REQUIRED;
        } catch (RuntimeException error) {
            Log.w("TAG_Soccer", "UMP consent status unavailable");
            return false;
        }
    }

    /** Call only from successful UMP update/form callbacks, never from a network failure. */
    static void onUmpConsentUpdated(Context ctx) {
        AnalyticsRuntime.consentInfoUpdated();
        updateFirebaseAnalyticsConsent(ctx);
        PushTelemetry.flushDeferred(ctx);
    }

    static Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> consentMap(
            Context ctx, boolean analyticsAllowed, boolean adStorageAllowed) {
        Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> result =
                new EnumMap<>(FirebaseAnalytics.ConsentType.class);
        result.put(FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, status(analyticsAllowed));
        result.put(FirebaseAnalytics.ConsentType.AD_STORAGE, status(adStorageAllowed));
        // Apply only explicit, supported advertiser choices. Outside UMP's scope,
        // retain denied manifest defaults / previously stored explicit decisions.
        for (var entry : Map.of(FirebaseAnalytics.ConsentType.AD_USER_DATA, 1,
                FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, 2).entrySet()) {
            Boolean choice = umpChoice(ctx, entry.getValue());
            if (choice != null && hasUmpConsent(ctx)) result.put(entry.getKey(), status(choice));
        }
        return result;
    }

    private static FirebaseAnalytics.ConsentStatus status(boolean granted) {
        return granted ? FirebaseAnalytics.ConsentStatus.GRANTED : FirebaseAnalytics.ConsentStatus.DENIED;
    }

    public static void updateFirebaseAnalyticsConsent(Context ctx) {
        if (!GlobalAgePolicy.allowsOptionalCollection(ctx)) {
            FirebaseAnalytics sdk = AnalyticsRuntime.forConsent(ctx, false);
            if (sdk != null) {
                sdk.setAnalyticsCollectionEnabled(false);
                sdk.setUserId(null);
                sdk.setConsent(Map.of(
                        FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, status(false),
                        FirebaseAnalytics.ConsentType.AD_STORAGE, status(false),
                        FirebaseAnalytics.ConsentType.AD_USER_DATA, status(false),
                        FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, status(false)));
            }
            refreshClients(ctx);
            return;
        }
        if (!AnalyticsRuntime.hasCurrentConsentInfo()) {
            // No cold-start initialization just to turn Measurement off. Keep
            // stored choices intact while the current UMP refresh is unresolved.
            FirebaseAnalytics sdk = AnalyticsRuntime.forConsent(ctx, false);
            if (sdk != null) sdk.setAnalyticsCollectionEnabled(false);
            refreshClients(ctx);
            return;
        }
        boolean analyticsAllowed = isAnalyticsAllowed(ctx);
        boolean adStorageAllowed = isAdStorageAllowed(ctx);
        FirebaseAnalytics sdk = AnalyticsRuntime.forConsent(ctx, hasUmpConsent(ctx));
        if (sdk == null) {
            refreshClients(ctx);
            return;
        }
        // Consent and build/identity metadata precede enabling automatic events.
        if (!analyticsAllowed) sdk.setAnalyticsCollectionEnabled(false);
        sdk.setConsent(consentMap(ctx, analyticsAllowed, adStorageAllowed));
        if (analyticsAllowed) AnalyticsManager.applyBuildMetadata(sdk);
        refreshClients(ctx);
        if (analyticsAllowed) sdk.setAnalyticsCollectionEnabled(true);
        Log.d("TAG_Soccer", "Analytics consent applied; collection=" + analyticsAllowed);
    }

    private static void refreshClients(Context ctx) {
        if (!AnalyticsRuntime.hasCurrentConsentInfo() || !isAnalyticsAllowed(ctx)) {
            try { PushTelemetry.clear(ctx); } catch (RuntimeException ignored) { }
        }
        AnalyticsUserIdentity.sync(ctx);
        if (ctx.getApplicationContext() instanceof SoccerApp app && app.getAnalyticsManager() != null)
            app.getAnalyticsManager().refreshAnalytics();
    }

    private ConsentUtils() {}
}
