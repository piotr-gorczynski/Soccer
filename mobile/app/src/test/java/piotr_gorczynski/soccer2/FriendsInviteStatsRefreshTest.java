package piotr_gorczynski.soccer2;

import android.os.Bundle;
import android.os.Looper;
import android.view.LayoutInflater;
import android.widget.FrameLayout;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class, sdk=34)
public class FriendsInviteStatsRefreshTest {
    public static class Host extends FriendsListActivity {
        @Override protected void onCreate(Bundle state) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat_NoActionBar);
            super.onCreate(state);
        }
    }
    MockedStatic<FirebaseFirestore> firestore;
    MockedStatic<FirebaseAuth> authentication;
    MockedStatic<GlobalAgePolicy> age;
    FirebaseFirestore db;
    ActivityController<Host> activity;

    @Before public void setup() {
        db=mock(FirebaseFirestore.class, RETURNS_DEEP_STUBS);
        firestore=mockStatic(FirebaseFirestore.class);
        firestore.when(FirebaseFirestore::getInstance).thenReturn(db);
        authentication=mockStatic(FirebaseAuth.class);
        FirebaseAuth auth=mock(FirebaseAuth.class);
        FirebaseUser user=mock(FirebaseUser.class);
        when(auth.getCurrentUser()).thenReturn(user);
        when(auth.getUid()).thenReturn("sender");
        when(user.getUid()).thenReturn("sender");
        authentication.when(FirebaseAuth::getInstance).thenReturn(auth);
        age=mockStatic(GlobalAgePolicy.class);
        age.when(()->GlobalAgePolicy.canEnter(any())).thenReturn(true);
        QuerySnapshot empty=mock(QuerySnapshot.class);
        when(empty.getDocuments()).thenReturn(List.of());
        when(db.collection("users").document("sender").collection("friends").get())
                .thenReturn(Tasks.forResult(empty));
    }
    @After public void cleanup() {
        if(activity!=null) activity.pause().stop().destroy();
        age.close(); authentication.close(); firestore.close();
    }
    @Test public void returningToSameFriendsScreenInvalidatesCountersOnEveryResume() {
        activity=Robolectric.buildActivity(Host.class).setup();
        FriendAdapter adapter=mock(FriendAdapter.class);
        ReflectionHelpers.setField(activity.get(),"adapter",adapter);
        // The same parent instance resumes after either cancellation or expiry.
        activity.pause().stop().start().resume();
        verify(adapter).invalidateInviteStats();
        activity.pause().stop().start().resume();
        verify(adapter,times(2)).invalidateInviteStats();
    }

    private FriendAdapter adapter() {
        return new FriendAdapter(RuntimeEnvironment.getApplication(), uid->{}, uid->{}, "sender");
    }
    private void fetch(FriendAdapter adapter) {
        var context=RuntimeEnvironment.getApplication();
        var holder=new FriendAdapter.VH(LayoutInflater.from(context)
                .inflate(R.layout.item_friend,new FrameLayout(context),false));
        ReflectionHelpers.callInstanceMethod(adapter,"fetchInviteStats",
                ReflectionHelpers.ClassParameter.from(String.class,"friend"),
                ReflectionHelpers.ClassParameter.from(FriendAdapter.VH.class,holder));
    }
    @SuppressWarnings("unchecked") private Map<String,String> cache(FriendAdapter adapter) {
        return ReflectionHelpers.getField(adapter,"inviteStatsCache");
    }
    private QuerySnapshot snapshot(String status) {
        QuerySnapshot snapshot=mock(QuerySnapshot.class);
        QueryDocumentSnapshot invite=mock(QueryDocumentSnapshot.class);
        when(invite.getString("status")).thenReturn(status);
        when(snapshot.iterator()).thenAnswer(call->List.of(invite).iterator());
        return snapshot;
    }
    private void staleCallbackDoesNotReplaceNewCounts(boolean failed) {
        FriendAdapter adapter=adapter();
        TaskCompletionSource<QuerySnapshot> old=new TaskCompletionSource<>();
        QuerySnapshot empty=mock(QuerySnapshot.class);
        when(empty.iterator()).thenAnswer(call->List.<QueryDocumentSnapshot>of().iterator());
        QuerySnapshot fresh=snapshot("cancelled");
        when(db.collection("invitations").whereEqualTo("from","sender")
                .whereEqualTo("to","friend").get()).thenReturn(old.getTask(),Tasks.forResult(fresh));
        when(db.collection("invitations").whereEqualTo("from","friend")
                .whereEqualTo("to","sender").get()).thenReturn(Tasks.forResult(empty));
        cache(adapter).put("friend","old cached count");
        fetch(adapter);
        adapter.invalidateInviteStats();
        assertTrue(cache(adapter).isEmpty());
        fetch(adapter);
        shadowOf(Looper.getMainLooper()).idle();
        String updated=RuntimeEnvironment.getApplication().getString(R.string.invite_stats_format,1,0,0,0);
        assertEquals(updated,cache(adapter).get("friend"));
        if(failed) old.setException(new IllegalStateException("old request failed"));
        else old.setResult(snapshot("accepted"));
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(updated,cache(adapter).get("friend"));
    }
    @Test public void lateSuccessCannotRestoreStaleCountsAfterRefresh() { staleCallbackDoesNotReplaceNewCounts(false); }
    @Test public void lateFailureCannotReplaceFreshCountsWithZero() { staleCallbackDoesNotReplaceNewCounts(true); }
}
