package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import java.util.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=34)
public class TournamentParticipantsTest {
    public static class Host extends TournamentResultsActivity {
        @Override protected void onCreate(Bundle state) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat_NoActionBar); super.onCreate(state);
        }
    }
    MockedStatic<FirebaseFirestore> firestore;
    MockedStatic<FirebaseAuth> authentication;
    MockedStatic<GlobalAgePolicy> age;
    MockedStatic<PlayerModeration> moderation;
    MockedStatic<com.google.firebase.database.FirebaseDatabase> realtime;
    com.google.firebase.database.FirebaseDatabase database;
    FirebaseFirestore db;
    ActivityController<Host> screen;
    @Before public void setup() {
        db=mock(FirebaseFirestore.class,RETURNS_DEEP_STUBS);
        firestore=mockStatic(FirebaseFirestore.class);firestore.when(FirebaseFirestore::getInstance).thenReturn(db);
        authentication=mockStatic(FirebaseAuth.class);authentication.when(FirebaseAuth::getInstance).thenReturn(mock(FirebaseAuth.class));
        age=mockStatic(GlobalAgePolicy.class);age.when(()->GlobalAgePolicy.canEnter(any())).thenReturn(true);
        moderation=mockStatic(PlayerModeration.class);
        database=mock(com.google.firebase.database.FirebaseDatabase.class,RETURNS_DEEP_STUBS);
        realtime=mockStatic(com.google.firebase.database.FirebaseDatabase.class);
        realtime.when(com.google.firebase.database.FirebaseDatabase::getInstance).thenReturn(database);
        DocumentSnapshot cup=mock(DocumentSnapshot.class);when(cup.exists()).thenReturn(true);when(cup.getString("name")).thenReturn("Cup");
        when(db.collection("tournaments").document("cup").get()).thenReturn(Tasks.forResult(cup));
    }
    @After public void cleanup() {
        if(screen!=null) screen.pause().stop().destroy();
        realtime.close();moderation.close();age.close();authentication.close();firestore.close();
    }
    QuerySnapshot snapshot(List<QueryDocumentSnapshot> docs) {
        QuerySnapshot snap=mock(QuerySnapshot.class);when(snap.iterator()).thenAnswer(call->docs.iterator());return snap;
    }
    void start() {
        Intent intent=new Intent(RuntimeEnvironment.getApplication(),Host.class).putExtra("tournamentId","cup")
                .putExtra(TournamentResultsActivity.EXTRA_PARTICIPANTS_ONLY,true);
        screen=Robolectric.buildActivity(Host.class,intent).setup();shadowOf(Looper.getMainLooper()).idle();
    }
    @Test public void buttonOnlyAppearsForRegisteringAndOpensSelectedTournament() {
        ActivityController<Activity> host=Robolectric.buildActivity(Activity.class).setup();
        try {
            List<DocumentSnapshot> cups=new ArrayList<>();DocumentSnapshot cup=mock(DocumentSnapshot.class);
            when(cup.getId()).thenReturn("cup");when(cup.getString("name")).thenReturn("Cup");
            when(cup.getString("status")).thenReturn("registering");
            when(cup.getTimestamp("registrationDeadline")).thenReturn(new Timestamp(new Date(System.currentTimeMillis()+60000)));
            cups.add(cup);TournamentAdapter adapter=new TournamentAdapter(cups,d->{},d->{});
            var holder=adapter.onCreateViewHolder(new FrameLayout(host.get()),0);adapter.onBindViewHolder(holder,0);
            assertEquals(View.VISIBLE,holder.participantsBtn.getVisibility());
            assertEquals(host.get().getString(R.string.tournament_participants).toUpperCase(Locale.getDefault()),
                    holder.participantsBtn.getTransformationMethod().getTransformation(holder.participantsBtn.getText(),holder.participantsBtn).toString());
            holder.participantsBtn.performClick();Intent opened=shadowOf(host.get()).getNextStartedActivity();
            assertEquals("cup",opened.getStringExtra("tournamentId"));assertTrue(opened.getBooleanExtra(TournamentResultsActivity.EXTRA_PARTICIPANTS_ONLY,false));
            when(cup.getString("status")).thenReturn("running");adapter.onBindViewHolder(holder,0);
            assertEquals(View.GONE,holder.participantsBtn.getVisibility());assertFalse(holder.participantsBtn.hasOnClickListeners());
            TournamentAdapter ended=new TournamentAdapter(cups,d->{});ended.onBindViewHolder(holder,0);
            assertEquals(View.GONE,holder.participantsBtn.getVisibility());
        } finally {host.pause().stop().destroy();}
    }
    @Test public void participantsModeLoadsNamesInBatchesWithoutMatchesOrPayments() {
        List<QueryDocumentSnapshot> people=new ArrayList<>();
        for(int i=0;i<31;i++) {
            QueryDocumentSnapshot user=mock(QueryDocumentSnapshot.class);when(user.getId()).thenReturn("p"+i);when(user.exists()).thenReturn(true);
            when(user.getString("nickname")).thenReturn(i==0?"Alice":"Zed"+i);people.add(user);
        }
        QuerySnapshot participants=snapshot(people),profiles=snapshot(people);
        when(db.collection("tournaments").document("cup").collection("participants").get()).thenReturn(Tasks.forResult(participants));
        when(db.collection("users").whereIn(eq(FieldPath.documentId()),anyList()).get()).thenReturn(Tasks.forResult(profiles));
        start();RecyclerView list=screen.get().findViewById(R.id.standingsList);
        assertEquals(31,list.getAdapter().getItemCount());
        var adapter=(TournamentResultsActivity.StandingsAdapter)list.getAdapter();var row=adapter.onCreateViewHolder(list,0);adapter.onBindViewHolder(row,0);
        assertEquals("Alice",row.player.getText().toString());assertEquals(View.GONE,row.points.getVisibility());assertEquals(View.GONE,row.rank.getVisibility());
        assertEquals(View.GONE,screen.get().findViewById(R.id.paymentDetailsPanel).getVisibility());
        verify(db.collection("users"),times(2)).whereIn(eq(FieldPath.documentId()),anyList());
        verify(db.collection("tournaments").document("cup"),never()).collection("matches");verify(db,never()).collection("payments");
    }
    @Test public void emptyParticipantListHasLocalizedEmptyState() {
        QuerySnapshot empty=snapshot(List.of());
        when(db.collection("tournaments").document("cup").collection("participants").get()).thenReturn(Tasks.forResult(empty));
        start();TextView status=screen.get().findViewById(R.id.participantsStatus);
        assertEquals(View.VISIBLE,status.getVisibility());assertEquals(screen.get().getString(R.string.no_tournament_participants),status.getText().toString());
    }
    @Test public void participantReadFailureHasLocalizedError() {
        when(db.collection("tournaments").document("cup").collection("participants").get()).thenReturn(Tasks.forException(new IllegalStateException("test")));
        start();TextView status=screen.get().findViewById(R.id.participantsStatus);
        assertEquals(screen.get().getString(R.string.participants_load_error),status.getText().toString());
    }
    @Test public void normalResultsStillShowRankAndWins() {
        var entry=new TournamentResultsActivity.StandingEntry("player");entry.nickname="Player";entry.rank=2;entry.wins=3;
        var adapter=new TournamentResultsActivity.StandingsAdapter(List.of(entry));
        var parent=new FrameLayout(RuntimeEnvironment.getApplication());var row=adapter.onCreateViewHolder(parent,0);adapter.onBindViewHolder(row,0);
        assertEquals(View.VISIBLE,row.rank.getVisibility());assertEquals(View.VISIBLE,row.points.getVisibility());assertEquals("2",row.rank.getText().toString());
        assertEquals(parent.getResources().getQuantityString(R.plurals.wins_format,3,3),row.points.getText().toString());
        assertEquals(View.GONE,row.presence.getVisibility());
    }

    @Test public void tournamentButtonsShareRowAndWrapWhenSpaceRunsOut() {
        var context=RuntimeEnvironment.getApplication();
        View row=android.view.LayoutInflater.from(context).inflate(R.layout.item_tournament,new FrameLayout(context),false);
        View join=row.findViewById(R.id.joinBtn),leave=row.findViewById(R.id.leaveBtn),participants=row.findViewById(R.id.participantsBtn);
        participants.setVisibility(View.VISIBLE);
        row.measure(View.MeasureSpec.makeMeasureSpec(1000,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        row.layout(0,0,row.getMeasuredWidth(),row.getMeasuredHeight());
        assertEquals(join.getTop(),leave.getTop());assertEquals(join.getTop(),participants.getTop());
        int gap=(int)(8*context.getResources().getDisplayMetrics().density);
        int width=Math.max(participants.getMeasuredWidth(),join.getMeasuredWidth()+leave.getMeasuredWidth()+gap)
                +row.getPaddingLeft()+row.getPaddingRight()+1;
        row.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        row.layout(0,0,row.getMeasuredWidth(),row.getMeasuredHeight());
        assertTrue(participants.getTop()>join.getTop());
        assertTrue(participants.getRight()<=((View)participants.getParent()).getWidth());
    }

    @Test public void participantPresenceUsesLobbyStyleAndUpdatesWithoutInviteControls() {
        var entry=new TournamentResultsActivity.StandingEntry("player");entry.nickname="Player";
        var adapter=new TournamentResultsActivity.StandingsAdapter(List.of(entry),true);
        var parent=new FrameLayout(RuntimeEnvironment.getApplication());var row=adapter.onCreateViewHolder(parent,0);
        adapter.onBindViewHolder(row,0);
        assertEquals(View.VISIBLE,row.presence.getVisibility());
        assertEquals(12f,row.presence.getTextSize()/parent.getResources().getDisplayMetrics().scaledDensity,0.01f);
        var ref=database.getReference("status").child("player");
        var capture=org.mockito.ArgumentCaptor.forClass(com.google.firebase.database.ValueEventListener.class);
        verify(ref).addValueEventListener(capture.capture());var listener=capture.getValue();
        var snapshot=mock(com.google.firebase.database.DataSnapshot.class,RETURNS_DEEP_STUBS);
        when(snapshot.child("state").getValue(String.class)).thenReturn("online");
        listener.onDataChange(snapshot);adapter.onBindViewHolder(row,0);
        assertEquals(parent.getResources().getString(R.string.presence_online),row.presence.getText().toString());
        assertEquals(androidx.core.content.ContextCompat.getColor(parent.getContext(),R.color.colorGreenDark),row.presence.getCurrentTextColor());
        when(snapshot.child("state").getValue(String.class)).thenReturn("offline");
        when(snapshot.child("last_heartbeat").getValue(Long.class)).thenReturn(System.currentTimeMillis()-60000);
        listener.onDataChange(snapshot);adapter.onBindViewHolder(row,0);
        assertTrue(row.presence.getText().toString().contains("Last seen"));
        when(snapshot.child("last_heartbeat").getValue(Long.class)).thenReturn(0L);
        listener.onDataChange(snapshot);adapter.onBindViewHolder(row,0);
        assertEquals(parent.getResources().getString(R.string.presence_offline),row.presence.getText().toString());
        assertEquals(androidx.core.content.ContextCompat.getColor(parent.getContext(),R.color.colorGrey),row.presence.getCurrentTextColor());
        listener.onCancelled(com.google.firebase.database.DatabaseError.fromCode(com.google.firebase.database.DatabaseError.PERMISSION_DENIED));
        adapter.onBindViewHolder(row,0);
        assertEquals(parent.getResources().getString(R.string.presence_unavailable),row.presence.getText().toString());
        adapter.setPresenceActive(false);verify(ref).removeEventListener(listener);
        when(snapshot.child("state").getValue(String.class)).thenReturn("online");
        listener.onDataChange(snapshot);adapter.onBindViewHolder(row,0);
        assertEquals(parent.getResources().getString(R.string.menu_loading_message),row.presence.getText().toString());
    }
}
