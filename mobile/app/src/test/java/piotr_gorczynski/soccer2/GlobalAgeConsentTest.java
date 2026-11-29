package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.ump.UserMessagingPlatform;
import com.google.firebase.analytics.FirebaseAnalytics;
import java.util.Map;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assume.assumeTrue;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class GlobalAgeConsentTest {
    @Test public void unresolvedPlayCheckOverridesPreviouslyEnabledAdultCollection() {
        assumeTrue(GlobalAgePolicy.applies());
        Context context = ApplicationProvider.getApplicationContext();
        FirebaseAnalytics sdk = mock(FirebaseAnalytics.class);
        sdk.setAnalyticsCollectionEnabled(true); // State established by an earlier adult consent.
        clearInvocations(sdk);
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.ADULT);
        PlayAgeAccess.reset();
        try (MockedStatic<AnalyticsRuntime> runtime = mockStatic(AnalyticsRuntime.class);
             MockedStatic<FirebaseAnalytics> firebase = mockStatic(FirebaseAnalytics.class);
             MockedStatic<AnalyticsUserIdentity> identity = mockStatic(AnalyticsUserIdentity.class);
             MockedStatic<UserMessagingPlatform> ump = mockStatic(UserMessagingPlatform.class)) {
            firebase.when(() -> FirebaseAnalytics.getInstance(context)).thenReturn(sdk);
            runtime.when(() -> AnalyticsRuntime.forConsent(context, false)).thenReturn(sdk);
            ConsentUtils.updateFirebaseAnalyticsConsent(context);
            verify(sdk).setAnalyticsCollectionEnabled(false);
            verify(sdk).setUserId(null);
            verify(sdk).setConsent(Map.of(
                    FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_USER_DATA, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, FirebaseAnalytics.ConsentStatus.DENIED));
            ump.verifyNoInteractions();
        }
    }
    @Test public void restrictiveBandsOverrideStaleConsentWithoutRequestingUmp() {
        assumeTrue(GlobalAgePolicy.applies());
        Context context = ApplicationProvider.getApplicationContext();
        FirebaseAnalytics sdk = mock(FirebaseAnalytics.class);
        try (MockedStatic<AnalyticsRuntime> runtime = mockStatic(AnalyticsRuntime.class);
             MockedStatic<FirebaseAnalytics> firebase = mockStatic(FirebaseAnalytics.class);
             MockedStatic<AnalyticsUserIdentity> identity = mockStatic(AnalyticsUserIdentity.class);
             MockedStatic<UserMessagingPlatform> ump = mockStatic(UserMessagingPlatform.class)) {
            firebase.when(() -> FirebaseAnalytics.getInstance(context)).thenReturn(sdk);
            runtime.when(() -> AnalyticsRuntime.forConsent(context, false)).thenReturn(sdk);
            for (GlobalAgePolicy.Band band : new GlobalAgePolicy.Band[]{GlobalAgePolicy.Band.UNKNOWN,
                    GlobalAgePolicy.Band.UNDER_13, GlobalAgePolicy.Band.TEEN}) {
                GlobalAgePolicy.declare(context, band);
                ConsentUtils.updateFirebaseAnalyticsConsent(context);
            }
            verify(sdk, times(3)).setAnalyticsCollectionEnabled(false);
            verify(sdk, times(3)).setUserId(null);
            verify(sdk, times(3)).setConsent(Map.of(
                    FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_STORAGE, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_USER_DATA, FirebaseAnalytics.ConsentStatus.DENIED,
                    FirebaseAnalytics.ConsentType.AD_PERSONALIZATION, FirebaseAnalytics.ConsentStatus.DENIED));
            ump.verifyNoInteractions();
            verifyNoMoreInteractions(sdk);
        }
    }
}
