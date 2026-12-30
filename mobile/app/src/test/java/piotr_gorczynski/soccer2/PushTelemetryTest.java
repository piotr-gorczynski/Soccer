package piotr_gorczynski.soccer2;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.functions.HttpsCallableReference;
import com.google.firebase.functions.HttpsCallableResult;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.Map;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class PushTelemetryTest {
    Context context;
    final String id = "p_" + "a".repeat(64);
    final Map<String,String> payload = Map.of(PushTelemetry.ID,id,PushTelemetry.KIND,"invite");
    @Before public void setup() {
        context=ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("push_observations_v1",0).edit().clear().commit();
    }
    @Test public void acceptsOnlyKnownKindsAndOpaqueIds() {
        for(String kind:new String[]{"invite","support_reply","tournament_started","tournament_winner"}) assertTrue(PushTelemetry.valid(id,kind));
        assertFalse(PushTelemetry.valid("token", "invite"));
        assertFalse(PushTelemetry.valid(id,"payment"));
        assertFalse(PushTelemetry.valid(null,"invite"));
    }
    @Test public void deduplicatesStagesSeparatelyAndBoundsAge() {
        assertTrue(PushTelemetry.claim(context,id+":received",100));
        assertFalse(PushTelemetry.claim(context,id+":received",101));
        assertTrue(PushTelemetry.claim(context,id+":tapped",101));
        assertTrue(PushTelemetry.claim(context,id+":received",PushTelemetry.MAX_AGE+102));
        assertFalse(PushTelemetry.fresh(0,100));
        assertFalse(PushTelemetry.fresh(101,100));
        assertFalse(PushTelemetry.fresh(1,PushTelemetry.MAX_AGE+2));
        assertTrue(PushTelemetry.fresh(1,2));
    }
    @Test public void deniedOrUnresolvedConsentDoesNotEnqueueOrInitializeFirebaseAuth() {
        try(var runtime=mockStatic(AnalyticsRuntime.class);var auth=mockStatic(FirebaseAuth.class);var work=mockStatic(WorkManager.class)) {
            PushTelemetry.received(context,payload,"invite_channel");
            auth.verifyNoInteractions();work.verifyNoInteractions();
        }
    }
    @Test public void coldReceiptAndTapWaitForFreshConsentBeforeEnqueueing() {
        var sdk = mock(FirebaseAnalytics.class);
        var auth = mock(FirebaseAuth.class);
        var manager = mock(WorkManager.class);
        when(auth.getUid()).thenReturn("u");
        try (var runtime = mockStatic(AnalyticsRuntime.class);
             var consent = mockStatic(ConsentUtils.class);
             var firebase = mockStatic(FirebaseAuth.class);
             var work = mockStatic(WorkManager.class)) {
            consent.when(() -> ConsentUtils.hasStoredAnalyticsGrant(context)).thenReturn(true);
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            work.when(() -> WorkManager.getInstance(context)).thenReturn(manager);
            PushTelemetry.received(context, payload, "invite_channel");
            PushTelemetry.tapped(context, new Intent().putExtra(PushTelemetry.ID, id)
                    .putExtra(PushTelemetry.KIND, "invite").putExtra(PushTelemetry.EXPECTED_UID, "u"));
            work.verifyNoInteractions();

            runtime.when(AnalyticsRuntime::hasCurrentConsentInfo).thenReturn(true);
            runtime.when(() -> AnalyticsRuntime.forEvents(context)).thenReturn(sdk);
            PushTelemetry.flushDeferred(context);
            var requests = ArgumentCaptor.forClass(OneTimeWorkRequest.class);
            verify(manager, times(2)).enqueueUniqueWork(anyString(), any(), requests.capture());
            assertEquals("received", requests.getAllValues().get(0).getWorkSpec().input.getString("stage"));
            assertEquals("tapped", requests.getAllValues().get(1).getWorkSpec().input.getString("stage"));
        }
    }

    @Test public void signedOutDoesNotEnqueue() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var work=mockStatic(WorkManager.class)) {
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            PushTelemetry.received(context,payload,"invite_channel");work.verifyNoInteractions();verifyNoInteractions(sdk);
        }
    }
    @Test public void receiptQueuesOnceTapSeparatelyAndDoesNotLogBeforeServerOwnershipCheck() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);var manager=mock(WorkManager.class);
        when(auth.getUid()).thenReturn("u");
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var work=mockStatic(WorkManager.class)) {
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);work.when(()->WorkManager.getInstance(context)).thenReturn(manager);
            PushTelemetry.received(context,payload,"invite_channel");PushTelemetry.received(context,payload,"invite_channel");
            var tap=new Intent().putExtra(PushTelemetry.ID,id).putExtra(PushTelemetry.KIND,"invite").putExtra(PushTelemetry.EXPECTED_UID,"u");
            PushTelemetry.tapped(context,tap);
            var request=ArgumentCaptor.forClass(OneTimeWorkRequest.class);
            verify(manager,times(2)).enqueueUniqueWork(anyString(),any(),request.capture());
            assertEquals("received",request.getAllValues().get(0).getWorkSpec().input.getString("stage"));
            assertEquals("tapped",request.getAllValues().get(1).getWorkSpec().input.getString("stage"));
            verifyNoInteractions(sdk);
        }
    }
    @Test public void staleAccountTapDoesNotEnqueue() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("different");
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var work=mockStatic(WorkManager.class)) {
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            PushTelemetry.tapped(context,new Intent().putExtra(PushTelemetry.ID,id).putExtra(PushTelemetry.KIND,"invite").putExtra(PushTelemetry.EXPECTED_UID,"old"));
            work.verifyNoInteractions();
        }
    }
    @Test public void oldPayloadRetainsOriginalRouteAndNewPayloadHasUniqueTapIdentity() {
        Intent original=new Intent(context,TermsEntryActivity.class).putExtra("tournamentId","cup");
        assertSame(original,PushTelemetry.wrap(context,original,Map.of(),"tournament_channel"));
        var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        try(var firebase=mockStatic(FirebaseAuth.class)) {
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            Intent wrapped=PushTelemetry.wrap(context,original,payload,"invite_channel");
            assertEquals(PushNotificationEntryActivity.class.getName(),wrapped.getComponent().getClassName());
            assertEquals("u",wrapped.getStringExtra(PushTelemetry.EXPECTED_UID));
            assertEquals(original,wrapped.getParcelableExtra("pushDestination"));
            assertNotEquals(wrapped.getData(),PushTelemetry.wrap(context,original,Map.of(PushTelemetry.ID,"p_"+"b".repeat(64),PushTelemetry.KIND,"invite"),"invite_channel").getData());
        }
    }
    @Test public void unavailableFirebaseDuringWrappingPreservesBusinessNotification() {
        Intent original=new Intent(context,TermsEntryActivity.class);
        try(var firebase=mockStatic(FirebaseAuth.class)) {
            firebase.when(FirebaseAuth::getInstance).thenThrow(new IllegalStateException("Unavailable"));
            assertSame(original,PushTelemetry.wrap(context,original,payload,"invite_channel"));
        }
    }
    @Test public void tapEntryAllowsOnlyExistingInternalProtectedRoutes() {
        assertTrue(PushNotificationEntryActivity.allowedDestination(new Intent(context,TermsEntryActivity.class)));
        assertTrue(PushNotificationEntryActivity.allowedDestination(new Intent(context,SupportNotificationEntryActivity.class)));
        assertFalse(PushNotificationEntryActivity.allowedDestination(new Intent("android.intent.action.VIEW")));
        assertFalse(PushNotificationEntryActivity.allowedDestination(new Intent().setClassName("external","TermsEntryActivity")));
        assertFalse(PushNotificationEntryActivity.allowedDestination(new Intent(context,MenuActivity.class)));
    }
    @Test public void disabledPermissionOrChannelIsNotDeliveryFailureOrDisplayConfirmation() {
        assertEquals("disabled",PushTelemetry.permission(context));
        var manager=context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("blocked","Blocked",NotificationManager.IMPORTANCE_NONE));
        assertEquals("disabled",PushTelemetry.channelStatus(context,"blocked"));
        assertEquals("unknown",PushTelemetry.channelStatus(context,"missing"));
    }
    @Test @Config(sdk=25) public void preChannelsAreReportedAsNotApplicable() { assertEquals("not_applicable",PushTelemetry.channelStatus(context,"invite_channel")); }
    @Test public void consentRevocationClearsPendingMeasurementsAndDeduplication() {
        PushTelemetry.claim(context,id,10);
        var manager=mock(WorkManager.class);
        try(var work=mockStatic(WorkManager.class)) {
            work.when(()->WorkManager.getInstance(context)).thenReturn(manager);PushTelemetry.clear(context);
            verify(manager).cancelAllWorkByTag("push_observations_v1");
            assertTrue(context.getSharedPreferences("push_observations_v1",0).getAll().isEmpty());
        }
    }
    Data input() { return new Data.Builder().putString("uid","u").putString(PushTelemetry.ID,id).putString(PushTelemetry.KIND,"invite")
        .putString("stage","received").putString("permission","enabled").putString("channel","enabled").putLong("observedAt",System.currentTimeMillis()).build(); }
    Worker.Result runWorker(Data data) {
        var parameters=mock(WorkerParameters.class);when(parameters.getInputData()).thenReturn(data);
        return new PushTelemetry.ObservationWorker(context,parameters).doWork();
    }
    @Test public void workerRechecksConsentBeforeNetworkRequest() {
        var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var functions=mockStatic(FirebaseFunctions.class)) {
            firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            assertEquals(Worker.Result.success(),runWorker(input()));functions.verifyNoInteractions();
        }
    }
    @Test public void expiredMalformedAndDifferentAccountWorkNeverCallsBackend() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var functions=mockStatic(FirebaseFunctions.class)) {
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            for(Data data:new Data[]{new Data.Builder().putAll(input()).putLong("observedAt",1).build(),
                    new Data.Builder().putAll(input()).putString("uid","old-account").build(),
                    new Data.Builder().putAll(input()).putString("permission",null).build(),
                    new Data.Builder().putAll(input()).putString("channel","invalid").build()})
                assertEquals(Worker.Result.success(),runWorker(data));
            functions.verifyNoInteractions();verifyNoInteractions(sdk);
        }
    }
    @Test public void acknowledgedOwnerLogsOnceWhileDuplicateAckDoesNotLog() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        var fn=mock(FirebaseFunctions.class);var call=mock(HttpsCallableReference.class);var response=mock(HttpsCallableResult.class);
        when(fn.getHttpsCallable("acknowledgePushObservation")).thenReturn(call);when(call.call(any())).thenReturn(Tasks.forResult(response));
        when(response.getData()).thenReturn(Map.of("ok",true,"duplicate",false),Map.of("ok",true,"duplicate",true));
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var functions=mockStatic(FirebaseFunctions.class);var tasks=mockStatic(Tasks.class)) {
            // Worker runs off-main on Android; mock the blocking transport in this main-thread unit test.
            tasks.when(()->Tasks.await(any(),eq(10L),eq(java.util.concurrent.TimeUnit.SECONDS))).thenReturn(response);
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            functions.when(()->FirebaseFunctions.getInstance("us-central1")).thenReturn(fn);
            assertEquals(Worker.Result.success(),runWorker(input()));assertEquals(Worker.Result.success(),runWorker(input()));
            verify(sdk,times(1)).logEvent(eq("push_observation"),any());
        }
    }
    @Test public void transientFailureRetriesButOwnerRejectionDropsWithoutAnalytics() {
        var sdk=mock(FirebaseAnalytics.class);var auth=mock(FirebaseAuth.class);when(auth.getUid()).thenReturn("u");
        var fn=mock(FirebaseFunctions.class);var call=mock(HttpsCallableReference.class);when(fn.getHttpsCallable(anyString())).thenReturn(call);
        when(call.call(any())).thenReturn(Tasks.forException(new FirebaseFunctionsException("offline",FirebaseFunctionsException.Code.UNAVAILABLE,null)),
            Tasks.forException(new FirebaseFunctionsException("unavailable",FirebaseFunctionsException.Code.PERMISSION_DENIED,null)));
        try(var runtime=mockStatic(AnalyticsRuntime.class);var firebase=mockStatic(FirebaseAuth.class);var functions=mockStatic(FirebaseFunctions.class);var tasks=mockStatic(Tasks.class)) {
            tasks.when(()->Tasks.await(any(),eq(10L),eq(java.util.concurrent.TimeUnit.SECONDS)))
                .thenThrow(new java.util.concurrent.ExecutionException(new FirebaseFunctionsException("offline",FirebaseFunctionsException.Code.UNAVAILABLE,null)))
                .thenThrow(new java.util.concurrent.ExecutionException(new FirebaseFunctionsException("unavailable",FirebaseFunctionsException.Code.PERMISSION_DENIED,null)));
            runtime.when(()->AnalyticsRuntime.forEvents(context)).thenReturn(sdk);firebase.when(FirebaseAuth::getInstance).thenReturn(auth);
            functions.when(()->FirebaseFunctions.getInstance("us-central1")).thenReturn(fn);
            assertEquals(Worker.Result.retry(),runWorker(input()));assertEquals(Worker.Result.success(),runWorker(input()));verifyNoInteractions(sdk);
        }
    }
}
