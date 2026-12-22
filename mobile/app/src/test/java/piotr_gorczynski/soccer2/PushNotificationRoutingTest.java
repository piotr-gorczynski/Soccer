package piotr_gorczynski.soccer2;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import androidx.core.content.IntentCompat;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.messaging.RemoteMessage;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import piotr_gorczynski.soccer2.notifications.MyFirebaseMessagingService;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

/** Local callback/navigation simulations, not a claim of live FCM/device delivery. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=30,application=Application.class)
public class PushNotificationRoutingTest {
    Context app;
    @Before public void setup() {
        app=ApplicationProvider.getApplicationContext();
        app.getSharedPreferences("support_push_versions",0).edit().clear().commit();
    }
    RemoteMessage message(String type,String id) {
        String kind="support_ticket_updated".equals(type)?"support_reply":type;
        return new RemoteMessage.Builder("synthetic").addData("type",type).addData("pushMessageId",id)
            .addData("pushKind",kind).addData("tournamentId","cup").addData("inviteId","invitation")
            .addData("ticketId","ticket").addData("replyVersion","1").build();
    }
    @Test public void allFourCallbackTypesObserveReceiptAndPreserveOriginalTapDestination() {
        var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        try(var firebase=mockStatic(FirebaseAuth.class);var telemetry=mockStatic(PushTelemetry.class,CALLS_REAL_METHODS)) {
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            telemetry.when(()->PushTelemetry.received(any(),anyMap(),anyString())).thenAnswer(call->null);
            var service=Robolectric.buildService(MyFirebaseMessagingService.class).create().get();
            for(String type:new String[]{"invite","tournament_started","tournament_winner","support_ticket_updated"}) {
                var manager=app.getSystemService(NotificationManager.class);manager.cancelAll();
                String id="p_"+String.valueOf(type.charAt(0)=='s'?'b':type.equals("invite")?'a':type.equals("tournament_started")?'c':'d').repeat(64);
                RemoteMessage push=message(type,id);service.onMessageReceived(push);
                telemetry.verify(()->PushTelemetry.received(any(),eq(push.getData()),anyString()));
                Notification notification=shadowOf(manager).getAllNotifications().iterator().next();
                Intent tap=shadowOf(notification.contentIntent).getSavedIntent();
                assertEquals(PushNotificationEntryActivity.class.getName(),tap.getComponent().getClassName());
                Intent destination=IntentCompat.getParcelableExtra(tap,"pushDestination",Intent.class);
                assertTrue(PushNotificationEntryActivity.allowedDestination(destination));
                if("support_ticket_updated".equals(type)) assertEquals("ticket",destination.getStringExtra(SupportConversationActivity.TICKET_ID));
                else {
                    Intent screen=IntentCompat.getParcelableExtra(destination,"terms_destination",Intent.class);
                    assertNotNull(screen);
                    if("tournament_started".equals(type)) {
                        assertEquals(TournamentLobbyActivity.class.getName(),screen.getComponent().getClassName());
                        assertEquals("cup",screen.getStringExtra("tournamentId"));
                    }
                }
            }
            telemetry.verify(()->PushTelemetry.tapped(any(),any()),never());
        }
    }
    @Test public void silentRegistrationProbeDoesNotAcknowledgeOrDisplay() {
        try(var telemetry=mockStatic(PushTelemetry.class)) {
            var service=Robolectric.buildService(MyFirebaseMessagingService.class).create().get();
            service.onMessageReceived(message("start","p_"+"a".repeat(64)));
            telemetry.verifyNoInteractions();
            assertTrue(shadowOf(app.getSystemService(NotificationManager.class)).getAllNotifications().isEmpty());
        }
    }
    @Test public void explicitTapEntryForwardsWithoutBypassingOriginalTermsRoute() {
        try(var telemetry=mockStatic(PushTelemetry.class)) {
            Intent destination=TermsEntryActivity.wrap(app,new Intent(app,TournamentLobbyActivity.class).putExtra("tournamentId","cup"));
            Intent tap=new Intent(app,PushNotificationEntryActivity.class).putExtra("pushDestination",destination);
            var controller=Robolectric.buildActivity(PushNotificationEntryActivity.class,tap).create();
            assertEquals(destination,shadowOf(controller.get()).getNextStartedActivity());
            telemetry.verify(()->PushTelemetry.tapped(eq(controller.get()),eq(tap)));
            assertTrue(controller.get().isFinishing());controller.destroy();
        }
    }
    @Test public void recreationDoesNotInventAnotherTap() {
        try(var telemetry=mockStatic(PushTelemetry.class)) {
            Intent tap=new Intent(app,PushNotificationEntryActivity.class).putExtra("pushDestination",new Intent(app,TermsEntryActivity.class));
            var controller=Robolectric.buildActivity(PushNotificationEntryActivity.class,tap).create(new android.os.Bundle());
            telemetry.verifyNoInteractions();controller.destroy();
        }
    }
    @Test public void backgroundWithoutCallbackDoesNotInventReceipt() {
        try(var telemetry=mockStatic(PushTelemetry.class)) {
            var service=Robolectric.buildService(MyFirebaseMessagingService.class).create();
            service.destroy();telemetry.verifyNoInteractions();
        }
    }
    @Test @Config(sdk=34) public void deniedNotificationPermissionStillObservesCallbackButNoDisplayOrTap() {
        try(var telemetry=mockStatic(PushTelemetry.class,CALLS_REAL_METHODS)) {
            telemetry.when(()->PushTelemetry.received(any(),anyMap(),anyString())).thenAnswer(call->null);
            var service=Robolectric.buildService(MyFirebaseMessagingService.class).create().get();
            var push=message("tournament_started","p_"+"a".repeat(64));
            service.onMessageReceived(push);
            telemetry.verify(()->PushTelemetry.received(any(),eq(push.getData()),eq("tournament_channel")));
            telemetry.verify(()->PushTelemetry.tapped(any(),any()),never());
            assertTrue(shadowOf(app.getSystemService(NotificationManager.class)).getAllNotifications().isEmpty());
        }
    }
}
