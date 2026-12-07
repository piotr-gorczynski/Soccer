package piotr_gorczynski.soccer2;

import android.content.Context;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=android.app.Application.class)
public class DeletedProfileLoginTest {
    private final Context context = ApplicationProvider.getApplicationContext();

    @Test public void deletedProfileEndsOnlyMatchingSessionAndPreservesLanguage() {
        FirebaseAuth auth = mock(FirebaseAuth.class);
        FirebaseUser user = mock(FirebaseUser.class);
        when(auth.getCurrentUser()).thenReturn(user);
        when(user.getUid()).thenReturn("deleted-user");
        DocumentSnapshot profile = mock(DocumentSnapshot.class);
        when(profile.exists()).thenReturn(true);
        when(profile.get("accountDeleted")).thenReturn(true);
        var prefs = context.getSharedPreferences(LanguageManager.PREFS_FILE, Context.MODE_PRIVATE);
        prefs.edit().clear().putString("uid", "deleted-user").putString("nickname", "Old")
                .putString("language_code", "pl").commit();
        PendingLoginSuccess.begin(context, "deleted-user", "facebook");
        var callback = mock(FirebaseAuthManager.LoginCallback.class);
        try (MockedStatic<FirebaseAuth> sdk = mockStatic(FirebaseAuth.class)) {
            sdk.when(FirebaseAuth::getInstance).thenReturn(auth);
            assertTrue(new FirebaseAuthManager(context).rejectDeletedProfile(profile, "deleted-user", "facebook", callback));
            verify(auth).signOut();
            verify(callback).onLoginFailure(context.getString(R.string.login_profile_deleted));
            verify(callback, never()).onLoginSuccess();
            assertNull(prefs.getString("uid", null));
            assertNull(prefs.getString("nickname", null));
            assertEquals("pl", prefs.getString("language_code", null));
            assertNull(PendingLoginSuccess.attempt(context, "deleted-user"));
        }
    }

    @Test public void activeAndMissingProfilesAreNotTreatedAsDeleted() {
        FirebaseAuth auth = mock(FirebaseAuth.class);
        FirebaseUser user = mock(FirebaseUser.class);
        when(auth.getCurrentUser()).thenReturn(user);
        when(user.getUid()).thenReturn("current");
        var callback = mock(FirebaseAuthManager.LoginCallback.class);
        try (MockedStatic<FirebaseAuth> sdk = mockStatic(FirebaseAuth.class)) {
            sdk.when(FirebaseAuth::getInstance).thenReturn(auth);
            var manager = new FirebaseAuthManager(context);
            for (Object flag : new Object[] {null, false, "true"}) {
                DocumentSnapshot profile = mock(DocumentSnapshot.class);
                when(profile.exists()).thenReturn(true);
                when(profile.get("accountDeleted")).thenReturn(flag);
                assertFalse(manager.rejectDeletedProfile(profile, "current", "facebook", callback));
            }
            assertFalse(manager.rejectDeletedProfile(mock(DocumentSnapshot.class), "current", "facebook", callback));
            verify(auth, never()).signOut();
            verifyNoInteractions(callback);
        }
    }

    @Test public void staleDeletedProfileCannotSignOutAnotherUser() {
        FirebaseAuth auth = mock(FirebaseAuth.class);
        FirebaseUser current = mock(FirebaseUser.class);
        when(auth.getCurrentUser()).thenReturn(current);
        when(current.getUid()).thenReturn("new-user");
        DocumentSnapshot profile = mock(DocumentSnapshot.class);
        when(profile.exists()).thenReturn(true);
        when(profile.get("accountDeleted")).thenReturn(true);
        try (MockedStatic<FirebaseAuth> sdk = mockStatic(FirebaseAuth.class)) {
            sdk.when(FirebaseAuth::getInstance).thenReturn(auth);
            assertTrue(new FirebaseAuthManager(context).rejectDeletedProfile(profile, "old-user", "facebook",
                    mock(FirebaseAuthManager.LoginCallback.class)));
            verify(auth, never()).signOut();
        }
    }

    @Test public void anonymousReadRejectsDeletedBeforeWritingButReadErrorsStayOrdinaryFailures() {
        FirebaseAuth auth = mock(FirebaseAuth.class);
        FirebaseUser user = mock(FirebaseUser.class);
        when(auth.getCurrentUser()).thenReturn(user);
        when(user.getUid()).thenReturn("current");
        when(auth.signInAnonymously()).thenReturn(Tasks.forResult(mock(AuthResult.class)));
        FirebaseFirestore db = mock(FirebaseFirestore.class, RETURNS_DEEP_STUBS);
        DocumentReference ref = db.collection("users").document("current");
        DocumentSnapshot profile = mock(DocumentSnapshot.class);
        when(profile.exists()).thenReturn(true);
        when(profile.get("accountDeleted")).thenReturn(true);
        when(ref.get(Source.SERVER)).thenReturn(Tasks.forResult(profile));
        try (MockedStatic<FirebaseAuth> sdk = mockStatic(FirebaseAuth.class);
             MockedStatic<FirebaseFirestore> store = mockStatic(FirebaseFirestore.class);
             MockedStatic<AnalyticsUserIdentity> identity = mockStatic(AnalyticsUserIdentity.class)) {
            sdk.when(FirebaseAuth::getInstance).thenReturn(auth);
            store.when(FirebaseFirestore::getInstance).thenReturn(db);
            var manager = new FirebaseAuthManager(context);
            var callback = mock(FirebaseAuthManager.LoginCallback.class);
            manager.loginAnonymously(callback);
            shadowOf(Looper.getMainLooper()).idle();
            verify(ref, never()).set(anyMap(), any(SetOptions.class));
            verify(auth).signOut();
            verify(callback).onLoginFailure(context.getString(R.string.login_profile_deleted));
            verify(callback, never()).onLoginSuccess();
            for (var code : new FirebaseFirestoreException.Code[] {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.UNAVAILABLE}) {
                clearInvocations(auth, callback);
                when(ref.get(Source.SERVER)).thenReturn(Tasks.forException(new FirebaseFirestoreException("test", code)));
                manager.loginAnonymously(callback);
                shadowOf(Looper.getMainLooper()).idle();
                verify(auth, never()).signOut();
                verify(callback, never()).onLoginFailure(context.getString(R.string.login_profile_deleted));
                verify(callback).onLoginFailure(contains("Failed to verify user profile"));
                verify(callback, never()).onLoginSuccess();
            }
        }
    }
}
