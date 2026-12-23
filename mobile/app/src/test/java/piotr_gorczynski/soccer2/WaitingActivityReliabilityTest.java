package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import androidx.appcompat.app.AlertDialog;
import com.google.android.gms.tasks.Tasks;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.HttpsCallableReference;
import com.google.firebase.functions.HttpsCallableResult;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = android.app.Application.class)
public class WaitingActivityReliabilityTest {
    MockedStatic<FirebaseAuth> authStatic;
    MockedStatic<FirebaseFirestore> storeStatic;
    MockedStatic<FirebaseFunctions> functionsStatic;
    MockedStatic<GlobalAgePolicy> age;
    FirebaseAuth auth;
    FirebaseFirestore db;
    FirebaseFunctions functions;
    DocumentReference inviteRef, matchRef;
    DocumentSnapshot invite;
    HttpsCallableReference statusCall, cancelCall, expireCall;
    AtomicReference<EventListener<DocumentSnapshot>> inviteEvents = new AtomicReference<>(), matchEvents = new AtomicReference<>();
    ListenerRegistration inviteRegistration;
    ActivityController<WaitingActivity> controller;

    @Before public void setup() {
        authStatic = mockStatic(FirebaseAuth.class); storeStatic = mockStatic(FirebaseFirestore.class);
        functionsStatic = mockStatic(FirebaseFunctions.class); age = mockStatic(GlobalAgePolicy.class);
        age.when(() -> GlobalAgePolicy.canEnter(any())).thenReturn(true);
        auth = mock(FirebaseAuth.class); when(auth.getUid()).thenReturn("sender");
        authStatic.when(FirebaseAuth::getInstance).thenReturn(auth);
        db = mock(FirebaseFirestore.class, RETURNS_DEEP_STUBS);
        storeStatic.when(FirebaseFirestore::getInstance).thenReturn(db);
        functions = mock(FirebaseFunctions.class);
        functionsStatic.when(() -> FirebaseFunctions.getInstance("us-central1")).thenReturn(functions);
        inviteRef = db.collection("invitations").document("invitation");
        invite = mock(DocumentSnapshot.class);
        when(invite.exists()).thenReturn(true); when(invite.getString("from")).thenReturn("sender");
        when(invite.getString("to")).thenReturn("opponent"); when(invite.getString("tournamentId")).thenReturn("cup");
        when(invite.getString("status")).thenReturn("pending"); when(invite.getReference()).thenReturn(inviteRef);
        when(invite.getMetadata()).thenReturn(mock(SnapshotMetadata.class));
        when(inviteRef.get(Source.SERVER)).thenReturn(Tasks.forResult(invite));
        DocumentSnapshot opponent = mock(DocumentSnapshot.class);
        when(opponent.exists()).thenReturn(true); when(opponent.getString("nickname")).thenReturn("Opponent");
        when(db.collection("users").document("opponent").get()).thenReturn(Tasks.forResult(opponent));
        inviteRegistration = mock(ListenerRegistration.class);
        when(inviteRef.addSnapshotListener(org.mockito.ArgumentMatchers.<EventListener<DocumentSnapshot>>any())).thenAnswer(call -> {
            inviteEvents.set(call.getArgument(0)); return inviteRegistration;
        });
        matchRef = db.document("tournaments/cup/matches/m");
        when(matchRef.addSnapshotListener(org.mockito.ArgumentMatchers.<EventListener<DocumentSnapshot>>any())).thenAnswer(call -> {
            matchEvents.set(call.getArgument(0)); return mock(ListenerRegistration.class);
        });
        statusCall = mock(HttpsCallableReference.class); cancelCall = mock(HttpsCallableReference.class); expireCall = mock(HttpsCallableReference.class);
        when(functions.getHttpsCallable("getInvitationStatus")).thenReturn(statusCall);
        when(functions.getHttpsCallable("cancelInvite")).thenReturn(cancelCall);
        when(functions.getHttpsCallable("expireInvite")).thenReturn(expireCall);
        HttpsCallableResult pending = result("pending"), cancelled = result("cancelled"), expired = result("expired");
        when(statusCall.call(any())).thenReturn(Tasks.forResult(pending));
        when(cancelCall.call(any())).thenReturn(Tasks.forResult(cancelled));
        when(expireCall.call(any())).thenReturn(Tasks.forResult(expired));
    }
    private HttpsCallableResult result(String status) {
        HttpsCallableResult result = mock(HttpsCallableResult.class);
        Map<String, Object> values = new HashMap<>(Map.of("status", status, "isSender", true,
                "expireAtMs", 180000L, "serverNowMs", 0L, "matchPath", "tournaments/cup/matches/m", "tournamentId", "cup"));
        when(result.getData()).thenReturn(values); return result;
    }
    private WaitingActivity start() {
        controller = Robolectric.buildActivity(WaitingActivity.class,
            new Intent().putExtra("inviteId", "invitation")).setup().visible();
        shadowOf(Looper.getMainLooper()).idle(); return controller.get();
    }
    @After public void cleanup() {
        if (controller != null) controller.pause().stop().destroy();
        age.close(); functionsStatic.close(); storeStatic.close(); authStatic.close();
    }
    @Test public void initialReadFailureShowsRetryAndCanRecover() {
        when(inviteRef.get(Source.SERVER)).thenReturn(Tasks.forException(new FirebaseFirestoreException("test", FirebaseFirestoreException.Code.UNAVAILABLE)));
        WaitingActivity activity = start();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.retryInviteBtn).getVisibility());
        when(inviteRef.get(Source.SERVER)).thenReturn(Tasks.forResult(invite));
        activity.findViewById(R.id.retryInviteBtn).performClick(); shadowOf(Looper.getMainLooper()).idle();
        assertEquals(View.GONE, activity.findViewById(R.id.retryInviteBtn).getVisibility());
        assertNotNull(inviteEvents.get());
    }
    @Test public void cancellationElsewhereClosesWaitingWithoutLaunchingGame() {
        WaitingActivity activity = start();
        when(invite.getString("status")).thenReturn("cancelled");
        inviteEvents.get().onEvent(invite, null);
        assertTrue(activity.isFinishing());
        assertNull(shadowOf(activity).getNextStartedActivity());
        verify(cancelCall, never()).call(any());
    }
    @Test public void expiryClosesAndDoesNotLaunchGame() {
        WaitingActivity activity = start();
        when(invite.getString("status")).thenReturn("expired");
        inviteEvents.get().onEvent(invite, null);
        assertTrue(activity.isFinishing());
    }
    @Test public void listenerFailureHasRetryAndDoesNotCancelServerInvite() {
        try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
        WaitingActivity activity = start();
        inviteEvents.get().onEvent(null, new FirebaseFirestoreException("test", FirebaseFirestoreException.Code.UNAVAILABLE));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.retryInviteBtn).getVisibility());
        verify(inviteRegistration).remove(); verify(cancelCall, never()).call(any());
        activity.findViewById(R.id.retryInviteBtn).performClick(); shadowOf(Looper.getMainLooper()).idle();
        assertEquals(View.GONE, activity.findViewById(R.id.retryInviteBtn).getVisibility());
        diagnostics.verify(() -> InvitationDiagnostics.record(activity, "cup", "failed", "failure", "network", "none"));
        }
    }
    @Test public void acceptanceLaunchesTheGameOnlyOnce() {
        WaitingActivity activity = start();
        when(invite.getString("status")).thenReturn("accepted");
        when(invite.getString("matchPath")).thenReturn("tournaments/cup/matches/m");
        inviteEvents.get().onEvent(invite, null);
        DocumentSnapshot match = mock(DocumentSnapshot.class);
        when(match.exists()).thenReturn(true); when(match.getString("player0")).thenReturn("sender");
        when(match.getString("status")).thenReturn("active");
        EventListener<DocumentSnapshot> event = matchEvents.get(); event.onEvent(match, null); event.onEvent(match, null);
        assertEquals(GameActivity.class.getName(), shadowOf(activity).getNextStartedActivity().getComponent().getClassName());
        assertNull(shadowOf(activity).getNextStartedActivity());
    }
    @Test public void homeAndRecreationDoNotCancelAndReloadServerState() {
        start(); controller.pause().stop();
        verify(cancelCall, never()).call(any()); verify(inviteRegistration).remove();
        controller.restart().resume().visible(); shadowOf(Looper.getMainLooper()).idle();
        verify(inviteRef, times(2)).get(Source.SERVER);
        controller.recreate(); shadowOf(Looper.getMainLooper()).idle();
        verify(cancelCall, never()).call(any());
        verify(inviteRef, atLeast(3)).get(Source.SERVER);
    }
    @Test public void backRequiresConfirmationAndDuplicateCancellationIsDebounced() {
        WaitingActivity activity = start();
        activity.getOnBackPressedDispatcher().onBackPressed();
        AlertDialog dialog = (AlertDialog) ShadowAlertDialog.getLatestDialog();
        assertNotNull(dialog); verify(cancelCall, never()).call(any());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        verify(cancelCall, never()).call(any());
        TaskCompletionSource<HttpsCallableResult> pending = new TaskCompletionSource<>();
        when(cancelCall.call(any())).thenReturn(pending.getTask());
        activity.findViewById(R.id.cancelInviteBtn).performClick();
        activity.findViewById(R.id.cancelInviteBtn).performClick();
        verify(cancelCall, times(1)).call(any());
    }
    @Test public void processRecreationRestoresPendingInvitationWithoutMutation() {
        start(); controller.pause().stop().destroy(); controller = null;
        WaitingActivity second = start();
        assertFalse(second.isFinishing());
        verify(inviteRef, times(2)).get(Source.SERVER); verify(cancelCall, never()).call(any());
    }
    @Test public void stalledServerClockReadHasBoundedRetryState() {
        TaskCompletionSource<HttpsCallableResult> pending = new TaskCompletionSource<>();
        when(statusCall.call(any())).thenReturn(pending.getTask());
        WaitingActivity activity = start();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(31));
        assertEquals(View.VISIBLE, activity.findViewById(R.id.retryInviteBtn).getVisibility());
    }
    @Test public void countdownExpiresUsingServerAnchor() {
        WaitingActivity activity = start();
        assertEquals("03:00", ((android.widget.TextView) activity.findViewById(R.id.countdown)).getText().toString());
        // The clock boundary is tested independently; UI updates poll once per second.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(179));
        assertFalse(activity.isFinishing());
        verify(expireCall, never()).call(any());
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
        verify(expireCall).call(any()); assertTrue(activity.isFinishing());
    }
}
