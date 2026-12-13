package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import androidx.preference.PreferenceManager;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.UserMessagingPlatform;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.crashlytics.FirebaseCrashlytics;
import java.util.Map;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class AnalyticsConsentLifecycleTest {
    Context context;
    SharedPreferences prefs;
    FirebaseAnalytics sdk;
    ConsentInformation info;
    MockedStatic<FirebaseAnalytics> firebase;
    MockedStatic<UserMessagingPlatform> ump;
    MockedStatic<FirebaseCrashlytics> crashes;
    MockedStatic<AnalyticsUserIdentity> identity;

    private void newProcess() throws Exception {
        var instance=AnalyticsRuntime.class.getDeclaredField("globalInstance");
        instance.setAccessible(true); instance.set(null,null);
        var fresh=AnalyticsRuntime.class.getDeclaredField("consentUpdated");
        fresh.setAccessible(true); fresh.setBoolean(null,false);
    }
    @Before public void setup() throws Exception {
        newProcess(); context=RuntimeEnvironment.getApplication();
        PlayAgeAccess.allow(); GlobalAgePolicy.declare(context,GlobalAgePolicy.Band.ADULT);
        prefs=PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().remove("UMP_consentModeValues").remove("IABTCF_PurposeConsents").commit();
        sdk=mock(FirebaseAnalytics.class); info=mock(ConsentInformation.class);
        firebase=mockStatic(FirebaseAnalytics.class); ump=mockStatic(UserMessagingPlatform.class);
        crashes=mockStatic(FirebaseCrashlytics.class); identity=mockStatic(AnalyticsUserIdentity.class);
        firebase.when(()->FirebaseAnalytics.getInstance(context)).thenReturn(sdk);
        crashes.when(FirebaseCrashlytics::getInstance).thenReturn(mock(FirebaseCrashlytics.class));
        ump.when(()->UserMessagingPlatform.getConsentInformation(context)).thenReturn(info);
    }
    @After public void cleanup() throws Exception {
        identity.close(); crashes.close(); ump.close(); firebase.close(); newProcess(); PlayAgeAccess.reset();
    }
    private void decision(int status,String values) {
        when(info.getConsentStatus()).thenReturn(status);
        prefs.edit().putString("UMP_consentModeValues",values).commit();
        ConsentUtils.onUmpConsentUpdated(context);
    }
    @Test public void freshInstallHasCollectionDisabledAndKeepsFirebaseProvider() throws Exception {
        var metadata=context.getPackageManager().getApplicationInfo(context.getPackageName(),PackageManager.GET_META_DATA).metaData;
        assertTrue(metadata.containsKey("firebase_analytics_collection_enabled"));
        assertFalse(metadata.getBoolean("firebase_analytics_collection_enabled",true));
        var providers=context.getPackageManager().getPackageInfo(context.getPackageName(),PackageManager.GET_PROVIDERS).providers;
        assertTrue(java.util.Arrays.stream(providers).anyMatch(p->p.name.equals("com.google.firebase.provider.FirebaseInitProvider")));
        var services=context.getPackageManager().getPackageInfo(context.getPackageName(),PackageManager.GET_SERVICES|PackageManager.GET_META_DATA).services;
        assertTrue(java.util.Arrays.stream(services).noneMatch(s->s.metaData!=null && s.metaData.containsKey(
                "com.google.firebase.components:com.google.firebase.analytics.connector.internal.AnalyticsConnectorRegistrar")));
    }
    @Test public void oldSavedAcceptanceDoesNotInitializeBeforeCurrentRefresh() {
        when(info.getConsentStatus()).thenReturn(ConsentInformation.ConsentStatus.OBTAINED);
        prefs.edit().putString("UMP_consentModeValues","1111").commit();
        ConsentUtils.updateFirebaseAnalyticsConsent(context);
        assertNull(AnalyticsRuntime.forEvents(context));
        firebase.verifyNoInteractions();
        ConsentUtils.onUmpConsentUpdated(context);
        verify(sdk).setAnalyticsCollectionEnabled(true);
    }
    @Test public void grantsAndMetadataPrecedeEnablingAutomaticEvents() {
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1111");
        var order=inOrder(sdk);
        order.verify(sdk).setConsent(Map.of(
                FirebaseAnalytics.ConsentType.ANALYTICS_STORAGE,FirebaseAnalytics.ConsentStatus.GRANTED,
                FirebaseAnalytics.ConsentType.AD_STORAGE,FirebaseAnalytics.ConsentStatus.GRANTED,
                FirebaseAnalytics.ConsentType.AD_USER_DATA,FirebaseAnalytics.ConsentStatus.GRANTED,
                FirebaseAnalytics.ConsentType.AD_PERSONALIZATION,FirebaseAnalytics.ConsentStatus.GRANTED));
        order.verify(sdk).setDefaultEventParameters(any(Bundle.class));
        order.verify(sdk).setAnalyticsCollectionEnabled(true);
    }
    @Test public void analyticsDoesNotRequireAdvertisingPersonalization() {
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1221");
        assertTrue(ConsentUtils.isAnalyticsAllowed(context));
        assertFalse(ConsentUtils.isPersonalisedAllowed(context));
        verify(sdk).setConsent(argThat(map->map.get(FirebaseAnalytics.ConsentType.AD_USER_DATA)==FirebaseAnalytics.ConsentStatus.DENIED
                && map.get(FirebaseAnalytics.ConsentType.AD_PERSONALIZATION)==FirebaseAnalytics.ConsentStatus.DENIED));
        verify(sdk).setAnalyticsCollectionEnabled(true);
    }
    @Test public void notRequiredRetainsStoragePolicyWithoutGrantingAdvertiserPurposes() {
        decision(ConsentInformation.ConsentStatus.NOT_REQUIRED,"3333");
        assertTrue(ConsentUtils.isAnalyticsAllowed(context));
        assertFalse(ConsentUtils.isPersonalisedAllowed(context));
        verify(sdk).setConsent(argThat(map->map.size()==2
                && !map.containsKey(FirebaseAnalytics.ConsentType.AD_USER_DATA)
                && !map.containsKey(FirebaseAnalytics.ConsentType.AD_PERSONALIZATION)));
    }
    @Test public void notRequiredDoesNotErasePreviousRejection() {
        prefs.edit().putString("IABTCF_PurposeConsents","0000").commit();
        decision(ConsentInformation.ConsentStatus.NOT_REQUIRED,"3333");
        verify(sdk).setAnalyticsCollectionEnabled(false);
        assertFalse(ConsentUtils.isAnalyticsAllowed(context));
    }
    @Test public void privacyWithdrawalStopsFirstGameplayEventsAndCanBeReversed() {
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1111");
        decision(ConsentInformation.ConsentStatus.OBTAINED,"2222");
        assertNull(AnalyticsRuntime.forEvents(context));
        new AnalyticsManager(context).trackFirstWin(2);
        verify(sdk,never()).logEvent(anyString(),any());
        verify(sdk).setAnalyticsCollectionEnabled(false);
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1221");
        new AnalyticsManager(context).trackFirstWin(2);
        verify(sdk).logEvent(eq("first_win"),any());
    }
    @Test public void missingNetworkRefreshDoesNotEnableStoredConsentOrBlockOtherServices() {
        when(info.getConsentStatus()).thenReturn(ConsentInformation.ConsentStatus.OBTAINED);
        prefs.edit().putString("UMP_consentModeValues","1111").commit();
        ConsentUtils.updateFirebaseAnalyticsConsent(context);
        firebase.verifyNoInteractions();
        assertFalse(AnalyticsRuntime.hasCurrentConsentInfo());
        // Gameplay/retry completion is exercised by StartupConsentRetryTest.
        assertEquals("1111",prefs.getString("UMP_consentModeValues",null));
    }
    @Test public void restartRequiresRefreshButPreservesDecisionsAndDoesNotResetAnalytics() throws Exception {
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1221");
        newProcess(); clearInvocations(sdk); firebase.clearInvocations();
        ConsentUtils.updateFirebaseAnalyticsConsent(context);
        assertNull(AnalyticsRuntime.forEvents(context)); firebase.verifyNoInteractions();
        assertEquals("1221",prefs.getString("UMP_consentModeValues",null));
        ConsentUtils.onUmpConsentUpdated(context);
        verify(sdk).setAnalyticsCollectionEnabled(true); verify(sdk,never()).resetAnalyticsData();
    }
    @Test public void unresolvedOrMalformedConsentFailsClosed() {
        when(info.getConsentStatus()).thenReturn(ConsentInformation.ConsentStatus.REQUIRED);
        prefs.edit().putString("UMP_consentModeValues","1111").commit();
        ConsentUtils.onUmpConsentUpdated(context); firebase.verifyNoInteractions();
        decision(ConsentInformation.ConsentStatus.OBTAINED,"bad");
        verify(sdk).setAnalyticsCollectionEnabled(false);
        assertFalse(ConsentUtils.isAnalyticsAllowed(context));
    }
    @Test public void gameplayAndFunnelEventsBeginOnlyAfterResolutionWithoutReservedEventReplay() {
        AnalyticsManager before=new AnalyticsManager(context);
        before.trackFirstGameCompleted(false,2,true); before.trackFirstWin(2);
        decision(ConsentInformation.ConsentStatus.OBTAINED,"1221");
        AnalyticsManager after=new AnalyticsManager(context);
        after.trackFirstGameCompleted(false,2,true); after.trackFirstWin(2);
        after.trackLoginSuccess("anonymous"); after.trackTournamentJoinSuccess("cup");
        for(String event:new String[]{"first_game_completed","first_win","login_success","tournament_join_success"})
            verify(sdk).logEvent(eq(event),any());
        verify(sdk,never()).logEvent(eq("first_open"),any());
        verify(sdk,never()).logEvent(eq("firebase_campaign"),any());
    }
    @Test public void freshRejectionNeverEnablesCollectionOrLogsGameplay() {
        decision(ConsentInformation.ConsentStatus.OBTAINED,"2222");
        verify(sdk,never()).setAnalyticsCollectionEnabled(true);
        assertNull(AnalyticsRuntime.forEvents(context));
        new AnalyticsManager(context).trackFirstGameCompleted(false,2,true);
        verify(sdk,never()).logEvent(anyString(),any());
    }
    @Test public void obtainedWithoutPurposeEvidenceDoesNotGrantStorage() {
        decision(ConsentInformation.ConsentStatus.OBTAINED,null);
        assertFalse(ConsentUtils.isAnalyticsAllowed(context));
        assertFalse(ConsentUtils.isAdStorageAllowed(context));
        assertFalse(ConsentUtils.isPersonalisedAllowed(context));
        verify(sdk,never()).setAnalyticsCollectionEnabled(true);
    }
    @Test public void protectedGlobalBandsNeverInitializeDespiteSavedAllConsent() {
        org.junit.Assume.assumeTrue(GlobalAgePolicy.applies());
        when(info.getConsentStatus()).thenReturn(ConsentInformation.ConsentStatus.OBTAINED);
        prefs.edit().putString("UMP_consentModeValues","1111").commit();
        for (var band:new GlobalAgePolicy.Band[]{GlobalAgePolicy.Band.UNDER_13,
                GlobalAgePolicy.Band.TEEN,GlobalAgePolicy.Band.UNKNOWN}) {
            GlobalAgePolicy.declare(context,band);
            ConsentUtils.onUmpConsentUpdated(context);
            assertNull(AnalyticsRuntime.forEvents(context));
        }
        firebase.verifyNoInteractions();
    }
    @Test public void eachDocumentedPurposeValueIsHandledIndependently() {
        assertEquals(Boolean.TRUE,ConsentUtils.umpChoice("1221",0));
        assertEquals(Boolean.FALSE,ConsentUtils.umpChoice("1221",1));
        assertEquals(Boolean.FALSE,ConsentUtils.umpChoice("1221",2));
        assertEquals(Boolean.TRUE,ConsentUtils.umpChoice("1221",3));
        assertEquals(Boolean.FALSE,ConsentUtils.umpChoice("0000",3));
        assertNull(ConsentUtils.umpChoice("3333",1)); assertNull(ConsentUtils.umpChoice("4444",1));
    }
}
