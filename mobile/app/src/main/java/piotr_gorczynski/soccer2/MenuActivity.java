package piotr_gorczynski.soccer2;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import androidx.appcompat.widget.Toolbar;
import android.view.Menu;
import android.view.MenuItem;

import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.crashlytics.FirebaseCrashlytics;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import androidx.appcompat.app.AlertDialog;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.UserMessagingPlatform;



public class MenuActivity extends BaseActivity {
    private InterstitialAd mInterstitialAd;
    private Runnable pendingAdContinuation;
    private boolean adFlowInProgress;
    private TournamentPromotionCard tournamentPromotionCard;
    private boolean tournamentPromotionOpening;
    private boolean tournamentPromotionLoginOpening;
    private String confirmedTermsUid;
    private final ActivityResultLauncher<Intent> tournamentPromoLoginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> onTournamentPromotionLoginReturned());

    private static final String PREF_AD_COUNTER = "adsCounter";
    private static final String PREF_AD_FREQUENCY = "adsFrequency";
    private static final int DEFAULT_AD_FREQUENCY = 10;
    private static final int FAILSAFE_AD_FREQUENCY = 2;
    private static final long AD_RETRY_DELAY_MS = 30_000L;

    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 101;

    private static final String PREF_FCM_TOKEN = "fcmToken";
    static final String PREF_LAST_INVITES_SEEN_TIMESTAMP = "lastInvitesSeenTimestamp";
    private static final String PREF_LAST_ACTIVE_TIMESTAMP = "lastActiveTimestamp";

    private static final long RUNNING_PLAYER_FRAME_DURATION_MS = 125L;

    private Task<DocumentSnapshot> nicknameProfileTask;
    private String nicknameProfileUid;
    private boolean isBackendAvailable = true; // Track backend availability
    // Track whether we've already shown the offline toast while the
    // backend is unavailable to avoid spamming the user on every resume
    private boolean backendUnavailableToastShown = false;
    private boolean isBackendCheckInProgress = false;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    private boolean networkCallbackRegistered = false;
    private BackendServiceChecker serviceChecker;
    private Menu optionsMenu; // Hold reference to menu for updating warning icon
    private MenuItem accountMenuItem; // Reference to account menu item
    private SupportInboxController supportInbox;
    private boolean supportMenuStarted;
    private String currentLanguage;
    private AnalyticsManager analyticsManager;
    private final Handler adRetryHandler = new Handler(Looper.getMainLooper());
    private final Runnable adRetryRunnable = this::loadInterstitialAd;
    private boolean isAdLoading = false;
    private boolean globalUninstallPending = false; // true from when the user clicks "Uninstall" until focus returns after the bridge/dialog finishes
    private boolean globalUninstallDialogOpen = false; // true from when the system dialog is launched until focus returns
    private boolean awaitingGlobalUninstallResult = false;
    private AlertDialog globalUninstallDialog; // reference to the currently-showing uninstall dialog
    private final Set<AlertDialog> managedDialogs = Collections.newSetFromMap(new IdentityHashMap<>());
    private View loadingOverlay;
    private boolean menuInitializationPending = true;
    private boolean menuResumeWorkPending = true;
    private boolean nicknameScreenOpen;
    private boolean actionOverlayPending;
    private int menuCheckGeneration;
    private static final long MENU_INITIALIZATION_TIMEOUT_MS = 20_000L;
    private final Handler overlayHandler = new Handler(Looper.getMainLooper());
    private final Runnable hideOverlayRunnable = this::hideLoadingOverlayImmediate;
    private final Runnable menuInitializationTimeout = () -> {
        if (!menuInitializationPending || isFinishing() || isDestroyed()) return;
        // Ignore late results from the timed-out check instead of flashing online again.
        menuCheckGeneration++;
        isBackendCheckInProgress = false;
        termsCheckInFlight = false;
        pendingTermsAction = null;
        menuResumeWorkPending = false;
        showBackendUnavailable();
        maybeRevealResolvedMenu();
    };
    private final ActivityResultLauncher<Intent> uninstallGlobalAppLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                awaitingGlobalUninstallResult = false;
                globalUninstallDialogOpen = false;
                globalUninstallPending = false;

                boolean uninstallSucceeded = result.getResultCode() == Activity.RESULT_OK;
                boolean globalStillInstalled = BangladeshMigrationHelper.isGlobalAppInstalled(this);
                Log.d("TAG_Soccer", "MenuActivity.uninstallGlobalAppLauncher: resultCode=" + result.getResultCode()
                        + ", uninstallSucceeded=" + uninstallSucceeded
                        + ", globalStillInstalled=" + globalStillInstalled);

                if (globalStillInstalled) {
                    Log.w("TAG_Soccer", "MenuActivity.uninstallGlobalAppLauncher: Global app still installed after uninstall flow; onResume will re-check");
                    // Do not re-prompt here; the upcoming onResume cycle will call
                    // checkAndShowUninstallGlobalPrompt() and show the dialog if needed,
                    // avoiding a double-dialog race with the backend-availability callback.
                    return;
                }

                Log.d("TAG_Soccer", "MenuActivity.uninstallGlobalAppLauncher: Global app uninstall confirmed");
            });
    private long loadingOverlayShownAtMs = 0L;
    private static final long MIN_LOADING_OVERLAY_DURATION_MS = 250L;

    private ImageView runningPlayerView;
    private Bitmap[][] runningPlayerFrames;
    private boolean runningPlayerLoading, runningPlayerLoadFailed;
    private volatile boolean runningPlayerReleased;
    private int runningPlayerFrameIndex = 0;
    private int runningPlayerRowIndex = 0;
    private boolean isRunningPlayerAnimationStarted = false;
    private final Handler runningPlayerHandler = new Handler(Looper.getMainLooper());
    private final Runnable runningPlayerAnimator = new Runnable() {
        @Override
        public void run() {
            if (!isRunningPlayerAnimationStarted
                    || runningPlayerView == null
                    || runningPlayerFrames == null
                    || runningPlayerFrames.length == 0) {
                return;
            }

            Bitmap[] currentRowFrames = getCurrentRunningPlayerRowFrames();
            if (currentRowFrames == null || currentRowFrames.length == 0) {
                return;
            }

            if (runningPlayerFrameIndex >= currentRowFrames.length) {
                runningPlayerFrameIndex = 0;
            }

            runningPlayerView.setImageBitmap(currentRowFrames[runningPlayerFrameIndex]);
            runningPlayerFrameIndex = (runningPlayerFrameIndex + 1) % currentRowFrames.length;
            runningPlayerHandler.postDelayed(this, RUNNING_PLAYER_FRAME_DURATION_MS);
        }
    };

    private Bitmap[] getCurrentRunningPlayerRowFrames() {
        if (runningPlayerFrames == null || runningPlayerFrames.length == 0) {
            return null;
        }

        if (runningPlayerRowIndex < 0 || runningPlayerRowIndex >= runningPlayerFrames.length) {
            runningPlayerRowIndex = 0;
        }

        Bitmap[] currentRow = runningPlayerFrames[runningPlayerRowIndex];
        if (currentRow != null && currentRow.length > 0) {
            return currentRow;
        }

        for (int i = 0; i < runningPlayerFrames.length; i++) {
            Bitmap[] candidate = runningPlayerFrames[i];
            if (candidate != null && candidate.length > 0) {
                runningPlayerRowIndex = i;
                return candidate;
            }
        }

        return null;
    }

    private void configureRunningPlayerClickListener() {
        if (runningPlayerView == null) {
            return;
        }

        if (runningPlayerFrames == null) {
            runningPlayerView.setOnClickListener(null);
            runningPlayerView.setClickable(false);
            return;
        }

        int availableRows = 0;
        for (Bitmap[] rowFrames : runningPlayerFrames) {
            if (rowFrames != null && rowFrames.length > 0) {
                availableRows++;
            }
        }

        if (availableRows < 2) {
            runningPlayerView.setOnClickListener(null);
            runningPlayerView.setClickable(false);
            return;
        }

        runningPlayerView.setClickable(true);
        runningPlayerView.setOnClickListener(v -> toggleRunningPlayerRow());
    }

    private void toggleRunningPlayerRow() {
        if (runningPlayerFrames == null || runningPlayerFrames.length < 2 || runningPlayerView == null) {
            return;
        }

        int totalRows = runningPlayerFrames.length;
        int nextRowIndex = (runningPlayerRowIndex + 1) % totalRows;
        int attempts = totalRows;
        while (attempts-- > 0) {
            Bitmap[] candidate = runningPlayerFrames[nextRowIndex];
            if (candidate != null && candidate.length > 0) {
                runningPlayerRowIndex = nextRowIndex;
                if (runningPlayerFrameIndex >= candidate.length) {
                    runningPlayerFrameIndex = runningPlayerFrameIndex % candidate.length;
                }
                int displayIndex = runningPlayerFrameIndex - 1;
                if (displayIndex < 0) {
                    displayIndex = candidate.length - 1;
                }
                if (displayIndex < candidate.length) {
                    runningPlayerView.setImageBitmap(candidate[displayIndex]);
                }
                return;
            }
            nextRowIndex = (nextRowIndex + 1) % totalRows;
        }
    }



    private void recycleBitmapArray(Bitmap[] frames) {
        if (frames == null) {
            return;
        }
        for (Bitmap frame : frames) {
            if (frame != null && !frame.isRecycled()) {
                frame.recycle();
            }
        }
    }



    /**
     * Helper to fetch user details from Firestore and update prefs/UI. This is
     * primarily used on cold start when Firebase already has an authenticated
     * user but the local SharedPreferences are empty.
     */
    private void fetchNicknameFromFirestore(@NonNull String uid,
                                            @NonNull SharedPreferences prefs,
                                            @NonNull Runnable onMissing) {

        // Skip nickname fetch if backend is unavailable to prevent Firestore errors
        if (!isBackendAvailable) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".fetchNicknameFromFirestore: Skipping nickname fetch - backend unavailable");
            // Unavailable is not evidence that a profile has no nickname.
            return;
        }

        if (nicknameProfileTask == null || nicknameProfileTask.isComplete() || !uid.equals(nicknameProfileUid)) {
            nicknameProfileUid = uid;
            nicknameProfileTask = loadMenuProfile(uid);
        }
        TextView loadingLabel = findViewById(R.id.nicknameLabel);
        if (loadingLabel != null && (prefs.getString("nickname", "").trim().isEmpty()
                || !uid.equals(prefs.getString("uid", null)))) {
            loadingLabel.setText(R.string.menu_loading_message);
        }
        updateUiForAuthState();
        final int profileGeneration = menuCheckGeneration;
        nicknameProfileTask.addOnSuccessListener(doc -> {
                    if (profileGeneration != menuCheckGeneration || isFinishing() || isDestroyed() || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
                    String remoteNick = doc.getString("nickname");
                    String remoteEmail = doc.getString("email");
                    String remoteMethod = doc.getString("method");
                    if (doc.exists() && remoteNick != null && !remoteNick.trim().isEmpty()) {
                        SharedPreferences.Editor ed = prefs.edit();
                        String local = prefs.getString("nickname", null);
                        if (!uid.equals(prefs.getString("uid", null))) {
                            ed.putString("uid", uid);
                        }
                        if (local == null || !local.equals(remoteNick) || !uid.equals(prefs.getString("uid", null))) {
                            ed.putString("nickname", remoteNick);
                            TextView nicknameLabel = findViewById(R.id.nicknameLabel);
                            String labelText = SafeStringFormatter.safeGetString(this, R.string.hello_nickname, remoteNick);
                            if (nicknameLabel != null) {
                                nicknameLabel.setText(labelText);
                                Log.d(
                                        "TAG_Soccer",
                                        getClass().getSimpleName()
                                                + ".fetchNicknameFromFirestore: nicknameLabel=\""
                                                + labelText
                                                + "\""
                                );
                            } else {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".fetchNicknameFromFirestore: nicknameLabel is null, layout may not be properly inflated");
                            }
                        }
                        String localEmail = prefs.getString("email", null);
                        if (remoteEmail != null && (localEmail == null || !localEmail.equals(remoteEmail))) {
                            ed.putString("email", remoteEmail);
                        }
                        String localMethod = prefs.getString("method", null);
                        if (remoteMethod != null && (localMethod == null || !localMethod.equals(remoteMethod))) {
                            ed.putString("method", remoteMethod);
                        }
                        ed.apply();

                        updateUiForAuthState();
                        checkAndUpdateBlockedInviteWarning();
                    } else {
                        updateUiForAuthState();
                        if (uid.equals(FirebaseAuth.getInstance().getUid())) {
                            onMissing.run();
                        } else {
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".fetchNicknameFromFirestore: user changed, skipping nickname prompt");
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    if (profileGeneration != menuCheckGeneration || isFinishing() || isDestroyed() || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
                    Log.w("TAG_Soccer", "MenuActivity: server profile unavailable", e);
                    showBackendUnavailable();
                })
                .addOnCompleteListener(task -> maybeRevealResolvedMenu());
    }

    protected Task<DocumentSnapshot> loadMenuProfile(String uid) {
        return NicknameProfileLoader.load(FirebaseFirestore.getInstance().collection("users").document(uid));
    }

    private boolean termsCheckInFlight;
    private boolean termsScreenOpen;
    private Runnable pendingTermsAction;
    private void ensureTermsAccepted(@NonNull String uid) {
        checkTerms(uid, null);
    }
    private void checkTerms(String uid, Runnable allowed) {
        if (!isBackendAvailable) {
            pendingTermsAction = null;
            return;
        }
        if (termsScreenOpen || isFinishing() || isDestroyed()) return;
        if (allowed != null) pendingTermsAction = () -> {
            // A resume may restart the Terms read, but must not carry a previous
            // account's navigation into a newly authenticated session.
            if (uid.equals(FirebaseAuth.getInstance().getUid())) allowed.run();
        };
        if (termsCheckInFlight) return;
        termsCheckInFlight = true;
        final int termsGeneration = menuCheckGeneration;
        String loginAttempt = PendingLoginSuccess.attempt(this, uid);
        TermsPolicy policy = TermsPolicy.required(AppFlavourDetector.isBangladeshFlavour(this), LanguageManager.getCurrentLanguageCode(this));
        readTermsAcceptance(uid, policy)
            .addOnSuccessListener(ok -> {
                if (termsGeneration != menuCheckGeneration) return;
                termsCheckInFlight = false;
                Runnable action = pendingTermsAction;
                pendingTermsAction = null;
                if (!uid.equals(FirebaseAuth.getInstance().getUid()) || isFinishing() || isDestroyed()
                        || !isBackendAvailable) return;
                if (ok) {
                    confirmedTermsUid=uid;
                    if (loginAttempt != null) {
                        FirebaseFirestore.getInstance().collection("users").document(uid)
                            .get(com.google.firebase.firestore.Source.SERVER)
                            .addOnSuccessListener(profile -> {
                                if (uid.equals(FirebaseAuth.getInstance().getUid())
                                        && !isFinishing() && !isDestroyed()) {
                                    PendingLoginSuccess.complete(this, uid, loginAttempt, true,
                                            profile.getString("nickname"),
                                            ((SoccerApp) getApplication()).getAnalyticsManager());
                                }
                            }).addOnFailureListener(error -> {
                                if (uid.equals(FirebaseAuth.getInstance().getUid())
                                        && loginAttempt.equals(PendingLoginSuccess.attempt(this, uid))) {
                                    ((SoccerApp) getApplication()).getAnalyticsManager()
                                        .trackOnboardingStep("readiness", "failure", "unknown");
                                }
                            });
                    }
                    if (action != null) action.run();
                } else {
                    confirmedTermsUid=null;
                    openRequiredTerms();
                }
            }).addOnFailureListener(error -> {
                if (termsGeneration != menuCheckGeneration) return;
                termsCheckInFlight = false;
                pendingTermsAction = null;
                if (uid.equals(FirebaseAuth.getInstance().getUid()) && !isFinishing() && !isDestroyed())
                    showBackendUnavailable();
            }).addOnCompleteListener(task -> maybeRevealResolvedMenu());
    }
    protected Task<Boolean> readTermsAcceptance(String uid, TermsPolicy policy) {
        return new TermsRepository(FirebaseFirestore.getInstance()).accepted(uid, policy);
    }
    private String termsTournamentSourceUid;
    private void openRequiredTerms() {
        if (termsScreenOpen || !isBackendAvailable) return;
        termsScreenOpen = true;
        overlayHandler.removeCallbacks(menuInitializationTimeout);
        Intent termsIntent=new Intent(this, TermsActivity.class);
        if (AppFlavourDetector.isBangladeshFlavour(this)) termsIntent.putExtra(TermsActivity.ENTRY_SOURCE,
                (FirebaseAuth.getInstance().getUid()!=null && FirebaseAuth.getInstance().getUid().equals(termsTournamentSourceUid))
                        || PendingTournamentPromotion.hasSelectionForUser(this,FirebaseAuth.getInstance().getUid(),System.currentTimeMillis())
                        ? "tournament" : "onboarding");
        termsTournamentSourceUid=null;
        MenuActivity.super.startActivity(termsIntent);
    }
    @Override public void startActivity(Intent intent) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || (intent.getComponent() != null &&
                TermsActivity.class.getName().equals(intent.getComponent().getClassName()))) {
            super.startActivity(intent);
        } else {
            if (AppFlavourDetector.isBangladeshFlavour(this))
                termsTournamentSourceUid=TermsActivity.isTournamentDestination(intent) ? uid : null;
            checkTerms(uid, () -> {
                termsTournamentSourceUid=null;
                if (intent.getComponent()!=null && PickNicknameActivity.class.getName().equals(intent.getComponent().getClassName())) {
                    nicknameScreenOpen = true;
                    overlayHandler.removeCallbacks(menuInitializationTimeout);
                }
                MenuActivity.super.startActivity(intent);
            });
        }
    }

    /* ───────────── misc tasks that must always run on launch ───────────── */
    @SuppressLint("ApplySharedPref")
    private void runHousekeeping() {
        String uid = FirebaseAuth.getInstance().getUid();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        if (uid == null) {
            Log.w(
                    "TAG_Soccer",
                    getClass().getSimpleName()
                            + ".runHousekeeping"
                            + ": ⚠️ No logged-in user; clearing stored credentials"
            );
            // Note: Preserve ads consent data as requested in issue - only clear if there are specific user-related data in default prefs
            // Currently no user-specific data is stored in default SharedPreferences, so we don't need to clear anything
            // prefs.edit().clear().commit(); // Commented out to preserve ads consent data
            ((SoccerApp) getApplication()).unregisterFromFcm();
            // Removed Firestore terminate/clearPersistence to prevent AsyncQueue threading crash
            return;
        }

        // 🔄 Sync nickname from Firestore
        fetchNicknameFromFirestore(uid, prefs, () -> {});

        DocumentReference docRef = FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid);
        docRef.get().addOnSuccessListener(doc -> {
                String emailField = doc.getString("email");
                String methodField = doc.getString("method");
                String facebookIdField = doc.getString("facebookId");
                Boolean accountDeleted = doc.getBoolean("accountDeleted");
                
                // Check if account is deleted - logout if true
                if (accountDeleted != null && accountDeleted) {
                    Log.w("TAG_Soccer", getClass().getSimpleName() + ".runHousekeeping" +
                            ": Account is deleted - logging out user");
                    logoutUser();
                    return;
                }
                
                // Validate required fields based on login method
                boolean shouldLogout = false;
                String logoutReason = "";
                
                if ("facebook.com".equals(methodField)) {
                    // For Facebook login, facebookId is required
                    if (facebookIdField == null || facebookIdField.isEmpty()) {
                        shouldLogout = true;
                        logoutReason = "Missing facebookId for Facebook login";
                    }
                } else if ("google.com".equals(methodField) || "email".equals(methodField)) {
                    // For email/Google login, email is required
                    if (emailField == null || emailField.isEmpty()) {
                        shouldLogout = true;
                        logoutReason = "Missing email for email/Google login";
                    }
                }
                
                if (shouldLogout) {
                    Log.w("TAG_Soccer", getClass().getSimpleName() + ".runHousekeeping" +
                            ": " + logoutReason + " - logging out user");
                    logoutUser();
                    return;
                }

                ((SoccerApp) getApplication()).syncFcmRegistrationIfNeeded();
            }).addOnFailureListener(e -> Log.e("TAG_Soccer", getClass().getSimpleName() + ".runHousekeeping: ❌ Failed to read user document", e));

        // ✅ Call permission request
        requestNotificationPermissionIfNeeded();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("invite_channel", "Game Invites", NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }

        FirebaseFirestore.getInstance()
                .collection("settings")
                .document("adsFreuency")
                .get()
                .addOnSuccessListener(doc -> {
                    Long freq = doc.getLong("value");
                    if (freq != null) {
                        prefs.edit().putInt(PREF_AD_FREQUENCY, freq.intValue()).apply();
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".runHousekeeping: ads frequency=" + freq);
                    }
                })
                .addOnFailureListener(e ->
                        Log.e("TAG_Soccer",
                            getClass().getSimpleName() + ".runHousekeeping: failed to load ads frequency",
                            e));

    }

    private void logoutUser() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) {
            // Only call forceUserOffline if user is actually logged in
            ((SoccerApp) getApplication()).forceUserOffline(uid);
        }

        FirebaseAuth.getInstance().signOut();

        // Remove only user-specific data, preserve language preferences and other device settings
        getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE)
                .edit()
                .remove(PREF_FCM_TOKEN)
                .remove(SoccerApp.FCM_INSTALLATION_ID_PREF)
                .remove("uid")
                .remove("email")
                .remove("nickname")
                .remove("method")
                .remove("facebookId")
                .remove("facebookName")
                .remove("facebookPhotoUrl")
                .apply();

        ((SoccerApp) getApplication()).unregisterFromFcm();

        Toast.makeText(this, R.string.logged_out, Toast.LENGTH_SHORT).show();

        // Update nickname label after logging out
        TextView nicknameLabel = findViewById(R.id.nicknameLabel);
        if (nicknameLabel != null) {
            nicknameLabel.setText(getString(R.string.welcome_to_soccer));
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName()
                            + ".logoutUser: nicknameLabel=\""
                            + nicknameLabel.getText()
                            + "\""
            );
        }

        updateUiForAuthState();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onNewIntent: " + intent.toUri(Intent.URI_INTENT_SCHEME));
    }

    @SuppressLint("ApplySharedPref")
    @Override
    protected void onResume() {
        super.onResume();
        if (!GlobalAgePolicy.canEnter(this)) {
            startActivity(new Intent(this, GlobalAgeActivity.class));
            finish();
            return;
        }
        recordWindowLifecycle("resumed");
        termsScreenOpen = false;
        nicknameScreenOpen = false;
        coverMenuWhileResolving();
        PendingTournamentPromotion.forUser(this,FirebaseAuth.getInstance().getUid(),System.currentTimeMillis());

        String lang = LanguageManager.getCurrentLanguageCode(this);
        if (currentLanguage == null || !currentLanguage.equals(lang)) {
            currentLanguage = lang;
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onResume: language changed to " + lang + ", recreating");
            recreate();
            return;
        }

        if (!((SoccerApp) getApplication()).isStartupConsentFinished()) {
            return; // onPostResume/window focus starts UMP before other startup dialogs.
        }
        if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
            checkAndShowUninstallGlobalPrompt();
            return;
        }

        // Check backend availability when activity resumes - this will trigger authentication logic when done
        loadInterstitialAd();
        checkBackendAvailabilityAndContinue();

        // Ensure the FCM token is stored after login
        ((SoccerApp) getApplication()).syncFcmRegistrationIfNeeded();
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        getWindow().getDecorView().post(this::requestAdsConsentWhenReady);
        getWindow().getDecorView().post(this::runPendingAdContinuation);
        getWindow().getDecorView().post(this::continueTournamentPromotion);
    }

    @Override
    protected void onStart() {
        super.onStart();
        supportMenuStarted = true;
        if (supportInbox != null) supportInbox.start();
        registerNetworkCallback();
        startRunningPlayerAnimation();
        if (tournamentPromotionCard!=null) tournamentPromotionCard.start();
    }

    @Override
    protected void onStop() {
        supportMenuStarted = false;
        if (supportInbox != null) supportInbox.stop();
        if (tournamentPromotionCard!=null) tournamentPromotionCard.stop();
        ((SoccerApp) getApplication()).onConsentHostStopped(this);
        recordWindowLifecycle("stopped");
        overlayHandler.removeCallbacks(menuInitializationTimeout);
        dismissManagedDialogs();
        unregisterNetworkCallback();
        stopRunningPlayerAnimation();
        super.onStop();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && globalUninstallDialogOpen && !awaitingGlobalUninstallResult) {
            // The bridge activity has finished (either the system uninstall dialog was
            // confirmed, cancelled, or the bridge cleaned up after itself).  Clear all
            // in-progress flags and re-evaluate whether the prompt needs to be shown.
            Log.d("TAG_Soccer", "MenuActivity.onWindowFocusChanged: focus returned after uninstall flow; clearing state and rechecking");
            globalUninstallDialogOpen = false;
            globalUninstallPending = false;
            checkAndShowUninstallGlobalPrompt();
        }
        if (hasFocus) {
            requestAdsConsentWhenReady();
            runPendingAdContinuation();
            continueTournamentPromotion();
        }
    }

    private void requestAdsConsentWhenReady() {
        // onPostResume can run before the decor view is attached. Retry when
        // the window gains focus instead of silently losing the consent request.
        if (hasWindowFocus() && canPresentWindow()) {
            SoccerApp app = (SoccerApp) getApplication();
            if (app.isStartupConsentFinished()) {
                app.refreshConsentIfNeeded(this);
                if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
                    checkAndShowUninstallGlobalPrompt();
                }
            } else {
                app.refreshConsentIfNeeded(this);
            }
        }
    }

    public void continueStartupAfterConsent() {
        if (!canPresentWindow()) return;
        if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
            checkAndShowUninstallGlobalPrompt();
            return;
        }
        loadInterstitialAd();
        checkBackendAvailabilityAndContinue();
        ((SoccerApp) getApplication()).syncFcmRegistrationIfNeeded();
    }

    /**
     * Continue with authentication and UI logic after backend availability check is complete
     */
    @SuppressLint("ApplySharedPref")
    private void continueOnResumeAfterBackendCheck() {
        try {
            if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
                checkAndShowUninstallGlobalPrompt();
                return;
            }
            FirebaseAuth auth = FirebaseAuth.getInstance();

            SharedPreferences prefs =
                    getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
            String nickname = prefs.getString("nickname", null);
            if (auth.getCurrentUser() == null) {
                PendingLoginSuccess.clear(this);
                // Remove only user-specific data, preserve language preferences and other device settings
                SharedPreferences.Editor ed = prefs.edit();
                ed.remove("uid")
                  .remove("email")
                  .remove("nickname")
                  .remove("method")
                  .remove("facebookId")
                  .remove("facebookName")
                  .remove("facebookPhotoUrl")
                  .remove("fcmToken")
                  .remove(SoccerApp.FCM_INSTALLATION_ID_PREF);
                // Use apply() instead of commit() to prevent fsync ANR
                ed.apply();

                ((SoccerApp) getApplication()).unregisterFromFcm();
                // Removed Firestore terminate/clearPersistence to prevent AsyncQueue threading crash
                nickname = null;
            } else {
                String uid = auth.getUid();
                if (uid != null) {
                    ensureTermsAccepted(uid);
                    Runnable pickNick = () -> {
                        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                            startActivity(new Intent(this, PickNicknameActivity.class));
                        }
                    };
                    if (nickname == null || nickname.isEmpty()) {
                        fetchNicknameFromFirestore(uid, prefs, pickNick);
                        return;
                    } else {
                        // Refresh nickname in the background to keep prefs in sync
                        fetchNicknameFromFirestore(uid, prefs, () -> {});
                    }
                }
            }

            TextView nicknameLabel = findViewById(R.id.nicknameLabel);
            String labelText;
            if (nickname != null && !nickname.isEmpty()) {
                Log.d(
                        "TAG_Soccer",
                        getClass().getSimpleName()
                                + ".continueOnResumeAfterBackendCheck"
                                + ": Nickname: "
                                + nickname
                );
                labelText = SafeStringFormatter.safeGetString(this, R.string.hello_nickname, nickname);
            } else {
                labelText = getString(R.string.welcome_to_soccer);
            }
            if (nicknameLabel != null) {
                nicknameLabel.setText(labelText);
            } else {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".continueOnResumeAfterBackendCheck: nicknameLabel is null, layout may not be properly inflated");
            }
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName()
                            + ".continueOnResumeAfterBackendCheck: nicknameLabel=\""
                            + labelText
                            + "\""
            );
            updateUiForAuthState();
            checkAndUpdateBlockedInviteWarning(); // Also check on resume

            // Now that all authentication-related checks are done, look for any active match
            checkForActiveMatch();
        

            Button youVsAndroid = findViewById(R.id.youVsAndroidBtn);
            if (youVsAndroid != null) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".continueOnResumeAfterBackendCheck: youVsAndroid=" + youVsAndroid.getText());
            }
        } finally {
            menuResumeWorkPending = false;
            maybeRevealResolvedMenu();
        }
    }

    private void updateUiForAuthState() {
        if (supportInbox != null) supportInbox.refresh(false);
        boolean loggedIn = FirebaseAuth.getInstance().getCurrentUser() != null;
        boolean nicknameLoading = nicknameProfileTask != null && !nicknameProfileTask.isComplete()
                && java.util.Objects.equals(nicknameProfileUid, FirebaseAuth.getInstance().getUid());

        Button inviteBtn = findViewById(R.id.InviteFriend);
        Button pendingBtn = findViewById(R.id.ShowInvites);
        Button tournamentsBtn = findViewById(R.id.openTournamentsBtn);
        Button rankingBtn = findViewById(R.id.openRankingBtn);
        Button myPrizesBtn = findViewById(R.id.openMyPrizesBtn);
        if (myPrizesBtn != null) {
            myPrizesBtn.setVisibility(AppFlavourDetector.supportsPrizeFeatures(this)
                    ? View.VISIBLE : View.GONE);
        }

        // Check if backend is available - if not, disable ALL buttons
        if (!isBackendAvailable || nicknameLoading) {
            // Disable all buttons when backend is unavailable
            if (inviteBtn != null) {
                inviteBtn.setEnabled(false);
                inviteBtn.setAlpha(0.3f);
            }
            if (pendingBtn != null) {
                pendingBtn.setEnabled(false);
                pendingBtn.setAlpha(0.3f);
            }
            if (tournamentsBtn != null) {
                tournamentsBtn.setEnabled(false);
                tournamentsBtn.setAlpha(0.3f);
            }
            if (rankingBtn != null) {
                rankingBtn.setEnabled(false);
                rankingBtn.setAlpha(0.3f);
            }
            if (myPrizesBtn != null) {
                myPrizesBtn.setEnabled(false);
                myPrizesBtn.setAlpha(0.3f);
            }

            return; // Skip the normal auth-based logic
        }

        // Backend is available - proceed with normal auth-based logic
        // Dim buttons when the user is not logged in, but keep them clickable so we can
        // show a toast informing them to register.
        float alpha = loggedIn ? 1f : 0.4f;
        if (inviteBtn != null) {
            inviteBtn.setEnabled(true);
            inviteBtn.setAlpha(alpha);
        }
        if (pendingBtn != null) {
            pendingBtn.setEnabled(true);
            pendingBtn.setAlpha(alpha);
        }
        if (tournamentsBtn != null) {
            tournamentsBtn.setEnabled(true);
            tournamentsBtn.setAlpha(alpha);
        }
        if (rankingBtn != null) {
            rankingBtn.setEnabled(true);
            rankingBtn.setAlpha(alpha);
        }
        if (myPrizesBtn != null) {
            myPrizesBtn.setEnabled(true);
            myPrizesBtn.setAlpha(alpha);
        }
    }

    private void checkForActiveMatch() {
        SharedPreferences prefs =
                getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        String uid = FirebaseAuth.getInstance().getUid();
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForActiveMatch: Auth UID at match-lookup = " + uid);

        if (uid != null) {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            Task<QuerySnapshot> qP0 = db.collectionGroup("matches")
                    .whereEqualTo("status", "active")
                    .whereEqualTo("player0", uid).limit(1).get();
            Task<QuerySnapshot> qP1 = db.collectionGroup("matches")
                    .whereEqualTo("status", "active")
                    .whereEqualTo("player1", uid).limit(1).get();
            Tasks.whenAllSuccess(qP0, qP1).addOnSuccessListener(results -> {
                DocumentSnapshot doc = null;
                for (Object r : results) {
                    QuerySnapshot qs = (QuerySnapshot) r;
                    if (!qs.isEmpty()) {
                        doc = qs.getDocuments().get(0);
                        break;
                    }
                }
                if (doc != null) {
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForActiveMatch"
                            + ": Found active match: "
                            + doc.getReference().getPath()
                            + ". calling startGame...");
                    startGame(doc.getReference().getPath(), prefs);
                } else {
                    continueWithInviteRestore();
                }
            }).addOnFailureListener(err -> {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".checkForActiveMatch"
                        + ": Failed to query active matches → " + err.getMessage(), err);
                continueWithInviteRestore();
            });
        } else {
            /* no UID (not logged-in) → skip active-match lookup */
            continueWithInviteRestore();
        }
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        // Ensure we are using a non-translucent AppCompat theme before inflating the layout.
        // Some OEM skins may override the window background to be transparent, which causes
        // PhoneWindow.generateLayout() to miss the content container and throw
        // "Window couldn't find content container view". Force the safe app theme when we
        // detect a missing/transparent window background.
        enforceSafeTheme();

        /* ① Inflate the view immediately so onResume() has valid widgets */
        try {
            setContentView(R.layout.activity_menu);
        } catch (Exception e) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to set content view", e);
            // Try to handle AppCompat theme/layout initialization failures
            try {
                // Attempt recovery by recreating the activity with basic theme handling
                handleContentViewFailure();
                return;
            } catch (Exception recoveryException) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Recovery failed", recoveryException);
                Toast.makeText(this, getString(R.string.app_launch_failed), Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        }

        setupRunningPlayerAnimation();

        currentLanguage = LanguageManager.getCurrentLanguageCode(this);

        loadingOverlay = findViewById(R.id.menu_loading_overlay);
        if (loadingOverlay != null) {
            loadingOverlay.setOnClickListener(v -> {
                // consume clicks while loading to avoid double taps
            });
        }

        coverMenuWhileResolving();

        // Setup toolbar with defensive error handling
        try {
            Toolbar toolbar = findViewById(R.id.menu_toolbar);
            if (toolbar != null) {
                setSupportActionBar(toolbar);
            } else {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Toolbar not found in layout, continuing without action bar");
            }
        } catch (Exception e) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to setup toolbar", e);
            // Continue without toolbar - non-critical failure
        }

        // Initialize backend service checker
        SoccerApp app = (SoccerApp) getApplication();
        serviceChecker = app.getServiceChecker();
        
        // Get analytics manager for user research
        analyticsManager = app.getAnalyticsManager();
        View promotion=findViewById(R.id.tournamentPromoCard);
        if (AppFlavourDetector.isBangladeshFlavour(this) && promotion!=null) {
            tournamentPromotionCard=new TournamentPromotionCard(promotion,
                    TournamentPromotionCard.firebaseLoader(), this::openTournamentPromotion,
                    () -> hasWindowFocus() && (loadingOverlay == null || loadingOverlay.getVisibility() == View.GONE),
                    analyticsManager::trackTournamentCardImpression);
        }
        
        // Check and show in-app messaging for v7/v8 users
        InAppMessagingHelper.checkAndShowVersionMessage(this, analyticsManager);
        
        // Get initial backend availability state from the app
        isBackendAvailable = app.isBackendAvailable();
        // Backend availability check runs in onResume()

        runHousekeeping();          // ← always executed, even on cold resume

        // MobileAds initialization is now done in SoccerApp.onCreate() on background thread
        // to prevent ANR crashes. No need to initialize again here.
        Log.d("TAG_Soccer", "onCreate: loadInterstitialAd");
        loadInterstitialAd();

    }

    /**
     * Ensure the activity theme provides a real content container. Some OEM-customized themes
     * replace the window background with a transparent color, which breaks AppCompat's
     * PhoneWindow layout generation and leads to "Window couldn't find content container view".
     * This method verifies the background and re-applies the app theme if necessary.
     */
    private void enforceSafeTheme() {
        try {
            TypedValue background = new TypedValue();
            boolean hasBackground = getTheme().resolveAttribute(android.R.attr.windowBackground, background, true);

            boolean isTransparentColor = background.type == TypedValue.TYPE_INT_COLOR_ARGB8
                    && Color.alpha(background.data) == 0;
            boolean missingBackground = !hasBackground || background.resourceId == 0;

            if (missingBackground || isTransparentColor) {
                Log.w(
                        "TAG_Soccer",
                        getClass().getSimpleName()
                                + ".enforceSafeTheme: Missing or transparent window background detected, applying AppTheme"
                );
                setTheme(R.style.AppTheme);
            }
        } catch (Exception e) {
            Log.w(
                    "TAG_Soccer",
                    getClass().getSimpleName()
                            + ".enforceSafeTheme: Failed to verify theme, applying AppTheme defensively",
                    e
            );
            setTheme(R.style.AppTheme);
        }
    }

    private void loadInterstitialAd() {
        adRetryHandler.removeCallbacks(adRetryRunnable);
        if (!((SoccerApp) getApplication()).canRequestAds()
                || BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
            Log.d("TAG_Soccer", "loadInterstitialAd: waiting for UMP and variant check");
            return;
        }

        if (isFinishing() || isDestroyed()) {
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".loadInterstitialAd: Activity finishing, skipping load"
            );
            return;
        }

        if (isAdLoading || mInterstitialAd != null) {
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".loadInterstitialAd: load already in progress"
            );
            return;
        }

        isAdLoading = true;

        AdRequest.Builder builder = new AdRequest.Builder();

        if (!ConsentUtils.isPersonalisedAllowed(this)) {
            Bundle extras = new Bundle();
            extras.putString("npa", "1");
            builder.addNetworkExtrasBundle(AdMobAdapter.class, extras);
        }

        AdRequest adRequest = builder.build();

        Log.d(
                "TAG_Soccer",
                getClass().getSimpleName() + ".loadInterstitialAd: AD_UNIT_ID=" + BuildConfig.AD_UNIT_ID
        );

        InterstitialAd.load(this, BuildConfig.AD_UNIT_ID, adRequest,
                new InterstitialAdLoadCallback() {
                    @Override
                    public void onAdLoaded(@NonNull InterstitialAd interstitialAd) {
                        Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onAdLoaded: Interstitial ad loaded"
                        );
                        mInterstitialAd = interstitialAd;
                        isAdLoading = false;
                        adRetryHandler.removeCallbacks(adRetryRunnable);
                    }

                    @Override
                    public void onAdFailedToLoad(@NonNull LoadAdError loadAdError) {
                        Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName()
                                    + ".onAdFailedToLoad: Interstitial ad failed to load: "
                                    + loadAdError.getMessage()
                                    + ", retrying in "
                                    + AD_RETRY_DELAY_MS
                                    + "ms"
                        );
                        mInterstitialAd = null;
                        isAdLoading = false;
                        adRetryHandler.removeCallbacks(adRetryRunnable);
                        adRetryHandler.postDelayed(adRetryRunnable, AD_RETRY_DELAY_MS);
                    }
                });
    }

    /**
     * Helper method to check if animations are disabled in preferences
     * @return true if animations are disabled, false otherwise
     */
    private boolean areAnimationsDisabled() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
        return !prefs.getBoolean("animations_enabled", true);
    }

    /**
     * Helper method to check if the running player animation should start
     * @return true if all conditions are met to start the animation, false otherwise
     */
    private boolean shouldStartRunningPlayerAnimation() {
        // Don't start if animation is already running
        if (isRunningPlayerAnimationStarted) {
            return false;
        }
        
        // Don't start if animations are disabled in settings
        if (areAnimationsDisabled()) {
            return false;
        }
        
        // Don't start if activity is finishing
        if (isFinishing()) {
            return false;
        }
        
        // Don't start if activity is destroyed (API 17+)
        return !isDestroyed();
    }

    private void setupRunningPlayerAnimation() {
        runningPlayerView = findViewById(R.id.menu_running_player);
        if (runningPlayerView == null) {
            Log.w(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".setupRunningPlayerAnimation: runningPlayerView is null"
            );
            return;
        }

        if (areAnimationsDisabled()) {
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".setupRunningPlayerAnimation: Animations disabled in settings"
            );
            runningPlayerView.setVisibility(View.GONE);
            return;
        }

        if (runningPlayerFrames != null && runningPlayerFrames.length > 0) {
            Bitmap[] currentRowFrames = getCurrentRunningPlayerRowFrames();
            if (currentRowFrames != null && currentRowFrames.length > 0) {
                runningPlayerFrameIndex = 0;
                runningPlayerView.setVisibility(View.VISIBLE);
                runningPlayerView.setImageBitmap(currentRowFrames[0]);
                configureRunningPlayerClickListener();
                return;
            }
        }

        if (runningPlayerLoading || runningPlayerLoadFailed || runningPlayerReleased) return;
        runningPlayerLoading = true;
        // One loader per Activity; use half-resolution frames for this small menu decoration.
        new Thread(() -> {
            Bitmap[][] result = null;
            try {
                result = MenuPlayerFrames.load(getResources(), () -> runningPlayerReleased);
            } catch (RuntimeException | OutOfMemoryError error) {
                Log.w("TAG_Soccer", "Menu animation unavailable; continuing without it", error);
            }
            final Bitmap[][] loadedFrames = result;
            runOnUiThread(() -> {
                runningPlayerLoading = false;
                if (runningPlayerReleased || isFinishing() || isDestroyed()) {
                    MenuPlayerFrames.recycle(loadedFrames);
                    return;
                }
                if (loadedFrames == null) {
                    runningPlayerLoadFailed = true;
                    runningPlayerView.setImageDrawable(null);
                    runningPlayerView.setVisibility(View.GONE);
                    return;
                }
                runningPlayerFrames = loadedFrames;
                runningPlayerRowIndex = 0;
                runningPlayerFrameIndex = 0;
                if (areAnimationsDisabled()) {
                    runningPlayerView.setVisibility(View.GONE);
                    return;
                }
                runningPlayerView.setVisibility(View.VISIBLE);
                runningPlayerView.setImageBitmap(loadedFrames[0][0]);
                configureRunningPlayerClickListener();
                if (getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
                        && shouldStartRunningPlayerAnimation()) startRunningPlayerAnimation();
            });
        }, "menu-player-loader").start();
    }

    private void startRunningPlayerAnimation() {
        if (areAnimationsDisabled()) {
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".startRunningPlayerAnimation: Animations disabled in settings"
            );
            if (runningPlayerView != null) {
                runningPlayerView.setVisibility(View.GONE);
            }
            return;
        }

        if (runningPlayerView == null || runningPlayerFrames == null
                || getCurrentRunningPlayerRowFrames() == null) {
            setupRunningPlayerAnimation();
            return; // Exit early, animation will start when frames are loaded
        }

        Bitmap[] currentRowFrames = getCurrentRunningPlayerRowFrames();
        if (runningPlayerView == null || currentRowFrames == null || currentRowFrames.length == 0) {
            if (runningPlayerView != null) {
                runningPlayerView.setVisibility(View.GONE);
            }
            return;
        }

        runningPlayerHandler.removeCallbacks(runningPlayerAnimator);
        isRunningPlayerAnimationStarted = true;
        runningPlayerFrameIndex = 0;
        runningPlayerRowIndex = Math.max(0, Math.min(runningPlayerRowIndex, runningPlayerFrames.length - 1));
        runningPlayerView.setVisibility(View.VISIBLE);
        runningPlayerView.setImageBitmap(currentRowFrames[0]);
        configureRunningPlayerClickListener();
        runningPlayerAnimator.run();
        
    }

    private void stopRunningPlayerAnimation() {
        isRunningPlayerAnimationStarted = false;
        runningPlayerHandler.removeCallbacks(runningPlayerAnimator);
    }

    private void releaseRunningPlayerResources() {
        runningPlayerReleased = true;
        stopRunningPlayerAnimation();
        if (runningPlayerView != null) {
            runningPlayerView.setOnClickListener(null);
            runningPlayerView.setClickable(false);
            runningPlayerView.setImageDrawable(null);
        }
        if (runningPlayerFrames != null) {
            for (Bitmap[] rowFrames : runningPlayerFrames) {
                recycleBitmapArray(rowFrames);
            }
        }
        runningPlayerFrames = null;
        runningPlayerView = null;
        runningPlayerFrameIndex = 0;
        runningPlayerRowIndex = 0;
    }

    private boolean hasAdsConsent() {
        // Also guard cached ads; a previously obtained UMP status is not an age decision.
        if (!GlobalAgePolicy.allowsOptionalCollection(this)) return false;
        ConsentInformation ci = UserMessagingPlatform.getConsentInformation(this);
        @ConsentInformation.ConsentStatus int status = ci.getConsentStatus();
        return status == ConsentInformation.ConsentStatus.OBTAINED
                || status == ConsentInformation.ConsentStatus.NOT_REQUIRED;
    }

    private void coverMenuWhileResolving() {
        menuInitializationPending = true;
        menuResumeWorkPending = true;
        showOverlayImmediately();
    }

    private void maybeRevealResolvedMenu() {
        if (loadingOverlay == null || !menuInitializationPending || menuResumeWorkPending
                || isBackendCheckInProgress || termsScreenOpen || nicknameScreenOpen) return;
        boolean profilePending = nicknameProfileTask != null && !nicknameProfileTask.isComplete()
                && java.util.Objects.equals(nicknameProfileUid,FirebaseAuth.getInstance().getUid());
        if (isBackendAvailable && (termsCheckInFlight || profilePending)) return;
        menuInitializationPending = false;
        overlayHandler.removeCallbacks(menuInitializationTimeout);
        updateUiForAuthState();
        if (actionOverlayPending) showOverlayImmediately();
        else scheduleOverlayHide();
        continueTournamentPromotion();
    }

    private void showLoadingOverlay() {
        actionOverlayPending = true;
        showOverlayImmediately();
    }

    private void showOverlayImmediately() {
        if (loadingOverlay == null) return;
        overlayHandler.removeCallbacks(hideOverlayRunnable);
        loadingOverlay.animate().cancel();
        loadingOverlayShownAtMs = SystemClock.elapsedRealtime();
        loadingOverlay.setBackgroundColor(getColor(menuInitializationPending ? R.color.colorWhite : R.color.colorDimOverlay));
        loadingOverlay.setAlpha(1f);
        loadingOverlay.setVisibility(View.VISIBLE);
        View content=findViewById(R.id.menu_content);
        if (content!=null) content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    private void hideLoadingOverlayWithMinimumDuration() {
        actionOverlayPending = false;
        if (!menuInitializationPending) scheduleOverlayHide();
    }

    private void scheduleOverlayHide() {
        if (loadingOverlay == null || menuInitializationPending || actionOverlayPending) return;
        long elapsed = SystemClock.elapsedRealtime() - loadingOverlayShownAtMs;
        long delay = Math.max(0L, MIN_LOADING_OVERLAY_DURATION_MS - elapsed);
        overlayHandler.removeCallbacks(hideOverlayRunnable);
        overlayHandler.postDelayed(hideOverlayRunnable, delay);
    }

    private void hideLoadingOverlayImmediate() {
        if (loadingOverlay == null || menuInitializationPending || actionOverlayPending) return;
        loadingOverlay.animate().cancel();
        loadingOverlay.setVisibility(View.GONE);
        loadingOverlay.setAlpha(1f);
        View content=findViewById(R.id.menu_content);
        if (content!=null) content.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    private void showRegistrationDialog() {
        showManagedDialog(new AlertDialog.Builder(this)
                .setMessage(R.string.register_dialog_message)
                .setPositiveButton(R.string.proceed, (dialog, which) -> startActivity(new Intent(this, UniversalLoginActivity.class)))
                .setNegativeButton(R.string.cancel, (dialog, which) -> {
                    // Show signup decline reason dialog to understand why
                    SignupDeclineReasonDialog.show(this, "registration_dismiss", analyticsManager, reason -> {
                        // User has provided feedback, no further action needed
                        Log.d("TAG_Soccer", "User declined registration, reason: " + reason);
                    });
                }), "registration");
    }

    public void showAdThenRun(Runnable action) {
        if (adFlowInProgress || pendingAdContinuation != null || isFinishing() || isDestroyed()) return;
        if (!((SoccerApp) getApplication()).isStartupConsentFinished()) {
            requestAdsConsentWhenReady();
            return;
        }
        showLoadingOverlay();
        Runnable guardedAction = () -> {
            try {
                action.run();
            } finally {
                adFlowInProgress = false;
                hideLoadingOverlayWithMinimumDuration();
            }
        };

        // Check consent before proceeding with ads logic
        if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
            checkAndShowUninstallGlobalPrompt();
            return;
        }
        adFlowInProgress = true;
        if (!hasAdsConsent()) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".showAdThenRun: No ads consent, running action directly");
            guardedAction.run();
            return;
        }

        SharedPreferences prefs =
                getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        
        // Determine if user is authorized to get appropriate frequency
        boolean isUserAuthorized = FirebaseAuth.getInstance().getCurrentUser() != null;
        
        // For unauthorized users, use FAILSAFE_AD_FREQUENCY (1) as default
        // For authorized users, use stored frequency or DEFAULT_AD_FREQUENCY (10)
        int defaultFreq = isUserAuthorized ? DEFAULT_AD_FREQUENCY : FAILSAFE_AD_FREQUENCY;
        final int[] resolvedFrequency = {prefs.getInt(PREF_AD_FREQUENCY, defaultFreq)};

        Log.d("TAG_Soccer", getClass().getSimpleName() + ".showAdThenRun: User authorized=" + isUserAuthorized + 
              ", default frequency=" + defaultFreq + ", stored frequency=" + resolvedFrequency[0]);

        if (isUserAuthorized) {
            // For authorized users, try to fetch frequency from Firebase
            FirebaseFirestore.getInstance()
                    .collection("settings")
                    .document("adsFreuency")
                    .get()
                    .addOnSuccessListener(doc -> {
                        Long freq = doc.getLong("value");
                        if (freq != null) {
                            int refreshedFrequency = Math.max(FAILSAFE_AD_FREQUENCY, freq.intValue());
                            resolvedFrequency[0] = refreshedFrequency;
                            prefs.edit().putInt(PREF_AD_FREQUENCY, refreshedFrequency).apply();
                            Log.d(
                                    "TAG_Soccer",
                                    getClass().getSimpleName() + ".showAdThenRun: refreshed ads frequency=" + refreshedFrequency
                            );
                        } else {
                            resolvedFrequency[0] = DEFAULT_AD_FREQUENCY;
                            prefs.edit().putInt(PREF_AD_FREQUENCY, DEFAULT_AD_FREQUENCY).apply();
                            Log.w(
                                    "TAG_Soccer",
                                    getClass().getSimpleName()
                                            + ".showAdThenRun: missing frequency value for authorized user, defaulting to "
                                            + DEFAULT_AD_FREQUENCY
                            );
                        }
                    })
                    .addOnFailureListener(e -> {
                        resolvedFrequency[0] = DEFAULT_AD_FREQUENCY;
                        prefs.edit().putInt(PREF_AD_FREQUENCY, DEFAULT_AD_FREQUENCY).apply();
                        Log.w(
                                "TAG_Soccer",
                                getClass().getSimpleName()
                                        + ".showAdThenRun: failed to refresh ads frequency for authorized user, defaulting to "
                                        + DEFAULT_AD_FREQUENCY,
                                e
                        );
                    })
                    .addOnCompleteListener(task -> processAdLogic(guardedAction, prefs, resolvedFrequency[0]));
        } else {
            // For unauthorized users, use FAILSAFE_AD_FREQUENCY directly
            resolvedFrequency[0] = FAILSAFE_AD_FREQUENCY;
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".showAdThenRun: unauthorized user, using failsafe frequency=" + FAILSAFE_AD_FREQUENCY);
            processAdLogic(guardedAction, prefs, resolvedFrequency[0]);
        }
    }

    private void processAdLogic(Runnable action, SharedPreferences prefs, int frequency) {
        if (isFinishing() || isDestroyed()) return;
        int counter = prefs.getInt(PREF_AD_COUNTER, 0) + 1;
        
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".processAdLogic: counter=" + counter + 
              ", frequency=" + frequency + ", should show ad=" + (counter >= frequency));
        
        if (counter < frequency) {
            prefs.edit().putInt(PREF_AD_COUNTER, counter).apply();
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".processAdLogic: counter below threshold, running action directly");
            action.run();
            return;
        }
        
        // Reset counter and try to show ad
        prefs.edit().putInt(PREF_AD_COUNTER, 0).apply();

        // Double-check consent before showing ad
        if (BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) {
            adFlowInProgress = false;
            hideLoadingOverlayWithMinimumDuration();
            checkAndShowUninstallGlobalPrompt();
            return;
        }
        if (!hasAdsConsent()) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".processAdLogic: Lost ads consent, running action directly");
            action.run();
            return;
        }

        Log.d(
                "TAG_Soccer",
                getClass().getSimpleName() + ".processAdLogic: Ad ready=" + (mInterstitialAd != null) + 
                ", consent=" + hasAdsConsent()
        );
        
        if (mInterstitialAd != null) {
            InterstitialAd ad = mInterstitialAd;
            // An interstitial is single-use; a resumed menu may already preload
            // the next one before the old ad's final callback arrives.
            mInterstitialAd = null;
            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                private boolean completed;

                private void continueOnce() {
                    if (completed) return;
                    completed = true;
                    if (isFinishing() || isDestroyed()) return;
                    pendingAdContinuation = action;
                    runPendingAdContinuation();
                    loadInterstitialAd();
                }

                @Override
                public void onAdDismissedFullScreenContent() {
                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onAdDismissedFullScreenContent"
                    );
                    continueOnce();
                }

                @Override
                public void onAdFailedToShowFullScreenContent(@NonNull AdError adError) {
                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onAdFailedToShowFullScreenContent: " + adError.getMessage()
                    );
                    continueOnce();
                }

                @Override
                public void onAdShowedFullScreenContent() {
                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".onAdShowedFullScreenContent: Ad displayed successfully"
                    );
                }
            });

            Log.d("TAG_Soccer", getClass().getSimpleName() + ".processAdLogic: Showing interstitial ad");
            ad.show(this);
        } else {
            Log.d(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".processAdLogic: No cached interstitial - running action now"
            );
            if (!isAdLoading) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".processAdLogic: Starting ad load");
                loadInterstitialAd();
            }
            action.run();
        }
    }

    protected boolean canContinueAfterAd() {
        return !isFinishing() && !isDestroyed() && hasWindowFocus()
                && getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED);
    }

    private void runPendingAdContinuation() {
        if (pendingAdContinuation == null || !canContinueAfterAd()) return;
        Runnable action = pendingAdContinuation;
        pendingAdContinuation = null;
        action.run();
    }
    /* helper: launch GameActivity then finish this MenuActivity */
    private void startGame(String matchPath, SharedPreferences prefs) {
        startActivity(new Intent(this, GameActivity.class).putExtra("matchPath", matchPath).putExtra("GameType", 3).putExtra("localNickname", prefs.getString("nickname", "Player")).setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    /*  🔻  old waiting-invite code moved unchanged into a helper  */
    private void continueWithInviteRestore() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d(
            "TAG_Soccer",
            getClass().getSimpleName() + ".continueWithInviteRestore: querying for live invites"
        );

        db.collection("invitations")
                .whereEqualTo("from", uid)
                .whereEqualTo("status", "pending")
                .orderBy("expireAt", com.google.firebase.firestore.Query.Direction.DESCENDING) // latest valid pending invite first
                .limit(1)
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".continueWithInviteRestore: no pending invites");
                        // After checking for outgoing invites, check for new incoming invites
                        checkForMissedInvitations();
                        return;
                    }

                    DocumentSnapshot doc = snap.getDocuments().get(0);
                    String inviteId = doc.getId();

                    com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                            .getHttpsCallable("getInvitationStatus")
                            .call(java.util.Collections.singletonMap("invitationId", inviteId))
                            .addOnCompleteListener(this, task -> {
                                if (isFinishing() || isDestroyed() || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
                                if (task.isSuccessful() && task.getResult().getData() instanceof java.util.Map<?, ?> data
                                        && "pending".equals(data.get("status")) && Boolean.TRUE.equals(data.get("isSender"))
                                        && data.get("expireAtMs") instanceof Number expiry && data.get("serverNowMs") instanceof Number now
                                        && expiry.longValue() > now.longValue()) {
                                    startActivity(new Intent(this, WaitingActivity.class)
                                            .putExtra("inviteId", inviteId)
                                            .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
                                    finish();
                                } else checkForMissedInvitations();
                            });
                })
                .addOnFailureListener(e -> {
                        Log.e(
                                "TAG_Soccer",
                                getClass().getSimpleName() + ".continueWithInviteRestore: failed to query invites",
                                e
                        );
                        // Even if outgoing invite query fails, check for incoming invites
                        checkForMissedInvitations();
                }
                );
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onRequestPermissionsResult: ✅ Notification permission granted");
            } else {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onRequestPermissionsResult: ❌ Notification permission denied");
            }
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST_CODE);
            }
        }
    }


    public void OpenGamePlayerVsPlayer(View view) {
        showAdThenRun(() -> {
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra("GameType", 1);
            startActivity(intent);
        });
    }

    public void OpenGamePlayerVsAndroid(View view) {
        showAdThenRun(() -> {
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra("GameType", 2);
            startActivity(intent);
        });
    }



    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
//---save whatever you need to persist—
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onSaveInstanceState: MenuActivity.onSaveInstanceState entered");
        super.onSaveInstanceState(outState);
    }

    public void OpenInviteFriend(View view) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showRegistrationDialog();
            return;
        }

        showAdThenRun(() -> startActivity(new Intent(MenuActivity.this, FriendsListActivity.class)));
    }

    public void OpenInvites(View view) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showRegistrationDialog();
            return;
        }

        showAdThenRun(() -> startActivity(new Intent(this, InvitationsActivity.class)));
    }

    public void OpenTournaments(View view) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showRegistrationDialog();
            return;
        }

        showAdThenRun(() -> startActivity(new Intent(this, TournamentsActivity.class)));
    }

    public void OpenRanking(View view) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showRegistrationDialog();
            return;
        }

        showAdThenRun(() -> startActivity(new Intent(this, RankingActivity.class)));
    }

    private void openTournamentPromotion(TournamentPromotion offer) {
        if (!AppFlavourDetector.isBangladeshFlavour(this) || tournamentPromotionOpening || tournamentPromotionLoginOpening) return;
        String uid=FirebaseAuth.getInstance().getUid();
        PendingTournamentPromotion.select(this,offer.id,uid,System.currentTimeMillis());
        analyticsManager.trackTournamentPromotionClick(offer.id);
        // This acquisition path deliberately has no interstitial or extra auth provider.
        if (uid==null) {
            tournamentPromotionLoginOpening=true;
            launchTournamentPromotionLogin();
        } else if (!isBackendAvailable) {
            Toast.makeText(this,R.string.server_unavailable_message,Toast.LENGTH_LONG).show();
        } else continueTournamentPromotion();
    }

    void onTournamentPromotionLoginReturned() {
        tournamentPromotionLoginOpening=false;
        if (FirebaseAuth.getInstance().getUid()==null) PendingTournamentPromotion.clear(this);
    }

    protected void launchTournamentPromotionLogin() {
        tournamentPromoLoginLauncher.launch(PendingTournamentPromotion.loginIntent(this));
    }

    private void continueTournamentPromotion() {
        if (tournamentPromotionOpening
                || !canContinueAfterAd() || menuInitializationPending || menuResumeWorkPending
                || isBackendCheckInProgress || !isBackendAvailable || termsCheckInFlight
                || termsScreenOpen || nicknameScreenOpen || adFlowInProgress || pendingAdContinuation!=null) return;
        String uid=FirebaseAuth.getInstance().getUid();
        if (!AppFlavourDetector.isBangladeshFlavour(this)
                && !PendingTournamentPromotion.isFirstWinSelection(this,uid,System.currentTimeMillis())) return;
        if (uid==null && !tournamentPromotionLoginOpening
                && PendingTournamentPromotion.isFirstWinSelection(this,null,System.currentTimeMillis())) {
            tournamentPromotionLoginOpening=true;
            launchTournamentPromotionLogin();
            return;
        }
        if (uid==null || !uid.equals(confirmedTermsUid) || !uid.equals(nicknameProfileUid)
                || nicknameProfileTask==null || !nicknameProfileTask.isSuccessful()) return;
        DocumentSnapshot profile=nicknameProfileTask.getResult();
        String nickname=profile==null ? null : profile.getString("nickname");
        if (nickname==null || nickname.isBlank()) return;
        String id=PendingTournamentPromotion.forUser(this,uid,System.currentTimeMillis());
        if (id==null) return;
        tournamentPromotionOpening=true;
        int generation=menuCheckGeneration;
        FirebaseFirestore.getInstance().collection("tournaments").document(id).get(Source.SERVER)
                .addOnCompleteListener(task -> {
                    tournamentPromotionOpening=false;
                    if (generation!=menuCheckGeneration || !uid.equals(FirebaseAuth.getInstance().getUid())
                            || !canContinueAfterAd()) {
                        getWindow().getDecorView().post(this::continueTournamentPromotion);
                        return;
                    }
                    if (!task.isSuccessful()) {
                        Toast.makeText(this,R.string.server_unavailable_message,Toast.LENGTH_LONG).show();
                        return;
                    }
                    DocumentSnapshot tournament=task.getResult();
                    if (!TournamentPromotion.isOpenForCurrentFlavour(tournament,System.currentTimeMillis())) {
                        PendingTournamentPromotion.clear(this);
                        if (tournamentPromotionCard!=null) tournamentPromotionCard.start();
                        Toast.makeText(this,R.string.registration_closed,Toast.LENGTH_LONG).show();
                        return;
                    }
                    tournamentPromotionOpening=true;
                    tournament.getReference().collection("participants").document(uid).get(Source.SERVER)
                            .addOnCompleteListener(participant -> {
                                tournamentPromotionOpening=false;
                                if (generation!=menuCheckGeneration || !uid.equals(FirebaseAuth.getInstance().getUid())
                                        || !canContinueAfterAd()) {
                                    getWindow().getDecorView().post(this::continueTournamentPromotion);
                                    return;
                                }
                                if (!participant.isSuccessful()) {
                                    Toast.makeText(this,R.string.server_unavailable_message,Toast.LENGTH_LONG).show();
                                    return;
                                }
                                boolean joined=participant.getResult().exists();
                                Intent destination=new Intent(this,joined ? TournamentLobbyActivity.class : RegulationActivity.class)
                                        .putExtra("tournamentId",id);
                                if (!joined) destination.putExtra("regulationId",tournament.getString("regulation"));
                                checkTerms(uid,() -> {
                                    PendingTournamentPromotion.clear(this);
                                    if (!joined) analyticsManager.trackTournamentJoinStart(id,true);
                                    MenuActivity.super.startActivity(destination);
                                });
                            });
                });
    }

    public void OpenMyPrizes(View view) {
        if (!AppFlavourDetector.supportsPrizeFeatures(this)) return;
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            showRegistrationDialog();
            return;
        }
        showAdThenRun(() -> startActivity(new Intent(this, MyPrizesActivity.class)));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.tournaments_menu, menu);
        this.optionsMenu = menu;
        // Store reference to account item for later updates
        accountMenuItem = menu.findItem(R.id.action_account);
        if (accountMenuItem != null) {
            Drawable icon = accountMenuItem.getIcon();
            if (!isBackendAvailable && icon != null) {
                icon.setAlpha(130); // visually dim when offline
            }
        }
        // Hide offline indicator by default or based on current state
        MenuItem offlineItem = menu.findItem(R.id.action_offline);
        if (offlineItem != null) {
            offlineItem.setVisible(!isBackendAvailable);
        }
        attachHelpCentre(menu.findItem(R.id.action_help_centre));
        checkAndUpdateBlockedInviteWarning(); // Check blocked invite status
        return true;
    }

    private void attachHelpCentre(MenuItem item) {
        if (item == null || item.getActionView() == null) return;
        if (supportInbox != null) supportInbox.stop();
        View action = item.getActionView();
        TextView badge = action.findViewById(R.id.help_unread_badge);
        action.setOnClickListener(view -> {
            if (FirebaseAuth.getInstance().getCurrentUser() != null)
                startActivity(new Intent(this, HelpCentreActivity.class));
        });
        supportInbox = new SupportInboxController(FirebaseAuth.getInstance(), SupportGateway.firebase(),
                () -> isBackendAvailable && !isBackendCheckInProgress && SupportScreenActivity.deviceOnline(this),
                new SupportInboxController.Listener() {
                    @Override public void show(boolean signedIn, long unread, boolean online) {
                        item.setVisible(signedIn);
                        action.setAlpha(online ? 1f : 0.5f);
                        java.text.NumberFormat numbers = java.text.NumberFormat.getIntegerInstance(
                                getResources().getConfiguration().getLocales().get(0));
                        badge.setText(unread > 99 ? numbers.format(99) + "+" : numbers.format(unread));
                        badge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
                        action.setContentDescription(unread > 0
                                ? getString(R.string.notification_support_unread_conversations, unread) : getString(R.string.help_centre));
                    }
                    @Override public void accountChanged(String previousUid) { SupportDraft.clearOwner(MenuActivity.this, previousUid); }
                });
        item.setVisible(FirebaseAuth.getInstance().getCurrentUser() != null);
        if (supportMenuStarted) supportInbox.start();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_account) {
            if (!isBackendAvailable) {
                Toast.makeText(this, R.string.server_unavailable_message, Toast.LENGTH_LONG).show();
                return true;
            }
            if (FirebaseAuth.getInstance().getCurrentUser() == null) {
                startActivity(new Intent(this, UniversalLoginActivity.class));
            } else {
                startActivity(new Intent(this, AccountActivity.class));
            }
            return true;
        } else if (id == R.id.action_settings) {
            startActivity(new Intent(this, SettingsActivity.class));
            return true;
        } else if (id == R.id.action_invite_blocked_warning) {
            // Show toast explaining the warning
            Toast.makeText(this, R.string.invites_blocked_notification, Toast.LENGTH_LONG).show();
            return true;
        } else if (id == R.id.action_offline) {
            // Clicking the offline icon shows the same toast as when the check fails
            Toast.makeText(this, R.string.server_unavailable_message, Toast.LENGTH_LONG).show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        if (supportInbox != null) supportInbox.stop();
        if (tournamentPromotionCard!=null) tournamentPromotionCard.stop();
        pendingAdContinuation = null;
        adFlowInProgress = false;
        recordWindowLifecycle("destroying");
        adRetryHandler.removeCallbacks(adRetryRunnable);
        overlayHandler.removeCallbacks(hideOverlayRunnable);
        overlayHandler.removeCallbacks(menuInitializationTimeout);
        dismissManagedDialogs();
        releaseRunningPlayerResources();
        super.onDestroy();
    }

    /** Use the same offline UI for service-check failures and unavailable profile reads. */
    protected void showBackendUnavailable() {
        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        TextView label = findViewById(R.id.nicknameLabel);
        if (label != null && prefs.getString("nickname", "").trim().isEmpty()) {
            label.setText(R.string.server_unavailable);
        }
        isBackendAvailable = false;
        ((SoccerApp) getApplication()).setBackendAvailable(false);
        updateUiForAuthState();
        if (optionsMenu != null) {
            MenuItem offlineItem = optionsMenu.findItem(R.id.action_offline);
            if (offlineItem != null) {
                offlineItem.setVisible(true);
            }
            if (accountMenuItem != null && accountMenuItem.getIcon() != null) {
                accountMenuItem.getIcon().setAlpha(130);
            }
        }
        // Show toast notification once when the backend becomes unavailable
        if (!backendUnavailableToastShown) {
            Toast.makeText(MenuActivity.this,
                    R.string.server_unavailable_message,
                    Toast.LENGTH_LONG).show();
            backendUnavailableToastShown = true;
        }
        maybeRevealResolvedMenu();
    }

    /** Check backend availability before continuing authentication and UI setup. */
    private void checkBackendAvailabilityAndContinue() {
        coverMenuWhileResolving();
        overlayHandler.removeCallbacks(menuInitializationTimeout);
        overlayHandler.postDelayed(menuInitializationTimeout,MENU_INITIALIZATION_TIMEOUT_MS);
        if (isBackendCheckInProgress) return;
        final int generation=++menuCheckGeneration;
        confirmedTermsUid=null;
        termsCheckInFlight = false;
        // Keep the selected destination while restarting a stale Terms read.
        // In particular, an interstitial's dismissal and menu resume can race.
        isBackendCheckInProgress = true;
        if (serviceChecker == null) {
            isBackendAvailable = true;
            try { continueOnResumeAfterBackendCheck(); }
            finally { finishBackendUiCheck(generation); }
            return;
        }
        try {
            serviceChecker.checkServiceAvailability(new BackendServiceChecker.ServiceCheckCallback() {
                @Override public void onServiceAvailable() {
                    runOnUiThread(() -> {
                        if (generation != menuCheckGeneration || isFinishing() || isDestroyed()) return;
                        try {
                            isBackendAvailable = true;
                            backendUnavailableToastShown = false;
                            ((SoccerApp)getApplication()).setBackendAvailable(true);
                            if (optionsMenu != null) {
                                MenuItem offlineItem=optionsMenu.findItem(R.id.action_offline);
                                if (offlineItem!=null) offlineItem.setVisible(false);
                                if (accountMenuItem!=null && accountMenuItem.getIcon()!=null)
                                    accountMenuItem.getIcon().setAlpha(255);
                            }
                            // Resolve profile and Terms before revealing the final button state.
                            continueOnResumeAfterBackendCheck();
                        } finally { finishBackendUiCheck(generation); }
                    });
                }
                @Override public void onServiceUnavailable(String reason) {
                    runOnUiThread(() -> {
                        if (generation != menuCheckGeneration || isFinishing() || isDestroyed()) return;
                        try {
                            showBackendUnavailable();
                            continueOnResumeAfterBackendCheck();
                        } finally { finishBackendUiCheck(generation); }
                    });
                }
            });
        } catch (Exception error) {
            Log.w("TAG_Soccer","Menu service check could not start",error);
            try {
                showBackendUnavailable();
                continueOnResumeAfterBackendCheck();
            } finally { finishBackendUiCheck(generation); }
        }
    }

    private void finishBackendUiCheck(int generation) {
        if (generation != menuCheckGeneration) return;
        isBackendCheckInProgress = false;
        if (supportInbox != null) supportInbox.refresh(false);
        maybeRevealResolvedMenu();
    }
    private void registerNetworkCallback() {
        if (networkCallbackRegistered) {
            return;
        }

        if (connectivityManager == null) {
            connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        }

        if (connectivityManager == null) {
            Log.w(
                "TAG_Soccer",
                getClass().getSimpleName() + ".registerNetworkCallback: ConnectivityManager not available"
            );
            return;
        }

        if (networkCallback == null) {
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    runOnUiThread(() -> requestAdsConsentWhenReady());
                    if (!isBackendAvailable) {
                        Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".registerNetworkCallback: Network available - rechecking backend"
                        );
                        runOnUiThread(() -> checkBackendAvailabilityAndContinue());
                    }
                }

                @Override
                public void onCapabilitiesChanged(@NonNull Network network,
                                                  @NonNull NetworkCapabilities capabilities) {
                    runOnUiThread(() -> requestAdsConsentWhenReady());
                }

                @Override
                public void onLost(@NonNull Network network) {
                    if (!isNetworkStillAvailable()) {
                        Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName() + ".registerNetworkCallback: Network lost"
                        );
                    }
                }
            };
        }

        try {
            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            connectivityManager.registerNetworkCallback(request, networkCallback);
            networkCallbackRegistered = true;
        } catch (Exception e) {
            Log.w(
                "TAG_Soccer",
                getClass().getSimpleName() + ".registerNetworkCallback: Failed to register network callback",
                e
            );
        }
    }

    private void unregisterNetworkCallback() {
        if (!networkCallbackRegistered || connectivityManager == null || networkCallback == null) {
            return;
        }

        try {
            connectivityManager.unregisterNetworkCallback(networkCallback);
        } catch (Exception e) {
            Log.w(
                "TAG_Soccer",
                getClass().getSimpleName() + ".unregisterNetworkCallback: Failed to unregister network callback",
                e
            );
        } finally {
            networkCallbackRegistered = false;
        }
    }

    private boolean isNetworkStillAvailable() {
        if (connectivityManager == null) {
            return false;
        }

        Network activeNetwork = connectivityManager.getActiveNetwork();
        if (activeNetwork == null) {
            return false;
        }

        NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /**
     * Check if the current user has blocked invites and show/hide warning icon accordingly
     */
    private void checkAndUpdateBlockedInviteWarning() {
        if (optionsMenu == null) return; // Menu not created yet
        
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            // No user logged in, hide warning
            MenuItem warningItem = optionsMenu.findItem(R.id.action_invite_blocked_warning);
            if (warningItem != null) {
                warningItem.setVisible(false);
            }
            return;
        }
        
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .get()
            .addOnSuccessListener(doc -> {
                boolean showWarning = false;
                if (doc.exists()) {
                    Boolean blockInvites = doc.getBoolean("blockInviteFriend");
                    showWarning = blockInvites != null && blockInvites;
                }
                
                MenuItem warningItem = optionsMenu.findItem(R.id.action_invite_blocked_warning);
                if (warningItem != null) {
                    warningItem.setVisible(showWarning);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".checkAndUpdateBlockedInviteWarning: Failed to check blocked invite status",
                    e
                );
                // Hide warning on error
                MenuItem warningItem = optionsMenu.findItem(R.id.action_invite_blocked_warning);
                if (warningItem != null) {
                    warningItem.setVisible(false);
                }
            });
    }

    /**
     * Handles failures during setContentView() by attempting recovery strategies
     * for AppCompat theme and layout initialization issues.
     */
    private void handleContentViewFailure() {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleContentViewFailure: Attempting recovery from setContentView failure");
        
        // Strategy 1: Try to reinitialize with a simple fallback layout
        try {
            // Create a minimal layout programmatically to avoid XML layout issues
            android.widget.LinearLayout fallbackLayout = new android.widget.LinearLayout(this);
            fallbackLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
            fallbackLayout.setGravity(android.view.Gravity.CENTER);
            
            android.widget.TextView errorText = new android.widget.TextView(this);
            errorText.setText(getString(R.string.layout_initialization_error));
            errorText.setTextSize(16);
            errorText.setPadding(32, 32, 32, 32);
            errorText.setGravity(android.view.Gravity.CENTER);
            
            android.widget.Button retryButton = new android.widget.Button(this);
            retryButton.setText(getString(R.string.retry));
            retryButton.setOnClickListener(v -> {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleContentViewFailure: User requested retry");
                recreate(); // Restart the activity
            });
            
            fallbackLayout.addView(errorText);
            fallbackLayout.addView(retryButton);
            
            setContentView(fallbackLayout);
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleContentViewFailure: Successfully set fallback layout");
            
        } catch (Exception fallbackException) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".handleContentViewFailure: Fallback layout also failed", fallbackException);
            // Re-throw to trigger the outer exception handler
            throw new RuntimeException("Failed to recover from setContentView failure", fallbackException);
        }
    }

    /**
     * Check if user received any invitations while they were offline
     * and show a notification dialog if appropriate
     */
    private void checkForMissedInvitations() {
        // Skip check if backend is unavailable
        if (!isBackendAvailable) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: Skipping - backend unavailable");
            updateLastActiveTimestamp();
            return;
        }

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: Skipping - user not logged in");
            return;
        }

        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        long lastActiveTimestamp = prefs.getLong(PREF_LAST_ACTIVE_TIMESTAMP, 0L);
        final long lastInvitesSeenTimestamp = prefs.getLong(PREF_LAST_INVITES_SEEN_TIMESTAMP, 0L);
        
        // Update timestamp for next check
        updateLastActiveTimestamp();

        // Skip on first run (no previous timestamp)
        if (lastActiveTimestamp == 0L) {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: First run, skipping notification");
            return;
        }

        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: Checking for invites since " + lastActiveTimestamp);

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        long nowMs = System.currentTimeMillis();

        // Query for invitations and filter client-side to avoid requiring composite Firestore indexes
        db.collection("invitations")
                .whereEqualTo("to", uid)
                .whereIn("status", Arrays.asList("pending", "cancelled", "expired"))
                .get()
                .addOnSuccessListener(snap -> {
                    if (snap.isEmpty()) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: No invites for user");
                        return;
                    }

                    DocumentSnapshot recentInvite = null;
                    long mostRecentCreatedAt = Long.MIN_VALUE;
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        com.google.firebase.Timestamp createdAtTs = doc.getTimestamp("createdAt");
                        if (createdAtTs == null) {
                            continue;
                        }

                        long createdAtMs = createdAtTs.toDate().getTime();
                        if (createdAtMs <= lastActiveTimestamp) {
                            continue;
                        }

                        String status = doc.getString("status");
                        if (status == null) {
                            continue;
                        }

                        boolean shouldNotify = false;
                        if ("pending".equals(status)) {
                            com.google.firebase.Timestamp expireAtTs = doc.getTimestamp("expireAt");
                            // Still notify so user knows invite was missed
                            if (expireAtTs != null && expireAtTs.toDate().getTime() <= nowMs) {
                                Log.d(
                                        "TAG_Soccer",
                                        getClass().getSimpleName()
                                                + ".checkForMissedInvitations: Pending invite expired before notification could be shown"
                                );
                            }
                            shouldNotify = true;
                        } else if ("cancelled".equals(status) || "expired".equals(status)) {
                            shouldNotify = true;
                        }

                        if (shouldNotify && createdAtMs > mostRecentCreatedAt) {
                            mostRecentCreatedAt = createdAtMs;
                            recentInvite = doc;
                        }
                    }

                    if (recentInvite == null) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".checkForMissedInvitations: No new invites after filtering");
                        return;
                    }

                    if (mostRecentCreatedAt <= lastInvitesSeenTimestamp) {
                        Log.d(
                                "TAG_Soccer",
                                getClass().getSimpleName()
                                        + ".checkForMissedInvitations: Latest invite already viewed in InvitationsActivity; skipping dialog"
                        );
                        return;
                    }

                    // Check if invite is still valid (not expired)
                    String status = recentInvite.getString("status");
                    com.google.firebase.Timestamp expireAtTs = recentInvite.getTimestamp("expireAt");
                    boolean inviteActive = expireAtTs != null && expireAtTs.toDate().getTime() > nowMs;

                    if ("pending".equals(status) && !inviteActive) {
                        Log.d(
                                "TAG_Soccer",
                                getClass().getSimpleName() + ".checkForMissedInvitations: Invite found but already expired"
                        );
                    }

                    Log.d(
                            "TAG_Soccer",
                            getClass().getSimpleName()
                                    + ".checkForMissedInvitations: Found missed invite (status="
                                    + status
                                    + "), showing dialog"
                    );
                    showMissedInviteDialog();
                })
                .addOnFailureListener(e ->
                        Log.e(
                                "TAG_Soccer",
                                getClass().getSimpleName() + ".checkForMissedInvitations: Failed to query invites",
                                e
                        )
                );
    }

    /**
     * Show dialog informing user about missed invitation
     */
    private void showMissedInviteDialog() {
        // Check if activity is still valid before showing dialog
        if (isFinishing() || isDestroyed()) {
            Log.w(
                    "TAG_Soccer",
                    getClass().getSimpleName() + ".showMissedInviteDialog: Activity finishing or destroyed, skipping dialog"
            );
            return;
        }

        showManagedDialog(new AlertDialog.Builder(this)
                .setTitle(R.string.missed_invite_title)
                .setMessage(R.string.missed_invite_message)
                .setPositiveButton(R.string.see_invites, (dialog, which) -> startActivity(new Intent(this, InvitationsActivity.class)))
                .setNegativeButton(R.string.close, null), "missed_invite");
    }

    /**
     * Update the last active timestamp in SharedPreferences
     */
    private void updateLastActiveTimestamp() {
        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        prefs.edit().putLong(PREF_LAST_ACTIVE_TIMESTAMP, System.currentTimeMillis()).apply();
    }

    /**
     * Check if the uninstall-global-app prompt should be shown and display it if applicable.
     * Both flavors block use while the other variant is installed.
     * The Close action leaves the app; both messages require removing Global.
     */
    private void checkAndShowUninstallGlobalPrompt() {
        if (!((SoccerApp) getApplication()).isStartupConsentFinished()) {
            requestAdsConsentWhenReady();
            return;
        }
        Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: entered with state {isFinishing="
                + isFinishing()
                + ", isDestroyed="
                + isDestroyed()
                + ", globalUninstallPending="
                + globalUninstallPending
                + ", globalUninstallDialogOpen="
                + globalUninstallDialogOpen
                + ", awaitingGlobalUninstallResult="
                + awaitingGlobalUninstallResult
                + "}");
        if (isFinishing() || isDestroyed()) {
            Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: returning early because activity is finishing/destroyed");
            return;
        }
        if (awaitingGlobalUninstallResult) {
            Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: uninstall flow is in progress; waiting for result callback");
            return;
        }
        if (globalUninstallDialogOpen) {
            // The system uninstall dialog was launched via the bridge and is still open
            // (or the bridge just returned focus before the system dialog appeared).
            // Do not show our own dialog on top; onWindowFocusChanged will trigger a
            // recheck once the system dialog is actually dismissed.
            Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: system uninstall dialog still open; skipping prompt");
            return;
        }
        if (globalUninstallPending) {
            // Reset the flag. The system uninstall dialog causes an immediate onPause/onResume
            // cycle on this activity before the user has interacted with it. Return early here
            // so the prompt does not reappear during that transient resume.
            // onWindowFocusChanged(true) will fire once the system dialog actually closes
            // and will call this method again to re-check the global-app state.
            globalUninstallPending = false;
            Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: consumed globalUninstallPending=true and skipped prompt on this pass");
            return;
        }
        // Guard against showing a second dialog while one is already on screen
        // (e.g. a rapid second call from the backend-check callback racing with
        // the onWindowFocusChanged-triggered call).
        if (globalUninstallDialog != null && globalUninstallDialog.isShowing()) {
            Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: dialog already showing, skipping duplicate");
            return;
        }
        boolean shouldShow = BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this);
        Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: helper decision shouldShow=" + shouldShow);
        if (!shouldShow) {
            return;
        }
        Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: showing uninstall-required dialog");
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(BangladeshMigrationHelper.uninstallTitle(this))
                .setMessage(BangladeshMigrationHelper.uninstallMessage(this))
                .setPositiveButton(R.string.uninstall_global_uninstall, (d, which) -> {
                    Log.d("TAG_Soccer", "MenuActivity.checkAndShowUninstallGlobalPrompt: close clicked -> finishing task");
                    ((SoccerApp) getApplication()).getAnalyticsManager().trackAppVariantConflictClosed();
                    finishAffinity();
                })
                .setCancelable(false)
                .create();
        globalUninstallDialog = dialog;
        if (showManagedDialog(dialog, "uninstall_global") != null) {
            ((SoccerApp) getApplication()).getAnalyticsManager().trackAppVariantConflictShown();
        }
    }

    private boolean canPresentWindow() {
        return !isFinishing()
                && !isDestroyed()
                && getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                && getWindow() != null
                && getWindow().getDecorView() != null
                && getWindow().getDecorView().isAttachedToWindow();
    }

    private AlertDialog showManagedDialog(AlertDialog.Builder builder, String name) {
        if (!canPresentWindow()) {
            Log.d("TAG_Soccer", "MenuActivity.showManagedDialog: skipping " + name + " because activity is not resumed");
            return null;
        }
        return showManagedDialog(builder.create(), name);
    }

    private AlertDialog showManagedDialog(AlertDialog dialog, String name) {
        if (!canPresentWindow()) {
            Log.d("TAG_Soccer", "MenuActivity.showManagedDialog: skipping " + name + " because activity is not resumed");
            return null;
        }
        managedDialogs.add(dialog);
        dialog.setOnDismissListener(ignored -> {
            managedDialogs.remove(dialog);
            FirebaseCrashlytics.getInstance().setCustomKey("menu_active_dialog", "none");
        });
        FirebaseCrashlytics.getInstance().setCustomKey("menu_active_dialog", name);
        dialog.show();
        return dialog;
    }

    private void dismissManagedDialogs() {
        for (AlertDialog dialog : new ArrayList<>(managedDialogs)) {
            try {
                if (dialog.isShowing()) {
                    dialog.dismiss();
                }
            } catch (IllegalArgumentException exception) {
                Log.w("TAG_Soccer", "MenuActivity.dismissManagedDialogs: dialog window already detached", exception);
            }
        }
        managedDialogs.clear();
        globalUninstallDialog = null;
        FirebaseCrashlytics.getInstance().setCustomKey("menu_active_dialog", "none");
    }

    private void recordWindowLifecycle(String state) {
        FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
        crashlytics.setCustomKey("menu_lifecycle", state);
        crashlytics.setCustomKey("menu_window_attached",
                getWindow() != null
                        && getWindow().getDecorView() != null
                        && getWindow().getDecorView().isAttachedToWindow());
    }

}
