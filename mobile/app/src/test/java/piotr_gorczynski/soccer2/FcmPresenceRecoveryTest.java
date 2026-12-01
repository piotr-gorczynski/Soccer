package piotr_gorczynski.soccer2;

import android.os.Looper;
import androidx.work.WorkManager;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import java.lang.reflect.Field;
import java.util.Map;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = FcmPresenceRecoveryTest.TestApp.class, sdk = 34)
public class FcmPresenceRecoveryTest {
    public static class TestApp extends SoccerApp { @Override public void onCreate() {} }
    TestApp app;
    FirebaseAuth auth;
    FirebaseDatabase database;
    DatabaseReference presence;
    DocumentReference profile;
    WorkManager work;
    TaskCompletionSource<Void> saved, presenceSaved;
    MockedStatic<FirebaseAuth> authStatic;
    MockedStatic<FirebaseFirestore> firestoreStatic;
    MockedStatic<FirebaseDatabase> databaseStatic;
    MockedStatic<WorkManager> workStatic;

    void field(String name, Object value) throws Exception {
        Field f = SoccerApp.class.getDeclaredField(name); f.setAccessible(true); f.set(app, value);
    }
    void idle() { Shadows.shadowOf(Looper.getMainLooper()).idle(); }
    void complete() { saved.setResult(null); idle(); }
    @Before public void setup() throws Exception {
        app = (TestApp) RuntimeEnvironment.getApplication();
        auth = mock(FirebaseAuth.class); when(auth.getUid()).thenReturn("player");
        FirebaseFirestore firestore = mock(FirebaseFirestore.class);
        CollectionReference users = mock(CollectionReference.class);
        profile = mock(DocumentReference.class);
        when(firestore.collection("users")).thenReturn(users); when(users.document("player")).thenReturn(profile);
        saved = new TaskCompletionSource<>(); when(profile.set(anyMap(), any(SetOptions.class))).thenReturn(saved.getTask());
        database = mock(FirebaseDatabase.class); presence = mock(DatabaseReference.class);
        when(presence.getKey()).thenReturn("player");
        presenceSaved = new TaskCompletionSource<>(); when(presence.updateChildren(anyMap())).thenReturn(presenceSaved.getTask());
        when(database.getReference(".info/connected")).thenReturn(mock(DatabaseReference.class));
        work = mock(WorkManager.class);
        authStatic = mockStatic(FirebaseAuth.class); authStatic.when(FirebaseAuth::getInstance).thenReturn(auth);
        firestoreStatic = mockStatic(FirebaseFirestore.class); firestoreStatic.when(FirebaseFirestore::getInstance).thenReturn(firestore);
        databaseStatic = mockStatic(FirebaseDatabase.class); databaseStatic.when(FirebaseDatabase::getInstance).thenReturn(database);
        workStatic = mockStatic(WorkManager.class); workStatic.when(() -> WorkManager.getInstance(app)).thenReturn(work);
        field("userStatusDbRef", presence); field("appInForeground", true);
    }
    @After public void cleanup() {
        workStatic.close(); databaseStatic.close(); firestoreStatic.close(); authStatic.close();
    }
    @SuppressWarnings({"rawtypes", "unchecked"}) Map<String, Object> update() {
        ArgumentCaptor<Map> capture = ArgumentCaptor.forClass(Map.class);
        verify(presence).updateChildren(capture.capture()); return capture.getValue();
    }
    @Test public void foregroundRestoresOnlineOnlyAfterSuccessfulRegistrationWrite() {
        app.saveFcmInstallationId("player", "private-fid");
        verifyNoInteractions(database);
        verify(presence, never()).updateChildren(anyMap());
        complete(); Map<String, Object> restored = update();
        assertEquals("online", restored.get("state"));
        assertEquals(ServerValue.TIMESTAMP, restored.get("last_heartbeat"));
        assertTrue(restored.containsKey("offline_reason")); assertNull(restored.get("offline_reason"));
        assertNull(restored.get("offline_marked_at"));
        verify(work).cancelUniqueWork("presence-heartbeat");
        presenceSaved.setResult(null); idle(); verify(database, never()).goOffline();
    }
    @Test public void backgroundRestoresLastSeenSchedulesHeartbeatAndWaitsForWriteAck() throws Exception {
        field("appInForeground", false); app.saveFcmInstallationId("player", "private-fid"); complete();
        Map<String, Object> restored = update(); assertEquals("offline", restored.get("state"));
        assertEquals(ServerValue.TIMESTAMP, restored.get("last_heartbeat"));
        verify(work).enqueueUniquePeriodicWork(eq("presence-heartbeat"), any(), any());
        verify(database, never()).goOffline(); presenceSaved.setResult(null); idle(); verify(database).goOffline();
    }
    @Test public void registrationWriteFailureCannotRestorePresence() {
        app.saveFcmInstallationId("player", "private-fid"); saved.setException(new Exception("unavailable")); idle();
        verify(presence, never()).updateChildren(anyMap()); verifyNoInteractions(database, work);
    }
    @Test public void logoutBeforeRegistrationAckCannotResurrectPresence() throws Exception {
        app.saveFcmInstallationId("player", "private-fid"); when(auth.getUid()).thenReturn(null);
        field("userStatusDbRef", null); complete(); verify(presence, never()).updateChildren(anyMap());
        verifyNoInteractions(database, work);
    }
    @Test public void accountSwitchBeforeRegistrationAckCannotUpdateOldPresence() {
        app.saveFcmInstallationId("player", "private-fid"); when(auth.getUid()).thenReturn("other"); complete();
        verify(presence, never()).updateChildren(anyMap()); verifyNoInteractions(database, work);
    }
    @Test public void sameUidNewSessionRejectsOldCallback() throws Exception {
        app.saveFcmInstallationId("player", "private-fid");
        field("userStatusDbRef", mock(DatabaseReference.class)); complete();
        verify(presence, never()).updateChildren(anyMap()); verifyNoInteractions(database, work);
    }
    @Test public void pendingCleanupRejectsRegistrationCallback() throws Exception {
        app.saveFcmInstallationId("player", "private-fid");
        Field f = SoccerApp.class.getDeclaredField("fcmCleanup"); f.setAccessible(true);
        ((FcmCleanupGate) f.get(app)).run(() -> new TaskCompletionSource<Void>().getTask());
        complete(); verify(presence, never()).updateChildren(anyMap()); verifyNoInteractions(database, work);
    }
    @Test public void usesVisibilityWhenRegistrationCompletes() throws Exception {
        app.saveFcmInstallationId("player", "private-fid"); field("appInForeground", false); complete();
        assertEquals("offline", update().get("state"));
    }
    @Test public void returningToForegroundBeforePresenceAckDoesNotDisconnectDatabase() throws Exception {
        field("appInForeground", false); app.saveFcmInstallationId("player", "private-fid"); complete();
        field("appInForeground", true); presenceSaved.setResult(null); idle(); verify(database, never()).goOffline();
    }
    @Test public void oldAckCannotDisconnectNewerBackgroundTransitionWrite() throws Exception {
        app.saveFcmInstallationId("player", "private-fid"); complete();
        field("appInForeground", false); field("presenceLifecycleVersion", 1L);
        presenceSaved.setResult(null); idle(); verify(database, never()).goOffline();
    }
}
