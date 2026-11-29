package piotr_gorczynski.soccer2;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.preference.PreferenceManager;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.UserMessagingPlatform;

import java.util.Map;

public class ConsentUtils {

    /**
     * Determine if the user allowed personalised ads based on the
     * Transparency & Consent Framework string stored by UMP for EEA regulations,
     * or UMP consent status for US state regulations.
     */
    public static boolean isPersonalisedAllowed(Context ctx) {
        if (!GlobalAgePolicy.allowsOptionalCollection(ctx)) return false;
        // First, check IAB TCF strings (for EEA regulations)
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(ctx);
        String purposes = sp.getString("IABTCF_PurposeConsents", "");
        
        Log.d("TAG_Soccer", "Checking personalized ads consent - IAB TCF string = \"" + purposes + "\"");

        // If IAB TCF data is available, use it (EEA regulations)
        if (!purposes.isEmpty()) {
            // Purposes are 1-based -> purpose 4 ("Select personalised ads") => index 3
            boolean iabConsent = purposes.length() >= 4 && purposes.charAt(3) == '1';
            Log.d("TAG_Soccer", "Using IAB TCF consent for personalized ads: " + iabConsent);
            return iabConsent;
        }

        // Fall back to UMP consent status (for US state regulations)
        boolean umpConsent = hasUmpConsent(ctx);
        Log.d("TAG_Soccer", "Using UMP consent status for personalized ads (US regulations): " + umpConsent);
        return umpConsent;
    }

    /**
     * Determine if the user allowed analytics storage based on the
     * Transparency & Consent Framework string stored by UMP for EEA regulations,
     * or UMP consent status for US state regulations.
     */
    public static boolean isAnalyticsAllowed(Context ctx) {
        if (!GlobalAgePolicy.allowsOptionalCollection(ctx)) return false;
        // First, check IAB TCF strings (for EEA regulations)
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(ctx);
        String purposes = sp.getString("IABTCF_PurposeConsents", "");
        
        Log.d("TAG_Soccer", "Checking analytics consent - IAB TCF string = \"" + purposes + "\"");

        // If IAB TCF data is available, use it (EEA regulations)
        if (!purposes.isEmpty()) {
            // Purpose 1 ("Store and/or access information on a device") -> index 0
            // This purpose is typically required for analytics storage
            boolean iabConsent = purposes.length() >= 1 && purposes.charAt(0) == '1';
            Log.d("TAG_Soccer", "Using IAB TCF consent for analytics: " + iabConsent);
            return iabConsent;
        }

        // Fall back to UMP consent status (for US state regulations)
        boolean umpConsent = hasUmpConsent(ctx);
        Log.d("TAG_Soccer", "Using UMP consent status for analytics (US regulations): " + umpConsent);
        return umpConsent;
    }

    /**
     * Check if user has provided consent through UMP (for US state regulations).
     * This method works for both EEA and US regulations but is primarily used
     * as a fallback when IAB TCF data is not available.
     */
    public static boolean hasUmpConsent(Context ctx) {
        try {
            ConsentInformation consentInfo = UserMessagingPlatform.getConsentInformation(ctx);
            @ConsentInformation.ConsentStatus int status = consentInfo.getConsentStatus();
            
            Log.d("TAG_Soccer", "UMP consent status: " + status);
            
            // OBTAINED means user has provided consent
            // NOT_REQUIRED means consent is not required (e.g., user not in regulated region)
            return status == ConsentInformation.ConsentStatus.OBTAINED || 
                   status == ConsentInformation.ConsentStatus.NOT_REQUIRED;
        } catch (Exception e) {
            Log.w("TAG_Soccer", "Error checking UMP consent status", e);
            return false;
        }
    }

    /**
     * Preserve the application's existing storage consent policy.
     * AD_USER_DATA and AD_PERSONALIZATION are interpreted by UMP 3.2+ with
     * Consent Mode enabled in AdMob, not inferred from purpose 1/4 or OBTAINED.
     * Their denied defaults are in AndroidManifest.xml. Omitting them here is
     * intentional: setConsent only updates the specified types.
     */
    public static void updateFirebaseAnalyticsConsent(Context ctx) {
        if (GlobalAgePolicy.applies() && !GlobalAgePolicy.allowsOptionalCollection(ctx)) {
            FirebaseAnalytics sdk = AnalyticsRuntime.forConsent(ctx, false);
            if (sdk == null) {
                AnalyticsUserIdentity.sync(ctx);
                return;
            }
            sdk.setAnalyticsCollectionEnabled(false);
            sdk.setUserId(null);
            sdk.setConsent(Map.of(
                    FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_USER_DATA, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, FirebaseAnalytics.ConsentStatus.DENIED));
            AnalyticsUserIdentity.sync(ctx);
            return;
        }
        // A refreshed REQUIRED/UNKNOWN state must not reuse stale purpose choices.
        boolean consentResolved = hasUmpConsent(ctx);
        boolean analyticsAllowed = consentResolved && isAnalyticsAllowed(ctx);
        boolean adsPersonalizationAllowed = consentResolved && isPersonalisedAllowed(ctx);

        Log.d("TAG_Soccer", "Updating Firebase Analytics storage consent: analytics_storage=" + analyticsAllowed +
              ", ad_storage=" + adsPersonalizationAllowed +
              "; ad_user_data/ad_personalization managed by UMP (requires AdMob Consent Mode)");

        FirebaseAnalytics firebaseAnalytics = AnalyticsRuntime.forConsent(ctx, analyticsAllowed);
        if (firebaseAnalytics == null) {
            AnalyticsUserIdentity.sync(ctx);
            return;
        }
        
        // Do not override UMP's advertiser consent with the legacy storage policy.
        Map<FirebaseAnalytics.ConsentType, FirebaseAnalytics.ConsentStatus> consentMap = Map.of(
            FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE,
            analyticsAllowed ? FirebaseAnalytics.ConsentStatus.GRANTED : FirebaseAnalytics.ConsentStatus.DENIED,
            FirebaseAnalytics.ConsentType.AD_STORAGE,
            adsPersonalizationAllowed ? FirebaseAnalytics.ConsentStatus.GRANTED : FirebaseAnalytics.ConsentStatus.DENIED
        );

        firebaseAnalytics.setConsent(consentMap);
        if (GlobalAgePolicy.applies()) firebaseAnalytics.setAnalyticsCollectionEnabled(analyticsAllowed);
        // Consent may change without an auth transition, including withdrawal.
        AnalyticsUserIdentity.sync(ctx);
        if (ctx.getApplicationContext() instanceof SoccerApp app && app.getAnalyticsManager() != null)
            app.getAnalyticsManager().refreshAnalytics();
        
        Log.d("TAG_Soccer", "Firebase Analytics consent updated successfully");
    }

    private ConsentUtils() {
        // no instances
    }
}
