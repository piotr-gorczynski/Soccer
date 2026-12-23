package piotr_gorczynski.soccer2;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.functions.HttpsCallableResult;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.analytics.FirebaseAnalytics;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class InvitationReliabilityTest {
    public static class SendingHost extends androidx.appcompat.app.AppCompatActivity {
        static InvitationSendModel.Gateway gateway;
        @Override public void onCreate(Bundle state) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat); super.onCreate(state);
            android.widget.FrameLayout layout = new android.widget.FrameLayout(this);
            android.widget.Button button = new android.widget.Button(this); button.setId(android.R.id.button1);
            button.setOnClickListener(v -> InvitationSending.send(this, "opponent", null, null));
            layout.addView(button); setContentView(layout);
            new androidx.lifecycle.ViewModelProvider(this, new androidx.lifecycle.ViewModelProvider.Factory() {
                @Override public <T extends androidx.lifecycle.ViewModel> T create(Class<T> type) {
                    return type.cast(new InvitationSendModel(gateway));
                }
            }).get(InvitationSendModel.class);
            InvitationSending.attach(this);
        }
    }
    @Test public void actualSendingOverlayAndControlsSurviveRotation() {
        TaskCompletionSource<HttpsCallableResult> pending = new TaskCompletionSource<>();
        SendingHost.gateway = values -> pending.getTask();
        var controller = org.robolectric.Robolectric.buildActivity(SendingHost.class).setup().visible();
        SendingHost activity = controller.get();
        activity.findViewById(android.R.id.button1).performClick();
        assertEquals(android.view.View.VISIBLE, activity.findViewById(R.id.inviteSendingOverlay).getVisibility());
        assertFalse(activity.findViewById(android.R.id.button1).isEnabled());
        controller.recreate();
        SendingHost recreated = controller.get();
        assertTrue(InvitationSending.model(recreated).state.getValue().busy());
        assertEquals(android.view.View.VISIBLE, recreated.findViewById(R.id.inviteSendingOverlay).getVisibility());
        pending.setResult(result("invitation")); shadowOf(Looper.getMainLooper()).idle();
        assertEquals(android.view.View.GONE, recreated.findViewById(R.id.inviteSendingOverlay).getVisibility());
        assertTrue(recreated.findViewById(android.R.id.button1).isEnabled());
        assertEquals(WaitingActivity.class.getName(), shadowOf(recreated).getNextStartedActivity().getComponent().getClassName());
        assertNull(shadowOf(recreated).getNextStartedActivity());
        controller.pause().stop().destroy();
    }
    private HttpsCallableResult result(String id) {
        HttpsCallableResult value = mock(HttpsCallableResult.class);
        when(value.getData()).thenReturn(Map.of("inviteId", id)); return value;
    }
    @Test public void accountSwitchSuppressesLateNavigation() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        java.util.concurrent.atomic.AtomicReference<String> uid = new java.util.concurrent.atomic.AtomicReference<>("first");
        InvitationSendModel model = new InvitationSendModel(values -> task.getTask(), uid::get);
        model.send("opponent", null, null); uid.set("second");
        task.setResult(result("invitation")); shadowOf(Looper.getMainLooper()).idle();
        assertFalse(model.state.getValue().busy());
        assertNull(model.state.getValue().inviteId());
        assertFalse(model.consume(model.state.getValue()));
    }
    @Test public void senderDebouncesAndConsumesNavigationOnce() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        InvitationSendModel.Gateway gateway = mock(InvitationSendModel.Gateway.class);
        when(gateway.send(anyMap())).thenReturn(task.getTask());
        InvitationSendModel model = new InvitationSendModel(gateway);
        assertTrue(model.send("opponent", "cup", "tournaments/cup/matches/m"));
        assertFalse(model.send("opponent", "cup", "tournaments/cup/matches/m"));
        assertTrue(model.state.getValue().busy());
        task.setResult(result("invitation")); shadowOf(Looper.getMainLooper()).idle();
        assertFalse(model.state.getValue().busy());
        assertEquals("invitation", model.state.getValue().inviteId());
        assertTrue(model.consume(model.state.getValue()));
        assertFalse(model.consume(model.state.getValue()));
        verify(gateway, times(1)).send(anyMap());
    }
    @Test public void senderTimeoutRestoresControlsAndIgnoresLateCompletion() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        InvitationSendModel model = new InvitationSendModel(values -> task.getTask());
        model.send("opponent", null, null);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(31));
        assertFalse(model.state.getValue().busy());
        assertEquals("timeout", model.state.getValue().reason());
        task.setResult(result("late")); shadowOf(Looper.getMainLooper()).idle();
        assertNull(model.state.getValue().inviteId());
    }
    @Test public void senderFailureIsControlledAndAllowsRetry() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        InvitationSendModel model = new InvitationSendModel(values -> task.getTask());
        model.send("opponent", null, null);
        FirebaseFunctionsException error = mock(FirebaseFunctionsException.class);
        when(error.getDetails()).thenReturn(Map.of("reason", "match_already_active"));
        task.setException(error); shadowOf(Looper.getMainLooper()).idle();
        assertEquals("match_already_active", model.state.getValue().reason());
        assertFalse(model.state.getValue().busy());
        assertEquals(R.string.invite_match_active, InvitationErrors.message(model.state.getValue().reason()));
        assertTrue(model.send("opponent", null, null));
    }
    @Test public void blockedPreferenceShowsExistingMessageAndRestoresSendingControls() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        SendingHost.gateway = values -> task.getTask();
        var controller = org.robolectric.Robolectric.buildActivity(SendingHost.class).setup().visible();
        SendingHost activity = controller.get();
        activity.findViewById(android.R.id.button1).performClick();
        FirebaseFunctionsException failure = mock(FirebaseFunctionsException.class);
        when(failure.getDetails()).thenReturn(Map.of("reason", "invites_blocked"));
        when(failure.getCode()).thenReturn(FirebaseFunctionsException.Code.PERMISSION_DENIED);
        when(failure.getMessage()).thenReturn("player_blocked");
        task.setException(failure); shadowOf(Looper.getMainLooper()).idle();
        assertEquals("invites_blocked", InvitationSending.model(activity).state.getValue().reason());
        assertEquals(activity.getString(R.string.user_blocked_invites),
                org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        assertEquals(android.view.View.GONE, activity.findViewById(R.id.inviteSendingOverlay).getVisibility());
        assertTrue(activity.findViewById(android.R.id.button1).isEnabled());
        assertNull(shadowOf(activity).getNextStartedActivity());
        controller.pause().stop().destroy();
    }
    @Test public void legacyBlockedInviteMessagesUseTheSameControlledReason() {
        for (String message : new String[] {"invites_blocked", "Some Player blocked invites"}) {
            FirebaseFunctionsException failure = mock(FirebaseFunctionsException.class);
            when(failure.getCode()).thenReturn(FirebaseFunctionsException.Code.FAILED_PRECONDITION);
            when(failure.getMessage()).thenReturn(message);
            assertEquals("invites_blocked", InvitationErrors.reason(failure));
            assertEquals(R.string.user_blocked_invites, InvitationErrors.message(InvitationErrors.reason(failure)));
        }
    }
    @Test public void unavailableAccountAndIndividualBlockDoNotBecomeFriendlyPreferenceErrors() {
        for (String reason : new String[] {"opponent_unavailable", "account_unavailable", "player_blocked"}) {
            FirebaseFunctionsException failure = mock(FirebaseFunctionsException.class);
            when(failure.getDetails()).thenReturn(Map.of("reason", reason));
            assertEquals(reason, InvitationErrors.reason(failure));
            assertEquals(R.string.account_no_longer_available, InvitationErrors.message(reason));
        }
    }
    @Test public void blockedPreferenceMessageIsLocalizedInAllTwentySupportedLanguages() {
        Context context = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.ENGLISH);
        String english = context.createConfigurationContext(config).getString(R.string.user_blocked_invites);
        assertEquals("User has blocked invites", english);
        for (String language : new String[] {"am", "ar", "bn", "my", "fr", "de", "hi", "km", "lo",
                "mg", "mn", "ne", "fa", "pl", "si", "so", "es", "sw", "ur"}) {
            config.setLocale(Locale.forLanguageTag(language));
            String localized = context.createConfigurationContext(config).getString(InvitationErrors.message("invites_blocked"));
            assertFalse(language, localized.isBlank());
            assertNotEquals(language, english, localized);
        }
    }
    @Test public void clearedSenderCannotNavigateAfterCompletion() {
        TaskCompletionSource<HttpsCallableResult> task = new TaskCompletionSource<>();
        InvitationSendModel model = new InvitationSendModel(values -> task.getTask());
        model.send("opponent", null, null); model.onCleared();
        task.setResult(result("late")); shadowOf(Looper.getMainLooper()).idle();
        assertNull(model.state.getValue().inviteId());
    }
    @Test public void offlinePlayersRequirePushButOnlinePlayersDoNot() {
        for (String presence : new String[] {"online", "active", "offline", "unknown", null}) {
            assertTrue(InvitationAvailability.canInvite("scheduled", presence, true, false));
            assertEquals("online".equals(presence), InvitationAvailability.canInvite("scheduled", presence, false, false));
            assertNotEquals(0, InvitationAvailability.explanation("scheduled", presence, false, false));
        }
        assertFalse(InvitationAvailability.canInvite("active", "online", true, false));
        assertFalse(InvitationAvailability.canInvite("playing", "online", true, false));
        assertFalse(InvitationAvailability.canInvite("completed", "online", true, false));
        assertFalse(InvitationAvailability.canInvite("scheduled", "online", true, true));
    }
    @Test public void invalidPushRegistrationAndErrorAreControlled() {
        assertFalse(InvitationAvailability.pushAvailable(null, "  ", null));
        assertFalse(InvitationAvailability.pushAvailable("stale", null, "NotRegistered"));
        assertTrue(InvitationAvailability.pushAvailable("valid", null, null));
        assertTrue(InvitationAvailability.pushAvailable(null, "valid", null));
        assertEquals(R.string.invite_opponent_unreachable, InvitationErrors.message("opponent_unreachable"));
        assertEquals(R.string.invite_opponent_unreachable, InvitationAvailability.explanation("scheduled", "offline", false, false));
    }
    @Test public void countdownUsesServerAnchorAndElapsedTimeNotWallClock() {
        InvitationClock clock = new InvitationClock();
        clock.synchronize(1000000, 820000, 55);
        assertEquals(180000, clock.remaining(55));
        assertEquals("03:00", InvitationClock.format(clock.remaining(55)));
        assertEquals("02:59", InvitationClock.format(clock.remaining(1055)));
        assertEquals(1, clock.remaining(180054));
        assertEquals("00:01", InvitationClock.format(clock.remaining(180054)));
        assertEquals(0, clock.remaining(180055));
        assertEquals(0, clock.remaining(500000));
        assertEquals("00:00", InvitationClock.format(-1000));
    }
    @Test public void oldPendingInvitationStillUsesItsActualServerDeadline() {
        InvitationClock clock = new InvitationClock();
        clock.synchronize(1000000, 700000, 55);
        assertEquals("05:00", InvitationClock.format(clock.remaining(55)));
        assertEquals("02:00", InvitationClock.format(clock.remaining(180055)));
    }
    @Test public void notificationIdentitiesSurviveHashCollisionsAndPreserveTermsGate() {
        Context context = ApplicationProvider.getApplicationContext();
        assertEquals("FB".hashCode(), "Ea".hashCode());
        Intent first = InvitationNotificationRoute.create(context, "FB", "First");
        Intent second = InvitationNotificationRoute.create(context, "Ea", "Second");
        assertFalse(first.filterEquals(second));
        PendingIntent one = PendingIntent.getActivity(context, 0, first, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent two = PendingIntent.getActivity(context, 0, second, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        assertNotEquals(one, two);
        assertEquals(TermsEntryActivity.class.getName(), first.getComponent().getClassName());
        Intent destination = first.getParcelableExtra("terms_destination");
        assertEquals(InvitationsActivity.class.getName(), destination.getComponent().getClassName());
        assertEquals("FB", destination.getStringExtra("inviteId"));
        assertTrue(TermsEntryActivity.isAllowedDestination(destination));
    }
    @Test public void englishAndBengaliTextsAreLocalized() {
        Context context = ApplicationProvider.getApplicationContext();
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag("bn"));
        String bangla = context.createConfigurationContext(config).getString(R.string.invite_offline_hint);
        assertTrue(bangla.matches("(?s).*[\\u0980-\\u09FF].*"));
        config.setLocale(Locale.ENGLISH);
        assertNotEquals(bangla, context.createConfigurationContext(config).getString(R.string.invite_offline_hint));
    }
    @Test public void telemetryHonorsConsentAndAgeAndNeverIncludesExceptionText() {
        Context context = ApplicationProvider.getApplicationContext();
        FirebaseAnalytics analytics = mock(FirebaseAnalytics.class);
        try (var age = mockStatic(GlobalAgePolicy.class); var consent = mockStatic(ConsentUtils.class);
             var runtime = mockStatic(AnalyticsRuntime.class)) {
            age.when(() -> GlobalAgePolicy.allowsOptionalCollection(context)).thenReturn(true);
            consent.when(() -> ConsentUtils.hasUmpConsent(context)).thenReturn(true);
            consent.when(() -> ConsentUtils.isAnalyticsAllowed(context)).thenReturn(true);
            runtime.when(() -> AnalyticsRuntime.forEvents(context)).thenReturn(analytics);
            InvitationDiagnostics.record(context, "cup", "failed", "failure", "email@example.com secret", "raw user");
            ArgumentCaptor<Bundle> values = ArgumentCaptor.forClass(Bundle.class);
            verify(analytics).logEvent(eq("invitation_lifecycle"), values.capture());
            assertEquals("unknown", values.getValue().getString("reason"));
            assertEquals("none", values.getValue().getString("cancellation_source"));
            assertFalse(values.getValue().toString().contains("email@"));
            clearInvocations(analytics);
            age.when(() -> GlobalAgePolicy.allowsOptionalCollection(context)).thenReturn(false);
            InvitationDiagnostics.record(context, "cup", "attempted", "submit", "none", "none");
            verifyNoInteractions(analytics);
            age.when(() -> GlobalAgePolicy.allowsOptionalCollection(context)).thenReturn(true);
            consent.when(() -> ConsentUtils.isAnalyticsAllowed(context)).thenReturn(false);
            InvitationDiagnostics.record(context, "cup", "attempted", "submit", "none", "none");
            verifyNoInteractions(analytics);
        }
    }
}
