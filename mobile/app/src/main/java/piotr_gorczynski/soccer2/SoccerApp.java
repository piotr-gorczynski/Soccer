package piotr_gorczynski.soccer2;


import android.app.Application;
import android.app.Activity;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Toast;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;

import androidx.lifecycle.ProcessLifecycleOwner;
import androidx.work.Configuration;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.ref.WeakReference;

import com.facebook.FacebookSdk;
import com.facebook.appevents.AppEventsLogger;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.installations.FirebaseInstallations;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import com.google.android.ump.ConsentForm;
import com.google.android.ump.FormError;
import androidx.preference.PreferenceManager;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

public class SoccerApp extends Application implements DefaultLifecycleObserver {

    private static final String TAG = "TAG_Soccer";
    public static final String FCM_INSTALLATION_ID_FIELD = "fcmInstallationId";
    public static final String FCM_INSTALLATION_ID_PREF = "fcmInstallationId";
    private static final android.os.Handler MAIN_HANDLER = new android.os.Handler(android.os.Looper.getMainLooper());
    private final ExecutorService fcmExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean consentRequestInProgress = new AtomicBoolean(false);
    
    private DatabaseReference userStatusDbRef;
    private DatabaseReference connectedRef;
    private ValueEventListener connectedListener;
    private BackendServiceChecker serviceChecker;
    private boolean isBackendAvailable = true; // assume available initially
    private AnalyticsManager analyticsManager;
    private RemoteConfigHelper remoteConfigHelper;
    private boolean appInForeground;
    private long presenceLifecycleVersion;
    private Activity currentActivity;
    private boolean tournamentNotificationChecked = false;
    private long ageCheckBackgroundAt;
    private final PrizeReminderHelper prizeReminderHelper = new PrizeReminderHelper();

    void checkPrizeReminderAfterWindowFocus(Activity activity) {
        prizeReminderHelper.onWindowFocusGained(activity);
    }

    /* Creates {state:"online", last_heartbeat:TS} */
    private static Map<String,Object> buildOnline() {
        return Map.of(
                "state",          "online",
                "last_heartbeat", ServerValue.TIMESTAMP
        );
    }
    /* Creates {state:"offline", last_heartbeat:TS} */


    /* App is in background ➜ still logged-in, show last-seen */
    private static Map<String, Object> buildAway() {
        return Map.of(
                "state",          "offline",
                "last_heartbeat", ServerValue.TIMESTAMP   // numeric
        );
    }

    /* Explicit logout ➜ no more push, no last-seen label */
    private static Map<String, Object> buildLoggedOut() {
        return Map.of(
                "state",          "offline",
                "last_heartbeat", 0L                      // sentinel
        );
    }


    @Override
    public void onCreate() {
        super.onCreate();

        // Apply local privacy restrictions before app events or identity synchronization.
        if (GlobalAgePolicy.applies()) {
            FacebookSdk.setAutoLogAppEventsEnabled(false);
            FacebookSdk.setAdvertiserIDCollectionEnabled(false);
            ConsentUtils.updateFirebaseAnalyticsConsent(this);
        }

        // Migrate old preference values to new ones (must run before any UI is shown)
        // V1: Migration from old android_level values (1, 10, 30) to (0.1, 3, 10)
        // V2: Migration from v1 Easy (0.1) to v2 Easy (0)
        PreferenceMigrationHelper.migratePreferences(this);

        try {
            // Try to load Facebook client token from assets first, then fall back to strings.xml
            String clientToken = loadFacebookClientTokenFromAssets();
            int tokenRes = getResources().getIdentifier("facebook_client_token", "string", getPackageName());
            int appIdRes = getResources().getIdentifier("facebook_app_id", "string", getPackageName());

            // Use token from assets if available, otherwise fall back to strings.xml
            boolean hasToken = false;
            if (clientToken != null && !clientToken.isEmpty()) {
                hasToken = true;
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Using Facebook client token from assets");
            } else if (tokenRes != 0 && !getString(tokenRes).isEmpty() && !getString(tokenRes).equals("CLIENT_TOKEN_TO_BE_CONFIGURED")) {
                clientToken = getString(tokenRes);
                hasToken = true;
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Using Facebook client token from strings.xml");
            }

            boolean hasAppId = appIdRes != 0 && !getString(appIdRes).isEmpty();

            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Facebook config check - hasToken=" + hasToken + ", hasAppId=" + hasAppId);
            
            if (hasToken && hasAppId) {
                FacebookSdk.setClientToken(clientToken);
                FacebookSdk.setApplicationId(getString(appIdRes));
                FacebookSdk.fullyInitialize();
                if (!GlobalAgePolicy.applies()) AppEventsLogger.activateApp(this);
                
                // Log build configuration info for Facebook debugging
                String buildType = BuildConfig.DEBUG ? "DEBUG" : "RELEASE";
                Log.d(
                        "TAG_Soccer",
                        getClass().getSimpleName() + ".onCreate: Facebook SDK initialized for " + buildType + " build"
                );
                Log.d(
                        "TAG_Soccer", 
                        getClass().getSimpleName() + ".onCreate: Facebook App ID: " + getString(appIdRes)
                );
                Log.d(
                        "TAG_Soccer",
                        getClass().getSimpleName() + ".onCreate: If Facebook login fails with 'Invalid key hash', " +
                        "run './gradlew generateFacebookKeyHashes' and add the " + buildType.toLowerCase() + " hash to Facebook Dashboard"
                );
            } else {
                if (!hasAppId) {
                    Log.w(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onCreate: Facebook App ID missing or empty"
                    );
                }
                if (!hasToken) {
                    Log.w(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onCreate: Facebook Client Token missing, empty, or placeholder. " +
                            "Please configure 'facebook_client_token' either as an asset file or in strings.xml with your actual client token from Facebook App Dashboard."
                    );
                }
                Log.w(
                        "TAG_Soccer",
                        getClass().getSimpleName() + ".onCreate: Facebook SDK not configured; skipping initialization. " +
                        "To fix: Add your Facebook Client Token as an asset file or to strings.xml as 'facebook_client_token'."
                );
            }
        } catch (Throwable t) {
            Log.w(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".onCreate: Facebook SDK init failed",
                    t
            );
        }

        String code = LanguageManager.getCurrentLanguageCode(this);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code));
        // Ensure the app uses the saved language before any UI is shown
        checkLanguagePreference();

        // Disable FCM auto-init until a user signs in
        FirebaseMessaging.getInstance().setAutoInitEnabled(false);

        // Set up comprehensive crash handling
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));


        // Initialize backend service checker
        serviceChecker = new BackendServiceChecker(this);
        
        // Initialize analytics manager for user research
        analyticsManager = new AnalyticsManager(this);
        
        // Track first app open timestamp for time_to_first_game metric
        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        if (!prefs.contains("first_open_timestamp")) {
            prefs.edit().putLong("first_open_timestamp", System.currentTimeMillis()).apply();
            Log.d(TAG, "SoccerApp.onCreate: First open timestamp recorded");
        }
        
        // Initialize Remote Config for A/B testing
        remoteConfigHelper = new RemoteConfigHelper(this);
        
        // Configure default project ID if needed
        // This could be moved to a configuration activity later
        configureDefaultProjectId();

        // Initialize Firebase listeners and observers without cache clearing
        // Removed terminate/clearPersistence to fix AsyncQueue threading crash
        ProcessLifecycleOwner.get()
                .getLifecycle()
                .addObserver(this);

        // Register activity lifecycle callbacks to track current activity
        registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, Bundle savedInstanceState) {}

            @Override
            public void onActivityStarted(@NonNull Activity activity) {}

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                currentActivity = activity;
                prizeReminderHelper.onResume(activity);
            }

            @Override
            public void onActivityPaused(@NonNull Activity activity) {
                prizeReminderHelper.onPause(activity);
                if (currentActivity == activity) {
                    currentActivity = null;
                }
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {}

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {}

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
                prizeReminderHelper.onPause(activity);
                if (currentActivity == activity) {
                    currentActivity = null;
                }
            }
        });

        // Ensure WorkManager is initialized before presence tracking starts.
        // On some devices, the App Startup ContentProvider may not have initialized
        // WorkManager yet when onCreate() runs, causing a NullPointerException in
        // cancelHeartbeat() via WorkManager.getInstance(). If WorkManager was already
        // initialized by App Startup, the IllegalStateException is caught and ignored.
        try {
            WorkManager.initialize(this, new Configuration.Builder().build());
        } catch (IllegalStateException e) {
            // Already initialized by App Startup - this is the expected normal case
        }

        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.addAuthStateListener(a -> {
            AnalyticsUserIdentity.sync(this);
            if (a.getCurrentUser() != null) {
                startPresence(a.getCurrentUser().getUid());
                enableFcmAutoInit();
                trackAppVariant();
            } else {
                stopPresence();
                disableFcmAutoInit();
            }
        });

        // Pre-initialize WebView and MobileAds to prevent ANR crashes
        // This fixes Crashlytics issue: WV.xv.execute ANR
        // The issue occurs when WebView is first initialized by Google Ads SDK, blocking the main thread
        // WebView initialization must happen on the main thread, so we do it directly here
        // but avoid blocking any thread
        // Ads initialization starts only after UMP completes.
        
        // Analytics defaults live in the manifest; do not overwrite persisted consent on restart.
    }

    private void trackAppVariant() {
        String appVariant = AppFlavourDetector.getCurrentFlavour(this);
        Map<String, Object> data = new HashMap<>();
        data.put("appVariant", appVariant);

        FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("trackAppVariant")
                .call(data)
                .addOnSuccessListener(unused -> Log.d(
                        TAG,
                        "SoccerApp.trackAppVariant: tracked " + appVariant))
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "SoccerApp.trackAppVariant: tracking failed for " + appVariant,
                        error));
    }
    public void syncFcmRegistrationIfNeeded() {
        // Firebase Messaging may synchronously await its FID when auto-init is enabled.
        // Callers and Task callbacks can be on the UI thread: always dispatch here.
        fcmExecutor.execute(this::syncFcmRegistrationOnWorker);
    }

    protected synchronized void syncFcmRegistrationOnWorker() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        Task<Void> pending = fcmCleanup.current();
        if (pending != null && !pending.isSuccessful()) {
            // Never reuse a previous account's installation while cleanup is outstanding.
            unregisterFromFcm(); // Coalesces in-flight work; retries a previous failure.
            fcmCleanup.current().addOnSuccessListener(unused -> syncFcmRegistrationIfNeeded());
            return;
        }
        fcmCleanup.registrationStarted();
        FirebaseMessaging.getInstance().setAutoInitEnabled(true);
        FirebaseMessaging.getInstance().register()
                .addOnSuccessListener(unused -> FirebaseInstallations.getInstance().getId()
                        .addOnSuccessListener(installationId ->
                                saveFcmInstallationId(uid, installationId))
                        .addOnFailureListener(error -> Log.w(
                                TAG,
                                "SoccerApp.syncFcmRegistrationIfNeeded: Failed to obtain FID",
                                error)))
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "SoccerApp.syncFcmRegistrationIfNeeded: FCM registration failed",
                        error));
    }

    public void saveFcmInstallationId(@NonNull String uid, @NonNull String installationId) {
        if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
        // A logout/login of the same UID also creates a different presence ref.
        final DatabaseReference presenceAtSave = userStatusDbRef;

        SharedPreferences prefs =
                getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        Map<String, Object> updates = new HashMap<>();
        updates.put(FCM_INSTALLATION_ID_FIELD, installationId);
        updates.put("fcmToken", FieldValue.delete());
        updates.put("fcmErrorType", FieldValue.delete());
        updates.put("fcmErrorDate", FieldValue.delete());

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .set(updates, SetOptions.merge())
                .addOnSuccessListener(v -> {
                    if (!uid.equals(FirebaseAuth.getInstance().getUid())
                            || userStatusDbRef != presenceAtSave || fcmCleanup.current() != null) return;
                    prefs.edit().putString(FCM_INSTALLATION_ID_PREF, installationId).apply();
                    Log.d(TAG, "SoccerApp.saveFcmInstallationId: FID saved");
                    restorePresenceAfterFcmRegistration(uid, presenceAtSave);
                })
                .addOnFailureListener(error -> Log.e(
                        TAG,
                        "SoccerApp.saveFcmInstallationId: Failed to save FID",
                        error));
    }

    private void restorePresenceAfterFcmRegistration(String uid, DatabaseReference presenceRef) {
        if (presenceRef == null || !uid.equals(presenceRef.getKey())) return;
        FirebaseDatabase database = FirebaseDatabase.getInstance();
        ensureConnectionListener();
        database.goOnline();
        // Read visibility after the FCM profile write succeeds, not when it starts.
        // Same-client RTDB writes from subsequent onStart/onStop stay ordered.
        Map<String, Object> restored = new HashMap<>(appInForeground ? buildOnline() : buildAway());
        final long lifecycleAtRestore = presenceLifecycleVersion;
        restored.put("offline_reason", null);
        restored.put("offline_marked_at", null);
        if (appInForeground) cancelHeartbeat();
        else scheduleHeartbeat();
        presenceRef.updateChildren(restored)
                .addOnSuccessListener(unused -> {
                    if (!uid.equals(FirebaseAuth.getInstance().getUid())
                            || userStatusDbRef != presenceRef || fcmCleanup.current() != null) return;
                    Log.d(TAG, "SoccerApp.saveFcmInstallationId: Presence restored after FCM registration");
                    // A foreground return while the write was pending must win.
                    if (!appInForeground && presenceLifecycleVersion == lifecycleAtRestore) database.goOffline();
                })
                .addOnFailureListener(error -> Log.w(TAG,
                        "SoccerApp.saveFcmInstallationId: Presence restore failed", error));
    }

    public void clearFcmRegistration(@NonNull String uid) {
        Map<String, Object> updates = new HashMap<>();
        updates.put(FCM_INSTALLATION_ID_FIELD, FieldValue.delete());
        updates.put("fcmToken", FieldValue.delete());
        updates.put("fcmErrorType", "NotRegistered");
        updates.put("fcmErrorDate", FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .update(updates)
                .addOnSuccessListener(unused -> Log.d(
                        TAG,
                        "SoccerApp.clearFcmRegistration: Server registration cleared"))
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "SoccerApp.clearFcmRegistration: Failed to clear server registration",
                        error));
    }

    private final FcmCleanupGate fcmCleanup = new FcmCleanupGate();

    public synchronized void unregisterFromFcm() {
        fcmCleanup.run(this::performFcmCleanup);
    }

    private Task<Void> performFcmCleanup() {
        FirebaseMessaging messaging = FirebaseMessaging.getInstance();
        messaging.setAutoInitEnabled(false);
        Task<Void> cleanup = messaging.unregister()
                .continueWithTask(unregisterTask -> {
                    if (unregisterTask.isSuccessful()) {
                        Log.d(TAG, "SoccerApp.unregisterFromFcm: FCM unregistered");
                    } else {
                        Log.w(
                                TAG,
                                "SoccerApp.unregisterFromFcm: Failed to unregister from FCM",
                                unregisterTask.getException());
                    }

                    // A FID is stable across registrations. Delete it at the account boundary
                    // so a later user on this device cannot inherit the previous user's target.
                    return FirebaseInstallations.getInstance().delete();
                })
                .addOnSuccessListener(unused -> Log.d(
                        TAG,
                        "SoccerApp.unregisterFromFcm: Firebase Installation deleted"))
                .addOnFailureListener(error -> Log.w(
                        TAG,
                        "SoccerApp.unregisterFromFcm: Failed to delete Firebase Installation",
                        error));

        getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE)
                .edit()
                .remove(FCM_INSTALLATION_ID_PREF)
                .remove("fcmToken")
                .apply();
        return cleanup;
    }

    public void stopPresenceAfterAccountDeletion() {
        cancelHeartbeat();
        removeConnectionListener();
        if (userStatusDbRef != null) userStatusDbRef.onDisconnect().cancel();
        userStatusDbRef = null; // Backend owns the deleted-account offline marker.
    }

    public void disableFcmAutoInit() {
        FirebaseMessaging.getInstance().setAutoInitEnabled(false);
    }

    public void enableFcmAutoInit() {
        syncFcmRegistrationIfNeeded();
    }

    /* ---------------- central place to start presence tracking ---------- */
    private void startPresence(@NonNull String uid) {

        if (userStatusDbRef != null                      // already tracking?
                && uid.equals(userStatusDbRef.getKey())) return;

        userStatusDbRef = FirebaseDatabase.getInstance()
                .getReference("status").child(uid);

        userStatusDbRef.onDisconnect().updateChildren(buildAway());
        setUserOnline();
        cancelHeartbeat();

        ensureConnectionListener();
    }

    /* ---------------- tidy up when a user signs out --------------------- */
    private void stopPresence() {

        if (userStatusDbRef == null) return;   // nothing to do

        cancelHeartbeat();                     // stop WM
        removeConnectionListener();

        // Mark “logged-out” exactly once
        userStatusDbRef.updateChildren(buildLoggedOut());

        userStatusDbRef = null;                // disable onStart/onStop
    }


    /* ------------ APP RETURNS TO FOREGROUND --------------------------- */
    @Override public void onStart(@NonNull LifecycleOwner owner) {
        presenceLifecycleVersion++;
        if (GlobalAgePolicy.applies() && ageCheckBackgroundAt != 0
                && SystemClock.elapsedRealtime() - ageCheckBackgroundAt >= TimeUnit.MINUTES.toMillis(15)) {
            PlayAgeAccess.reset();
            ConsentUtils.updateFirebaseAnalyticsConsent(this);
        }
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onStart: APP RETURNS TO FOREGROUND");

        appInForeground = true;
        tournamentNotificationChecked = false;  // Reset flag when app returns to foreground
        prizeReminderHelper.startSession();

        // Always apply the saved language when returning to the foreground
        checkLanguagePreference();

        // Check for tournament notifications when app comes to foreground
        checkTournamentNotifications();

        if (userStatusDbRef == null) return;             // ← ADD
        ensureConnectionListener();
        FirebaseDatabase.getInstance().goOnline();
        cancelHeartbeat();

        setUserOnline();                     // ← run it right away
    }


    /* ------------ APP GOES TO BACKGROUND ------------------------------ */
    @Override public void onStop(@NonNull LifecycleOwner owner) {
        presenceLifecycleVersion++;
        ageCheckBackgroundAt = SystemClock.elapsedRealtime();
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onStop: APP GOES TO BACKGROUND");
        appInForeground = false;
        if (userStatusDbRef == null) return;             // ← ADD

        Map<String,Object> offline = buildAway();      // fresh TS each time

        userStatusDbRef.setValue(offline)                 // atomic write
                .addOnSuccessListener(v -> {
                    if (appInForeground) {
                        Log.d(TAG, "SoccerApp.onStop: App returned to foreground before offline write completed; keeping RTDB online");
                        return;
                    }
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".onStop: ✅ calling goOffline()");
                    FirebaseDatabase.getInstance().goOffline();
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".onStop: ✅ calling scheduleHeartbeat()");
                    scheduleHeartbeat();                      // 15-min pulses
                })
                .addOnFailureListener(e ->
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".onStop: ❌ seting value offline failed", e));
    }

    /**
     * Check for tournament notifications when app returns to foreground.
     * Only checks once per foreground session.
     */
    private void checkTournamentNotifications() {
        if (tournamentNotificationChecked) {
            Log.d(TAG, "SoccerApp.checkTournamentNotifications: Already checked this session");
            return;
        }

        tournamentNotificationChecked = true;

        // Delay to ensure an activity has been resumed and is available for showing the dialog.
        // This delay gives the Android framework time to complete the activity lifecycle 
        // transitions (onResume) before attempting to show a dialog.
        final int ACTIVITY_RESUME_DELAY_MS = 500;
        
        MAIN_HANDLER.postDelayed(() -> {
            if (currentActivity != null) {
                Log.d(TAG, "SoccerApp.checkTournamentNotifications: Checking with activity: " + currentActivity.getClass().getSimpleName());
                TournamentNotificationHelper.checkForTournamentNotifications(currentActivity);
            } else {
                Log.d(TAG, "SoccerApp.checkTournamentNotifications: No current activity available");
            }
        }, ACTIVITY_RESUME_DELAY_MS);
    }

    /* -------------- same heartbeat worker you already have ----- */
    private static final String HEARTBEAT_WORK = "presence-heartbeat";

    private void scheduleHeartbeat() {
        PeriodicWorkRequest req =
                new PeriodicWorkRequest.Builder(
                        HeartbeatWorker.class,
                        15, TimeUnit.MINUTES)        // WorkManager’s minimum
                        .build();

        Log.d("TAG_Soccer", getClass().getSimpleName() + ".scheduleHeartbeat"
                + ": Launching WorkManager");
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                HEARTBEAT_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                req);
    }

    private void cancelHeartbeat() {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".cancelHeartbeat"
                + ": Cancelling WorkManager");
        WorkManager.getInstance(this).cancelUniqueWork(HEARTBEAT_WORK);
    }
    public static class HeartbeatWorker extends Worker {

        public HeartbeatWorker(@NonNull Context context,
                               @NonNull WorkerParameters params) {
            super(context, params);
        }

        @NonNull
        @Override
        public Result doWork() {
            String uid = FirebaseAuth.getInstance().getUid();
            if (uid == null) return Result.success();

            /* open connection just long enough for the write */
            FirebaseDatabase.getInstance().goOnline();

            DatabaseReference hbRef = FirebaseDatabase.getInstance()
                    .getReference("status")
                    .child(uid);
            Map<String,Object> pulse = Map.of(
                "last_heartbeat", ServerValue.TIMESTAMP
            );
            try {
                Tasks.await( hbRef.updateChildren(pulse) );      // block until ACK
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".doWork"
                                + ":✅ heartbeat written for uid=" + uid);
                return Result.success();
            } catch (Exception e) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".doWork"
                                + ": ❌ heartbeat write failed", e);
                return Result.retry();          // let WM try again later
            } finally {
                boolean appIsForeground = ProcessLifecycleOwner.get()
                        .getLifecycle()
                        .getCurrentState()
                        .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED);
                if (shouldDisconnectDatabase(appIsForeground)) {
                    FirebaseDatabase.getInstance().goOffline();
                    Log.d(TAG, "HeartbeatWorker.doWork: RTDB disconnected while app is in background");
                } else {
                    Log.d(TAG, "HeartbeatWorker.doWork: App is in foreground; keeping RTDB online");
                }
            }

        }
    }

    static boolean shouldDisconnectDatabase(boolean appIsForeground) {
        return !appIsForeground;
    }
    private void setUserOnline() {
        // Only set user online if user is authenticated
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".setUserOnline"
                    + ": User not authenticated, skipping setUserOnline");
            return;
        }

        userStatusDbRef.setValue(buildOnline())
                .addOnSuccessListener(v ->
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".setUserOnline"
                            + ": ✅ setUserOnline ok"))
                .addOnFailureListener(e ->
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".setUserOnline"
                            + ": ❌ setUserOnline failed", e));
    }

    private void ensureConnectionListener() {
        if (connectedListener != null) return;

        connectedRef = FirebaseDatabase.getInstance().getReference(".info/connected");
        connectedListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Boolean connected = snapshot.getValue(Boolean.class);
                if (!Boolean.TRUE.equals(connected)) return;

                if (userStatusDbRef == null) return;

                userStatusDbRef.onDisconnect().updateChildren(buildAway());

                if (!appInForeground) return;

                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onDataChange"
                        + ": 🔁 RTDB reconnected; refreshing presence");
                setUserOnline();
                cancelHeartbeat();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onCancelled"
                        + ": ⚠️ .info/connected listener cancelled", error.toException());
            }
        };

        connectedRef.addValueEventListener(connectedListener);
    }

    private void removeConnectionListener() {
        if (connectedRef == null || connectedListener == null) return;

        connectedRef.removeEventListener(connectedListener);
        connectedListener = null;
        connectedRef = null;
    }

    public Task<Void> forceUserOffline(@NonNull String uid) {
        // Validate that uid is not null or empty
        if (uid == null || uid.isEmpty()) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".forceUserOffline"
                    + ": Cannot force user offline - invalid UID");
            return Tasks.forException(new IllegalArgumentException("Invalid UID"));
        }

        cancelHeartbeat();                                   // stop worker first

        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("status")
                .child(uid);

        Map<String, Object> offline = new HashMap<>();
        offline.put("state",          "offline");
        offline.put("last_heartbeat", 0L);

        return ref.updateChildren(offline)     // <-- return the Task to caller
                .addOnSuccessListener(v ->
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".forceUserOffline"
                                + ": ✅ user " + uid + " marked offline"))
                .addOnFailureListener(e ->
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".forceUserOffline"
                                + ": ❌ could not mark offline", e));
    }

    /**
     * Check backend service availability
     */
    private void checkBackendAvailability() {
        if (serviceChecker == null) return;
        
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkBackendAvailability: Checking backend service availability");
        serviceChecker.checkServiceAvailability(new BackendServiceChecker.ServiceCheckCallback() {
            @Override
            public void onServiceAvailable() {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkBackendAvailability: Backend service is available");
                isBackendAvailable = true;
                // Notify any listeners that backend is available
                notifyBackendAvailabilityChanged(true);
            }

            @Override
            public void onServiceUnavailable(String reason) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".checkBackendAvailability: Backend service is unavailable: " + reason);
                isBackendAvailable = false;
                // Notify any listeners that backend is unavailable
                notifyBackendAvailabilityChanged(false);
            }
        });
    }
    
    /**
     * Get current backend availability status
     */
    public boolean isBackendAvailable() {
        return isBackendAvailable;
    }

    /**
     * Update backend availability status so other activities can query
     * the latest value.
     */
    public void setBackendAvailable(boolean available) {
        isBackendAvailable = available;
    }
    
    /**
     * Get the backend service checker instance
     */
    public BackendServiceChecker getServiceChecker() {
        return serviceChecker;
    }
    
    /**
     * Notify listeners about backend availability changes
     * This can be enhanced with proper event bus or observer pattern
     */
    private void notifyBackendAvailabilityChanged(boolean available) {
        // For now, we'll let activities query the state directly
        // This could be enhanced with a proper event system if needed
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".notifyBackendAvailabilityChanged: Backend availability changed: " + available);
    }
    
    /**
     * Configure default project ID if not already set
     */
    private void configureDefaultProjectId() {
        SharedPreferences prefs =
                getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);

        // Always attempt to read the project ID from google-services.json
        String firebaseProjectId = null;
        try {
            FirebaseApp app = FirebaseApp.initializeApp(this);
            if (app != null && app.getOptions() != null) {
                firebaseProjectId = app.getOptions().getProjectId();
            }
        } catch (IllegalStateException e) {
            Log.w("TAG_Soccer", "FirebaseApp not initialized", e);
            prefs.edit().remove("backend_project_id").apply();
            return;
        }

        if (firebaseProjectId == null || firebaseProjectId.isEmpty()) {
            Log.w("TAG_Soccer", "Project ID missing in google-services.json");
            prefs.edit().remove("backend_project_id").apply();
            return;
        }

        serviceChecker.setProjectId(firebaseProjectId);
        // Clean up any stored value from older versions
        prefs.edit().remove("backend_project_id").apply();
        Log.d(
                "TAG_Soccer",
                getClass().getSimpleName() + ".configureDefaultProjectId: Set project ID to " + firebaseProjectId
        );
    }
    
    /**
     * Debug method to manually test backend service availability
     * Can be called from debugging sessions
     */
    public void debugTestBackendService() {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".debugTestBackendService: === DEBUG: Testing Backend Service ===");
        if (serviceChecker != null) {
            serviceChecker.testServiceCheck();
        } else {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".debugTestBackendService: Service checker not initialized");
        }
    }
    private boolean startupConsentFinished;
    // Three retries per process, independent of whether the offline menu is usable.
    private static final long[] CONSENT_RETRY_DELAYS_MS = {5_000L, 15_000L, 45_000L};
    private final Handler consentRetryHandler = new Handler(Looper.getMainLooper());
    private boolean consentRetryPending;
    private int consentRetriesStarted;
    private long consentRetryAt;
    private Runnable consentRetryRunnable;
    private WeakReference<Activity> consentRetryHost = new WeakReference<>(null);
    private boolean adsInitializationScheduled;

    public boolean canRequestAds() {
        return GlobalAgePolicy.allowsOptionalCollection(this) && startupConsentFinished
                && UserMessagingPlatform.getConsentInformation(this).canRequestAds();
    }

    public boolean isStartupConsentFinished() {
        return startupConsentFinished;
    }

    private void finishStartupConsent(Activity activity) {
        boolean firstCompletion = !startupConsentFinished;
        consentRetryPending = false;
        cancelConsentRetry();
        consentRequestInProgress.set(false);
        startupConsentFinished = true;
        if (canRequestAds()) initializeWebViewAndAds();
        if (firstCompletion && activity instanceof MenuActivity) {
            activity.getWindow().getDecorView().post(
                    () -> ((MenuActivity) activity).continueStartupAfterConsent());
        }
    }

    public void refreshConsentIfNeeded(Activity activity) {
        if (consentRequestInProgress.get()) return;
        if (!startupConsentFinished) {
            requestConsent(activity);
            return;
        }
        if (!consentRetryPending || consentRetriesStarted >= CONSENT_RETRY_DELAYS_MS.length
                || !canRetryConsent(activity)) return;
        cancelConsentRetry();
        long remaining = consentRetryAt - SystemClock.elapsedRealtime();
        if (remaining > 0) {
            consentRetryHost = new WeakReference<>(activity);
            consentRetryRunnable = () -> {
                Activity host = consentRetryHost.get();
                consentRetryRunnable = null;
                consentRetryHost.clear();
                refreshConsentIfNeeded(host);
            };
            consentRetryHandler.postDelayed(consentRetryRunnable, remaining);
        } else {
            consentRetriesStarted++;
            Log.d(TAG, "UMP: retrying startup consent, attempt=" + consentRetriesStarted);
            requestConsent(activity);
        }
    }

    protected boolean canRetryConsent(Activity activity) {
        return isActivityReadyForWindow(activity) && activity.hasWindowFocus()
                && isNetworkAvailable(activity);
    }

    public void onConsentHostStopped(Activity activity) {
        if (consentRetryHost.get() == activity) cancelConsentRetry();
    }

    private void cancelConsentRetry() {
        if (consentRetryRunnable != null) consentRetryHandler.removeCallbacks(consentRetryRunnable);
        consentRetryRunnable = null;
        consentRetryHost.clear();
    }

    private void failStartupConsent(Activity activity, FormError error) {
        // Continue offline without changing consent. A failure is not a user decision.
        finishStartupConsent(activity);
        consentRetryPending = error.getErrorCode() == FormError.ErrorCode.INTERNET_ERROR
                || error.getErrorCode() == FormError.ErrorCode.TIME_OUT;
        if (consentRetryPending && consentRetriesStarted < CONSENT_RETRY_DELAYS_MS.length) {
            consentRetryAt = SystemClock.elapsedRealtime()
                    + CONSENT_RETRY_DELAYS_MS[consentRetriesStarted];
            refreshConsentIfNeeded(activity);
        }
    }

    public void requestConsent(Activity activity) {
        if (!GlobalAgePolicy.allowsOptionalCollection(this)) {
            ConsentUtils.updateFirebaseAnalyticsConsent(this);
            if (GlobalAgePolicy.canEnter(this)) finishStartupConsent(activity);
            return;
        }
        if (!isStartupConsentWindowReady(activity)) {
            Log.d(TAG, getClass().getSimpleName() + ".requestConsent: activity is not ready; deferring");
            return;
        }
        if (!consentRequestInProgress.compareAndSet(false, true)) {
            Log.d(TAG, getClass().getSimpleName() + ".requestConsent: request already in progress");
            return;
        }
        Log.d(
                "TAG_Soccer",
                getClass().getSimpleName() + ".requestConsent: starting"
        );

        ConsentRequestParameters params = new ConsentRequestParameters
                .Builder()
                .setTagForUnderAgeOfConsent(false)
                .build();

        ConsentInformation consentInformation = UserMessagingPlatform.getConsentInformation(activity);
        consentInformation.requestConsentInfoUpdate(
                activity,
                params,
                () -> {
                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".requestConsent: consent info updated. form available=" + consentInformation.isConsentFormAvailable()
                    );
                    ConsentUtils.updateFirebaseAnalyticsConsent(activity);
                    if (!isStartupConsentWindowReady(activity)) {
                        Log.d(TAG, getClass().getSimpleName() + ".requestConsent: activity stopped before form load; deferring");
                        consentRequestInProgress.set(false);
                    } else if (consentInformation.isConsentFormAvailable()) {
                        loadAndShowConsentForm(activity);
                    } else {
                        finishStartupConsent(activity);
                    }
                },
                formError -> {
                    failStartupConsent(activity, formError);
                    Log.w("TAG_Soccer", "UMP: Failed to update consent info: " + formError.getMessage());
                }
        );
    }

    public void showAdsConsentForm(Activity activity) {
        if (!GlobalAgePolicy.allowsOptionalCollection(this)) return;
        Log.d(
                "TAG_Soccer",
                getClass().getSimpleName() + ".showAdsConsentForm: showing privacy options"
        );

        if (!isNetworkAvailable(activity)) {
            Toast.makeText(
                    activity,
                    R.string.no_internet_for_privacy_options,
                    Toast.LENGTH_LONG)
                    .show();
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".showAdsConsentForm: no network"
            );
            return;
        }

        /* in SoccerApp.showAdsConsentForm() */
        UserMessagingPlatform.showPrivacyOptionsForm(
                activity,
                formError -> {
                    if (formError != null) {
                        Log.w("TAG_Soccer", "UMP: " + formError.getMessage());
                        return;
                    }

                    boolean personalised = ConsentUtils.isPersonalisedAllowed(activity);

                    PreferenceManager.getDefaultSharedPreferences(activity)
                            .edit()
                            .putBoolean("personalised_ads", personalised)
                            .apply();

                    Log.d("TAG_Soccer",
                            "showAdsConsentForm: user selected "
                                    + (personalised ? "PERSONALISED" : "NPA"));
                    
                    // Update Firebase Analytics consent (supports both EEA and US regulations)
                    ConsentUtils.updateFirebaseAnalyticsConsent(activity);
                });
    }

    private void loadAndShowConsentForm(Activity activity) {
        if (!isStartupConsentWindowReady(activity)) {
            consentRequestInProgress.set(false);
            Log.d(TAG, getClass().getSimpleName() + ".loadAndShowConsentForm: activity is not ready; deferring");
            return;
        }
        UserMessagingPlatform.loadConsentForm(
                activity,
                consentForm -> {
                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".loadAndShowConsentForm: form loaded"
                    );
                    if (!isStartupConsentWindowReady(activity)) {
                        consentRequestInProgress.set(false);
                        Log.d(TAG, getClass().getSimpleName() + ".loadAndShowConsentForm: activity stopped before form show; deferring");
                    } else if (UserMessagingPlatform.getConsentInformation(activity).getConsentStatus()
                            == ConsentInformation.ConsentStatus.REQUIRED) {
                        consentForm.show(
                                activity,
                                formError -> {
                                    if (formError != null) {
                                        Log.w("TAG_Soccer", "UMP: Consent form error: " + formError.getMessage());
                                        failStartupConsent(activity, formError);
                                        return;
                                    } else {
                                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".loadAndShowConsentForm: form dismissed");
                                        Log.d(
                                                "TAG_Soccer",
                                                getClass().getSimpleName() +
                                                        ".loadAndShowConsentForm: consent status=" +
                                                        UserMessagingPlatform.getConsentInformation(activity)
                                                                .getConsentStatus()
                                        );
                                        boolean personalised = ConsentUtils.isPersonalisedAllowed(activity);
                                        PreferenceManager.getDefaultSharedPreferences(activity)
                                                .edit().putBoolean("personalised_ads", personalised).apply();
                                        
                                        // Update Firebase Analytics consent (supports both EEA and US regulations)
                                        ConsentUtils.updateFirebaseAnalyticsConsent(activity);
                                    }
                                    finishStartupConsent(activity);
                                });
                    } else {
                        finishStartupConsent(activity);
                        Log.d(
                                "TAG_Soccer",
                                getClass().getSimpleName() + ".loadAndShowConsentForm: consent not required"
                        );
                    }
                },
                formError -> {
                    failStartupConsent(activity, formError);
                    Log.w("TAG_Soccer", "UMP: Failed to load consent form: " + formError.getMessage());
                }
        );
    }

    private boolean isStartupConsentWindowReady(Activity activity) {
        return isActivityReadyForWindow(activity)
                && (consentRetriesStarted == 0 || activity.hasWindowFocus());
    }

    private static boolean isActivityReadyForWindow(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return false;
        }
        if (activity instanceof LifecycleOwner
                && !((LifecycleOwner) activity).getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            return false;
        }
        if (activity.getWindow() == null) {
            return false;
        }
        View decorView = activity.getWindow().getDecorView();
        return decorView != null && decorView.isAttachedToWindow();
    }

    private static boolean isNetworkAvailable(Context context) {
        ConnectivityManager cm =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /**
     * Check language preference and apply it, or load from Firestore if user is logged in
     */
    private void checkLanguagePreference() {
        String currentLanguageCode = LanguageManager.getCurrentLanguageCode(this);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkLanguagePreference: current language code: " + currentLanguageCode);
        
        // Apply the current language setting
        LanguageManager.applyLanguage(this, currentLanguageCode);
        
        // If user is logged in, load language preference from Firestore
        LanguageManager.loadLanguageFromFirestore(this);
    }

    /**
     * Load Facebook client token from assets if available
     * @return The client token string, or null if not found
     */
    private String loadFacebookClientTokenFromAssets() {
        try (InputStream is = getAssets().open("facebook_client_token");
             BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
            String line = reader.readLine();
            if (line != null) {
                String trimmed = line.trim();
                if (!trimmed.isEmpty()) {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".loadFacebookClientTokenFromAssets: Loaded client token from asset");
                    return trimmed;
                }
            }
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loadFacebookClientTokenFromAssets: facebook_client_token asset was empty");
        } catch (IOException e) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".loadFacebookClientTokenFromAssets: facebook_client_token asset not found", e);
        }
        return null;
    }
    
    /**
     * Initialize MobileAds SDK in a non-blocking way.
     * 
     * This method delays MobileAds initialization to prevent ANR during app startup.
     * The issue: MobileAds.initialize() internally triggers WebView initialization and
     * DynamiteModule loading, which can block the main thread for 5+ seconds on first launch
     * (Chromium provider + ContentProvider access).
     * 
     * Solution: Delay initialization by 5 seconds to allow the first activity to display
     * and the app to become responsive before starting heavy initialization.
     * 
     * MobileAds.initialize() MUST be called on the main thread (SDK requirement),
     * but we use postDelayed() to ensure it happens AFTER the app is fully started.
     * 
     * The 5-second delay was chosen based on ANR analysis showing that DynamiteModule
     * ContentProvider access can take longer than 2 seconds on slower devices.
     */
    private void initializeWebViewAndAds() {
        if (adsInitializationScheduled || !canRequestAds()) return;
        adsInitializationScheduled = true;
        // Delay MobileAds initialization by 5 seconds to avoid blocking app startup
        // This gives time for the splash screen and first activity to render
        // and for the system to settle before heavy SDK initialization
        MAIN_HANDLER.postDelayed(() -> {
            if (!canRequestAds()) {
                adsInitializationScheduled = false;
                return;
            }
            try {
                MobileAds.initialize(this, initializationStatus -> {
                    Log.d(TAG, getClass().getSimpleName() + ".initializeWebViewAndAds: MobileAds initialized successfully");
                });
            } catch (Exception e) {
                // Catch any exceptions during initialization to prevent crashes
                Log.e(TAG, getClass().getSimpleName() + ".initializeWebViewAndAds: Failed to initialize MobileAds", e);
            }
        }, 5000); // 5 second delay
    }
    
    /**
     * Get the analytics manager instance for tracking user research events
     * @return AnalyticsManager instance
     */
    public AnalyticsManager getAnalyticsManager() {
        return analyticsManager;
    }
    
    /**
     * Get the Remote Config helper for A/B testing
     * @return RemoteConfigHelper instance
     */
    public RemoteConfigHelper getRemoteConfigHelper() {
        return remoteConfigHelper;
    }


}
