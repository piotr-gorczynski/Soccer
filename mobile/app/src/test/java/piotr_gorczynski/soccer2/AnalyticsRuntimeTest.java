package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import com.google.firebase.analytics.FirebaseAnalytics;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.junit.Assume.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class AnalyticsRuntimeTest {
    Context context;
    @Before public void reset() throws Exception {
        context=ApplicationProvider.getApplicationContext();
        clear(); PlayAgeAccess.reset();
        GlobalAgePolicy.declare(context,GlobalAgePolicy.Band.UNKNOWN);
    }
    @After public void clear() throws Exception {
        var field=AnalyticsRuntime.class.getDeclaredField("globalInstance");field.setAccessible(true);field.set(null,null);
        var ready=AnalyticsRuntime.class.getDeclaredField("consentUpdated");ready.setAccessible(true);ready.setBoolean(null,false);
    }
    @Test public void noInitializationForColdStartUnknownOrTeenEvenWithPriorConsent() {
        assumeTrue(GlobalAgePolicy.applies());
        try(var firebase=mockStatic(FirebaseAnalytics.class);var consent=mockStatic(ConsentUtils.class)) {
            consent.when(()->ConsentUtils.hasUmpConsent(context)).thenReturn(true);
            consent.when(()->ConsentUtils.isAnalyticsAllowed(context)).thenReturn(true);
            for(var band:GlobalAgePolicy.Band.values()) {
                GlobalAgePolicy.declare(context,band);
                assertNull(AnalyticsRuntime.forConsent(context,false));
                assertNull(AnalyticsRuntime.forEvents(context));
            }
            PlayAgeAccess.allow();GlobalAgePolicy.declare(context,GlobalAgePolicy.Band.TEEN);
            assertNull(AnalyticsRuntime.forConsent(context,true));
            assertNull(AnalyticsRuntime.forEvents(context));
            firebase.verifyNoInteractions();
        }
    }
    @Test public void adultStartsOnlyAfterPlayAndConsentThenCanBeDisabledWithoutReinitialization() {
        assumeTrue(GlobalAgePolicy.applies());
        var sdk=mock(FirebaseAnalytics.class);
        try(var firebase=mockStatic(FirebaseAnalytics.class);var consent=mockStatic(ConsentUtils.class)) {
            firebase.when(()->FirebaseAnalytics.getInstance(context)).thenReturn(sdk);
            GlobalAgePolicy.declare(context,GlobalAgePolicy.Band.ADULT);
            PlayAgeAccess.allow();
            assertNull(AnalyticsRuntime.forEvents(context));
            firebase.verifyNoInteractions();
            consent.when(()->ConsentUtils.hasUmpConsent(context)).thenReturn(true);
            consent.when(()->ConsentUtils.isAnalyticsAllowed(context)).thenReturn(true);
            AnalyticsRuntime.consentInfoUpdated();
            assertSame(sdk,AnalyticsRuntime.forEvents(context));
            PlayAgeAccess.reset();
            assertNull(AnalyticsRuntime.forEvents(context));
            assertSame(sdk,AnalyticsRuntime.forConsent(context,false));
            firebase.verify(()->FirebaseAnalytics.getInstance(context),times(1));
        }
    }
    @Test public void bangladeshWaitsForCurrentConsentEvenWithSavedAcceptance() {
        assumeFalse(GlobalAgePolicy.applies());
        var sdk=mock(FirebaseAnalytics.class);
        try(var firebase=mockStatic(FirebaseAnalytics.class)) {
            firebase.when(()->FirebaseAnalytics.getInstance(context)).thenReturn(sdk);
            assertNull(AnalyticsRuntime.forConsent(context,false));
            assertNull(AnalyticsRuntime.forEvents(context));
            firebase.verifyNoInteractions();
            try (var consent=mockStatic(ConsentUtils.class)) {
                consent.when(()->ConsentUtils.hasUmpConsent(context)).thenReturn(true);
                consent.when(()->ConsentUtils.isAnalyticsAllowed(context)).thenReturn(true);
                assertNull(AnalyticsRuntime.forEvents(context));
                AnalyticsRuntime.consentInfoUpdated();
                assertSame(sdk,AnalyticsRuntime.forEvents(context));
                consent.when(()->ConsentUtils.isAnalyticsAllowed(context)).thenReturn(false);
                assertNull(AnalyticsRuntime.forEvents(context));
                assertSame(sdk,AnalyticsRuntime.forConsent(context,false));
            }
        }
    }
}
