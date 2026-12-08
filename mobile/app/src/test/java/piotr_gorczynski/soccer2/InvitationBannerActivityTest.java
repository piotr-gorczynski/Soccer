package piotr_gorczynski.soccer2;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import java.time.Duration;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=34)
public class InvitationBannerActivityTest {
 public static class Host extends InvitationsActivity {
  static InvitationBannerControllerTest.Source source;
  @Override protected void onCreate(Bundle state){setTheme(androidx.appcompat.R.style.Theme_AppCompat_NoActionBar);super.onCreate(state);}
  @Override protected InvitationBannerController.Source bannerSource(){return source;}
 }
 MockedStatic<FirebaseAuth> authStatic;MockedStatic<FirebaseFirestore> dbStatic;MockedStatic<GlobalAgePolicy> age;
 ActivityController<Host> activity;InvitationBannerControllerTest.Source source;
 @Before public void setup(){authStatic=mockStatic(FirebaseAuth.class);dbStatic=mockStatic(FirebaseFirestore.class);age=mockStatic(GlobalAgePolicy.class);age.when(()->GlobalAgePolicy.canEnter(any())).thenReturn(true);
  FirebaseAuth auth=mock(FirebaseAuth.class);FirebaseUser user=mock(FirebaseUser.class);when(auth.getCurrentUser()).thenReturn(user);when(auth.getUid()).thenReturn("recipient");when(user.getUid()).thenReturn("recipient");authStatic.when(FirebaseAuth::getInstance).thenReturn(auth);
  dbStatic.when(FirebaseFirestore::getInstance).thenReturn(mock(FirebaseFirestore.class,RETURNS_DEEP_STUBS));source=new InvitationBannerControllerTest.Source();Host.source=source;
 }
 @After public void cleanup(){if(activity!=null)activity.pause().stop().destroy();age.close();dbStatic.close();authStatic.close();}
 Intent intent(String id){return new Intent(org.robolectric.RuntimeEnvironment.getApplication(),Host.class).putExtra("inviteId",id).putExtra("fromNickname","Opponent").putExtra("invitationSource","notification").setData(Uri.parse("soccer-invitation://test/invitation/"+id));}
 void start(){activity=Robolectric.buildActivity(Host.class,intent("one")).setup().visible();shadowOf(Looper.getMainLooper()).idle();}
 TextView banner(){return activity.get().findViewById(R.id.focusedInvitationStatus);}
 @Test public void repeatedListSnapshotsRecordViewedOncePerActivity() {
  var query = FirebaseFirestore.getInstance().collection("invitations")
    .whereEqualTo("to", "recipient").whereEqualTo("status", "pending").orderBy("expireAt");
  var events = new java.util.concurrent.atomic.AtomicReference<com.google.firebase.firestore.EventListener<com.google.firebase.firestore.QuerySnapshot>>();
  when(query.addSnapshotListener(org.mockito.ArgumentMatchers.<com.google.firebase.firestore.EventListener<com.google.firebase.firestore.QuerySnapshot>>any()))
    .thenAnswer(call -> { events.set(call.getArgument(0)); return mock(com.google.firebase.firestore.ListenerRegistration.class); });
  var item = mock(com.google.firebase.firestore.QueryDocumentSnapshot.class);
  when(item.getId()).thenReturn("incoming");
  when(item.getString("tournamentId")).thenReturn("cup");
  var snapshot = mock(com.google.firebase.firestore.QuerySnapshot.class);
  when(snapshot.iterator()).thenAnswer(call -> java.util.List.of(item).iterator());
  try (var diagnostics = mockStatic(InvitationDiagnostics.class)) {
   start();
   assertNotNull(events.get());
   events.get().onEvent(snapshot, null);
   events.get().onEvent(snapshot, null);
   diagnostics.verify(() -> InvitationDiagnostics.record(activity.get(), "cup", "viewed", "success", "none", "none"), times(1));
  }
 }
 @Test public void accessGateRedirectDoesNotStartBannerRequests(){age.when(()->GlobalAgePolicy.canEnter(any())).thenReturn(false);start();assertTrue(activity.get().isFinishing());assertTrue(source.reads.isEmpty());assertTrue(source.watches.isEmpty());}
 @Test public void actualScreenHidesCancelledBannerAndConsumesNotification(){start();source.pending(0);assertEquals(View.VISIBLE,banner().getVisibility());source.watches.get(0).status.accept("cancelled");assertEquals(View.GONE,banner().getVisibility());assertFalse(activity.get().getIntent().hasExtra("inviteId"));assertNull(activity.get().getIntent().getData());shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60));assertEquals(View.GONE,banner().getVisibility());}
 @Test public void actualExpiredTextSurvivesThirtySecondTimeout(){start();source.reply(0,"expired",90000,100000);assertEquals(activity.get().getString(R.string.invite_expired),banner().getText().toString());shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(60));assertEquals(activity.get().getString(R.string.invite_expired),banner().getText().toString());}
 @Test public void acceptedWithPastDeadlineDoesNotRenderExpiredOnReturn(){start();source.reply(0,"accepted",90000,100000);assertEquals(View.GONE,banner().getVisibility());activity.pause().stop().restart().resume().visible();assertEquals(View.GONE,banner().getVisibility());assertEquals(1,source.reads.size());}
 @Test public void consumedAcceptedFocusSurvivesActivityRecreation(){start();source.reply(0,"accepted",0,0);activity.recreate();assertEquals(View.GONE,banner().getVisibility());assertFalse(activity.get().getIntent().hasExtra("inviteId"));assertEquals(1,source.reads.size());}
 @Test public void knownExpiredFocusSurvivesRecreationWithoutNetworkRead(){start();source.reply(0,"expired",90000,100000);activity.recreate();assertEquals(activity.get().getString(R.string.invite_expired),banner().getText().toString());assertEquals(1,source.reads.size());}
 @Test public void oldResponseDoesNotClearNewNotificationIntent(){start();activity.get().onNewIntent(intent("two"));source.pending(1);source.reply(0,"accepted",0,0);assertEquals("two",activity.get().getIntent().getStringExtra("inviteId"));assertTrue(banner().getText().toString().contains("Opponent"));}
}
