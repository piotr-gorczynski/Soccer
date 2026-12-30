package piotr_gorczynski.soccer2;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Optional measurement only. Never gates navigation or notification delivery. */
public final class PushTelemetry {
    static final String ID = "pushMessageId", KIND = "pushKind", EXPECTED_UID = "pushExpectedUid";
    private static final String PREFS = "push_observations_v1";
    static final long MAX_AGE = TimeUnit.HOURS.toMillis(24);
    private static final long CONSENT_REFRESH_WINDOW = TimeUnit.MINUTES.toMillis(3);
    private static final ArrayDeque<Data> waitingForConsentRefresh = new ArrayDeque<>();

    static boolean valid(String id, String kind) {
        return id != null && id.matches("p_[a-f0-9]{64}")
                && ("invite".equals(kind) || "tournament_started".equals(kind)
                || "support_reply".equals(kind) || "tournament_winner".equals(kind));
    }
    static boolean allowed(Context context) {
        return AnalyticsRuntime.forEvents(context) != null;
    }
    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        WorkManager.getInstance(context).cancelAllWorkByTag(PREFS);
    }
    static synchronized boolean claim(Context context, String key, long now) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor edit = prefs.edit();
        int kept = 0;
        for (var entry : prefs.getAll().entrySet()) {
            if (!(entry.getValue() instanceof Long value) || now - value > MAX_AGE || value > now) edit.remove(entry.getKey());
            else kept++;
        }
        long previous = prefs.getLong(key, 0);
        if (previous > 0 && now - previous >= 0 && now - previous <= MAX_AGE) { edit.apply(); return false; }
        // Local bounded deduplication; authoritative server deduplication survives eviction.
        if (kept >= 256) edit.clear();
        edit.putLong(key, now).apply();
        return true;
    }
    public static void received(Context context, Map<String, String> payload, String channel) {
        observe(context, payload.get(ID), payload.get(KIND), "received", channel, null);
    }
    static void tapped(Context context, Intent intent) {
        observe(context, intent.getStringExtra(ID), intent.getStringExtra(KIND), "tapped",
                intent.getStringExtra("pushChannel"), intent.getStringExtra(EXPECTED_UID));
    }
    static void observe(Context context, String id, String kind, String stage, String channel, String expectedUid) {
        try {
            if (!valid(id, kind) || !("received".equals(stage) || "tapped".equals(stage))) return;
            boolean ready = allowed(context);
            if (!ready && (AnalyticsRuntime.hasCurrentConsentInfo()
                    || !ConsentUtils.hasStoredAnalyticsGrant(context))) return;
            String uid = FirebaseAuth.getInstance().getUid();
            if (uid == null || (expectedUid != null && !uid.equals(expectedUid))) return;
            long at = System.currentTimeMillis();
            Data data = new Data.Builder().putString("uid", uid).putString(ID, id).putString(KIND, kind)
                    .putString("stage", stage).putString("permission", permission(context))
                    .putString("channel", channelStatus(context, channel)).putLong("observedAt", at).build();
            synchronized (waitingForConsentRefresh) {
                if (!ready && !AnalyticsRuntime.hasCurrentConsentInfo()) {
                    if (waitingForConsentRefresh.size() == 32) waitingForConsentRefresh.removeFirst();
                    waitingForConsentRefresh.addLast(data);
                    return;
                }
            }
            if (ready || allowed(context)) enqueue(context, data);
        } catch (RuntimeException ignored) {
            // No telemetry failure may suppress a notification or expose its payload in logs.
        }
    }

    static void flushDeferred(Context context) {
        ArrayList<Data> deferred;
        synchronized (waitingForConsentRefresh) {
            deferred = new ArrayList<>(waitingForConsentRefresh);
            waitingForConsentRefresh.clear();
        }
        try {
            if (!allowed(context)) return;
            String uid = FirebaseAuth.getInstance().getUid();
            long now = System.currentTimeMillis();
            for (Data data : deferred) {
                long at = data.getLong("observedAt", 0);
                if (uid != null && uid.equals(data.getString("uid")) && at > 0
                        && now >= at && now - at <= CONSENT_REFRESH_WINDOW) enqueue(context, data);
            }
        } catch (RuntimeException ignored) {
            // Optional observations must not interfere with the consent flow.
        }
    }

    private static void enqueue(Context context, Data data) {
        String key = data.getString("uid") + ":" + data.getString(ID) + ":" + data.getString("stage");
        if (!claim(context, key, System.currentTimeMillis())) return;
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ObservationWorker.class)
                .setInputData(data).addTag(PREFS)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build();
        WorkManager.getInstance(context).enqueueUniqueWork(key, ExistingWorkPolicy.KEEP, request);
    }
    static String permission(Context context) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return "disabled";
        return NotificationManagerCompat.from(context).areNotificationsEnabled() ? "enabled" : "disabled";
    }
    static String channelStatus(Context context, String id) {
        if (Build.VERSION.SDK_INT < 26) return "not_applicable";
        if (id == null) return "unknown";
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = manager == null ? null : manager.getNotificationChannel(id);
        return channel == null ? "unknown" : channel.getImportance() == NotificationManager.IMPORTANCE_NONE ? "disabled" : "enabled";
    }
    public static Intent wrap(Context context, Intent destination, Map<String, String> payload, String channel) {
        String id = payload.get(ID), kind = payload.get(KIND);
        if (!valid(id, kind)) return destination; // compatibility with older backend versions
        try {
            return new Intent(context, PushNotificationEntryActivity.class)
                    .setData(new android.net.Uri.Builder().scheme("soccer-push").authority(context.getPackageName()).appendPath(id).build())
                    .putExtra("pushDestination", destination).putExtra(ID, id).putExtra(KIND, kind)
                    .putExtra(EXPECTED_UID, FirebaseAuth.getInstance().getUid()).putExtra("pushChannel", channel)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        } catch (RuntimeException ignored) { return destination; }
    }
    static boolean fresh(long observed, long now) { return observed > 0 && now >= observed && now - observed <= MAX_AGE; }

    public static final class ObservationWorker extends Worker {
        public ObservationWorker(@NonNull Context context, @NonNull WorkerParameters parameters) { super(context, parameters); }
        @NonNull @Override public Result doWork() {
            Context context = getApplicationContext(); Data d = getInputData();
            String uid = d.getString("uid"), id = d.getString(ID), kind = d.getString(KIND), stage = d.getString("stage");
            if (!valid(id, kind) || !("received".equals(stage) || "tapped".equals(stage))
                    || !("enabled".equals(d.getString("permission")) || "disabled".equals(d.getString("permission")) || "unknown".equals(d.getString("permission")))
                    || !("enabled".equals(d.getString("channel")) || "disabled".equals(d.getString("channel"))
                    || "unknown".equals(d.getString("channel")) || "not_applicable".equals(d.getString("channel")))
                    || uid == null || !uid.equals(FirebaseAuth.getInstance().getUid())
                    || !fresh(d.getLong("observedAt", 0), System.currentTimeMillis()) || !allowed(context)) return Result.success();
            try {
                var result = Tasks.await(FirebaseFunctions.getInstance("us-central1").getHttpsCallable("acknowledgePushObservation")
                        .call(Map.of("messageId", id, "stage", stage, "permission", d.getString("permission"),
                                "channel", d.getString("channel"), "analyticsAllowed", true)), 10, TimeUnit.SECONDS);
                // Backend validates recipient ownership before any GA4 event is emitted.
                if (uid.equals(FirebaseAuth.getInstance().getUid()) && allowed(context)
                        && result.getData() instanceof Map response && Boolean.TRUE.equals(response.get("ok"))
                        && !Boolean.TRUE.equals(response.get("duplicate"))) {
                    Bundle values = new Bundle(); values.putString("message_id", id); values.putString("message_kind", kind);
                    values.putString("stage", stage); values.putString("notification_permission", d.getString("permission"));
                    values.putString("channel_status", d.getString("channel"));
                    var analytics = AnalyticsRuntime.forEvents(context);
                    if (analytics != null) analytics.logEvent("push_observation", values);
                }
                return Result.success();
            } catch (Exception error) {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                if (cause instanceof FirebaseFunctionsException failure
                        && (failure.getCode() == FirebaseFunctionsException.Code.PERMISSION_DENIED
                        || failure.getCode() == FirebaseFunctionsException.Code.INVALID_ARGUMENT
                        || failure.getCode() == FirebaseFunctionsException.Code.FAILED_PRECONDITION
                        || failure.getCode() == FirebaseFunctionsException.Code.UNAUTHENTICATED)) return Result.success();
                return getRunAttemptCount() < 5 ? Result.retry() : Result.success();
            }
        }
    }
    private PushTelemetry() {}
}
