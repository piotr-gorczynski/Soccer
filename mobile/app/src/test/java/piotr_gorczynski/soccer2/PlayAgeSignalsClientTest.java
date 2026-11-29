package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.android.play.agesignals.*;
import com.google.android.play.agesignals.model.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;
import static piotr_gorczynski.soccer2.PlayAgeSignalsClient.Outcome.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class PlayAgeSignalsClientTest {
    AgeSignalsManager manager;
    Activity activity;
    List<PlayAgeSignalsClient.Decision> outcomes;
    @Before public void setup() {
        manager = mock(AgeSignalsManager.class);
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        outcomes = new ArrayList<>();
    }
    void features(boolean mandatory) {
        when(manager.getApplicableAgeFeatures(any())).thenReturn(Tasks.forResult(
                ApplicableAgeFeaturesResult.builder().setFeatures(mandatory
                        ? Set.of(ApplicableAgeFeature.MANDATORY_SHARING) : Set.of()).build()));
    }
    void status(Integer status) {
        when(manager.requestAgeSignalsAccess(any())).thenReturn(Tasks.forResult(
                AgeSignalsAccessResult.builder().setAgeSignalsStatus(status).build()));
    }
    void run() {
        new PlayAgeSignalsClient(manager).check(activity, outcomes::add);
        shadowOf(Looper.getMainLooper()).idle();
    }
    @Test public void optionalRefusalUsesLocalDeclarationWithoutQueryingAge() {
        features(false); status(AgeSignalsStatus.NOT_SHARED); run();
        assertEquals(LOCAL_DECLARATION, outcomes.get(0).outcome());
        verify(manager, never()).checkAgeSignals(any());
    }
    @Test public void mandatoryRefusalCannotFallBackToSelfDeclaration() {
        features(true); status(AgeSignalsStatus.NOT_SHARED); run();
        assertEquals(VERIFY_IN_PLAY, outcomes.get(0).outcome());
    }
    @Test public void verificationRequiredAlwaysBlocks() {
        features(false); status(AgeSignalsStatus.VERIFICATION_REQUIRED); run();
        assertEquals(VERIFY_IN_PLAY, outcomes.get(0).outcome());
    }
    @Test public void errorsCannotEstablishThatMandatorySharingDoesNotApply() {
        when(manager.getApplicableAgeFeatures(any())).thenReturn(Tasks.forException(new IllegalStateException("private")));
        run(); assertEquals(RETRY, outcomes.get(0).outcome());
        verify(manager, never()).requestAgeSignalsAccess(any());
    }
    @Test public void accessFailureIsNotAnAdultResponse() {
        features(false);
        when(manager.requestAgeSignalsAccess(any())).thenReturn(Tasks.forException(new IllegalStateException()));
        run(); assertEquals(RETRY, outcomes.get(0).outcome());
    }
    @Test public void sharedAgeQueriesSdkAndRespectsParentApproval() {
        features(true); status(AgeSignalsStatus.SHARED);
        when(manager.checkAgeSignals(any())).thenReturn(Tasks.forResult(AgeSignalsResult.builder()
                .setAgeLower(13).setAgeUpper(15).setSignificantChangeStatus(SignificantChangeStatus.PENDING).build()));
        run(); assertEquals(PARENT_APPROVAL, outcomes.get(0).outcome());
    }
    @Test public void ageQueryFailureCannotGrantAccess() {
        features(true); status(AgeSignalsStatus.SHARED);
        when(manager.checkAgeSignals(any())).thenReturn(Tasks.forException(new IllegalStateException()));
        run(); assertEquals(RETRY, outcomes.get(0).outcome());
    }
    @Test public void ageBandsAreConservativeIncludingCustomRanges() {
        assertEquals(UNDER_13, PlayAgeSignalsClient.evaluate(0,12,null).outcome());
        assertEquals(VERIFY_IN_PLAY, PlayAgeSignalsClient.evaluate(0,14,null).outcome());
        assertEquals(RETRY, PlayAgeSignalsClient.evaluate(null,null,null).outcome());
        assertEquals(RETRY, PlayAgeSignalsClient.evaluate(18,12,null).outcome());
        assertEquals(RETRY, PlayAgeSignalsClient.evaluate(19,null,null).outcome());
        assertTrue(PlayAgeSignalsClient.evaluate(13,15,null).teenOnly());
        assertTrue(PlayAgeSignalsClient.evaluate(16,17,null).teenOnly());
        assertTrue(PlayAgeSignalsClient.evaluate(17,null,null).teenOnly());
        assertEquals(ALLOWED, PlayAgeSignalsClient.evaluate(18,null,null).outcome());
        assertFalse(PlayAgeSignalsClient.evaluate(18,null,null).teenOnly());
        assertEquals(PARENT_APPROVAL, PlayAgeSignalsClient.evaluate(16,17,SignificantChangeStatus.DECLINED).outcome());
        assertEquals(ALLOWED, PlayAgeSignalsClient.evaluate(16,17,SignificantChangeStatus.APPROVED).outcome());
        assertEquals(RETRY, PlayAgeSignalsClient.evaluate(16,17,999).outcome());
    }
    @Test public void viewModelWaitsOnceAndIgnoresLateSuccessAfterTimeout() {
        PlayAgeViewModel model = new PlayAgeViewModel();
        PlayAgeSignalsClient client = mock(PlayAgeSignalsClient.class);
        java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<PlayAgeSignalsClient.Decision>> callback =
                new java.util.concurrent.atomic.AtomicReference<>();
        doAnswer(call -> { callback.set(call.getArgument(1)); return null; }).when(client).check(any(),any(),any());
        model.start(activity, client, false);
        model.start(activity, client, false);
        verify(client, times(1)).check(any(),any(),any());
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(31));
        assertEquals(RETRY, model.result().getValue().outcome());
        callback.get().accept(new PlayAgeSignalsClient.Decision(ALLOWED,false));
        assertEquals(RETRY, model.result().getValue().outcome());
    }
    @Test public void timedOutRequestCannotOpenLateSharingPrompt() {
        TaskCompletionSource<ApplicableAgeFeaturesResult> features = new TaskCompletionSource<>();
        when(manager.getApplicableAgeFeatures(any())).thenReturn(features.getTask());
        java.util.concurrent.atomic.AtomicBoolean active = new java.util.concurrent.atomic.AtomicBoolean(true);
        new PlayAgeSignalsClient(manager).check(activity, outcomes::add, active::get);
        active.set(false);
        features.setResult(ApplicableAgeFeaturesResult.builder().setFeatures(Set.of()).build());
        shadowOf(Looper.getMainLooper()).idle();
        verify(manager, never()).requestAgeSignalsAccess(any());
        assertTrue(outcomes.isEmpty());
    }
}
