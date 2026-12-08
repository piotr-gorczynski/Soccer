package piotr_gorczynski.soccer2;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.SnapshotMetadata;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.mockito.Mockito.*;

/** Exercises the actual committed-snapshot producer without starting a game or writing results. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class, sdk = 34)
public class InvitationMatchTelemetryTest {
    private GameActivity activity(String path) throws Exception {
        GameActivity activity = Robolectric.buildActivity(GameActivity.class).get();
        DocumentReference ref = mock(DocumentReference.class);
        when(ref.getPath()).thenReturn(path);
        set(activity, "matchRef", ref);
        // The telemetry precedes this existing rendering guard; no game engine/network is needed.
        set(activity, "gameEnded", true);
        return activity;
    }
    private void set(GameActivity activity, String name, Object value) throws Exception {
        Field field = GameActivity.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(activity, value);
    }
    private DocumentSnapshot snapshot(String status, boolean localWrite) {
        DocumentSnapshot snapshot = mock(DocumentSnapshot.class);
        SnapshotMetadata metadata = mock(SnapshotMetadata.class);
        when(snapshot.exists()).thenReturn(true);
        when(snapshot.getString("status")).thenReturn(status);
        when(snapshot.getMetadata()).thenReturn(metadata);
        when(metadata.hasPendingWrites()).thenReturn(localWrite);
        return snapshot;
    }
    private void update(GameActivity activity, DocumentSnapshot snapshot, FirebaseFirestoreException error) throws Exception {
        Method method = GameActivity.class.getDeclaredMethod("onClockUpdate", DocumentSnapshot.class, FirebaseFirestoreException.class);
        method.setAccessible(true);
        method.invoke(activity, snapshot, error);
    }
    @Test public void activeAndLegacyPlayingShareOneStartedObservationAndCompletionIsSeparate() throws Exception {
        GameActivity activity = activity("tournaments/cup/matches/m");
        try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
            update(activity, snapshot("active", false), null);
            update(activity, snapshot("playing", false), null);
            update(activity, snapshot("completed", false), null);
            update(activity, snapshot("completed", false), null);
            diagnostics.verify(() -> InvitationDiagnostics.record(activity, "cup", "match_started", "success", "none", "none"), times(1));
            diagnostics.verify(() -> InvitationDiagnostics.record(activity, "cup", "match_completed", "success", "none", "none"), times(1));
            diagnostics.verifyNoMoreInteractions();
        }
    }
    @Test public void uncommittedScheduledMissingAndErrorSnapshotsDoNotCountAsMatches() throws Exception {
        GameActivity activity = activity("tournaments/cup/matches/m");
        try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
            update(activity, snapshot("active", true), null);
            update(activity, snapshot("completed", true), null);
            update(activity, snapshot("scheduled", false), null);
            DocumentSnapshot missing = mock(DocumentSnapshot.class);
            update(activity, missing, null);
            update(activity, null, new FirebaseFirestoreException("test", FirebaseFirestoreException.Code.UNAVAILABLE));
            diagnostics.verifyNoInteractions();
        }
    }
    @Test public void friendlyGamesDoNotEmitTournamentMatchStages() throws Exception {
        GameActivity activity = activity("matches/friendly");
        try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
            update(activity, snapshot("active", false), null);
            update(activity, snapshot("completed", false), null);
            diagnostics.verifyNoInteractions();
        }
    }
    @Test public void completedRevisitIsAnotherClientObservationNotAnExactlyOnceCompletion() throws Exception {
        GameActivity first = activity("tournaments/cup/matches/m");
        GameActivity revisit = activity("tournaments/cup/matches/m");
        try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
            update(first, snapshot("completed", false), null);
            update(revisit, snapshot("completed", false), null);
            diagnostics.verify(() -> InvitationDiagnostics.record(first, "cup", "match_completed", "success", "none", "none"));
            diagnostics.verify(() -> InvitationDiagnostics.record(revisit, "cup", "match_completed", "success", "none", "none"));
        }
    }
}
