package piotr_gorczynski.soccer2;

import static android.widget.Toast.LENGTH_SHORT;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import android.os.CountDownTimer;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class GameActivity extends BaseActivity {


    private ArrayList<MoveTo> Moves= new ArrayList<>();
    AlertDialog dialogWinner;
    int Winner=-1;
    int GameType=-1;
    GameView gameView;
    double androidLevel = 0;
    private View loadingOverlay;
    private TextView loadingMessageView;

    //Real-time Move Sync
    private String matchPath;
    private CollectionReference movesRef;

    private DocumentReference matchRef;

    private int localPlayerIndex;  // 0 or 1
    private FirebaseFirestore db;

    private String player0Name, player1Name;
    private com.google.firebase.firestore.ListenerRegistration remoteProfileListener;

    private String player0Uid, player1Uid;

    private boolean alertShown = false;

    private ListenerRegistration movesListener, clockListener;

    private boolean clockStartAttempted = false;

    private CountDownTimer turnTimer;

    private long remainingTime0, remainingTime1,previousRemainingTime0=-1, previousRemainingTime1=-1;
    private Long turnStartTime, previousTurnSTartTime= (long) -1;
    //private long turnStartTimeMs;

    Timestamp turnStartTimeTs;

    private volatile boolean gameEnded = false;
    
    private AnalyticsManager analyticsManager;
    private FirstWinTournamentPrompt firstWinTournamentPrompt;
    private GameplayMilestones gameplayMilestones;

    /**
     * Return millis still left right now, given the seconds stored in
     * Firestore and the turnStartTime (ms since epoch) that came with it.
     */
    private long computeTimeLeft(long storedSeconds, @Nullable Long turnStartMs) {
        if (turnStartMs == null) return storedSeconds * 1000L;        // no clock yet
        long elapsed = System.currentTimeMillis() - turnStartMs;
        return Math.max(storedSeconds * 1000L - elapsed, 0L);
    }

    /**
     * Return the clock value (in whole seconds) that should be shown *now*
     * for the player whose turn is currently active.
     */
    private long computeTimeLeftSecs(long storedSecs, @Nullable Long turnStartMs) {
        if (turnStartMs == null) return storedSecs;          // clock not started
        long elapsed = (System.currentTimeMillis() - turnStartMs) / 1000;  // s
        return Math.max(storedSecs - elapsed, 0);
    }

    private void attachGameViewWithOverlay(GameView view) {
        FrameLayout.LayoutParams matchParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        );

        FrameLayout gameRootContainer = new FrameLayout(this);
        gameRootContainer.setLayoutParams(matchParams);
        gameRootContainer.addView(view, matchParams);

        LayoutInflater inflater = LayoutInflater.from(this);
        loadingOverlay = inflater.inflate(R.layout.view_game_loading_overlay, gameRootContainer, false);
        if (loadingOverlay != null) {
            loadingMessageView = loadingOverlay.findViewById(R.id.game_loading_message);
            gameRootContainer.addView(loadingOverlay);
        }

        setContentView(gameRootContainer);
        updateLoadingOverlayVisibility();
    }

    private void updateLoadingOverlayVisibility() {
        if (loadingOverlay == null) {
            return;
        }

        boolean spritesReady = gameView != null
                && gameView.getField() != null
                && gameView.getField().areSpritesLoaded();

        loadingOverlay.setVisibility(spritesReady ? View.GONE : View.VISIBLE);

        if (!spritesReady && loadingMessageView != null) {
            loadingMessageView.setText(R.string.game_loading_message);
        }
    }

    private void hideLoadingOverlay() {
        if (loadingOverlay != null) {
            loadingOverlay.setVisibility(View.GONE);
        }
    }

    public void onFieldSpritesLoaded() {
        runOnUiThread(this::hideLoadingOverlay);
    }

    @Nullable
    @SuppressLint("RedundantSuppression")
    @SuppressWarnings("deprecation")
    private ArrayList<MoveTo> restoreMoves(Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return null;
        }

        savedInstanceState.setClassLoader(MoveTo.class.getClassLoader());

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return savedInstanceState.getParcelableArrayList("Moves", MoveTo.class);
            }

            return savedInstanceState.getParcelableArrayList("Moves");
        } catch (RuntimeException e) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".restoreMoves: Failed to restore saved moves", e);
            return null;
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);

        // Don’t even replace the intent if it’s identical
        String newPath = intent != null ? intent.getStringExtra("matchPath") : null;
        String currentPath = getIntent() != null ? getIntent().getStringExtra("matchPath") : null;

        // Handle different scenarios appropriately
        if (Objects.equals(newPath, currentPath)) {
            // Paths are identical (including both null) - safe to skip
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onNewIntent"
                    + ": identical matchPath, skipping");
            return;
        }

        // For online games (GameType 3), we need to be more careful about changing matchPath
        int gameType = getIntent() != null ? getIntent().getIntExtra("GameType", -1) : -1;
        
        if (gameType == 3) {
            // Online multiplayer game - validate the change
            if (currentPath != null && newPath != null) {
                // This could be problematic - different active matches
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onNewIntent"
                        + ": Warning - Different matchPath for online game: " + currentPath + " -> " + newPath);
                // For now, allow it but log as warning instead of crashing
            }
        }

        // Update to new intent (this is the expected behavior for singleTop launch mode)
        setIntent(intent);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onNewIntent"
                + ": Intent updated successfully");
    }

    @SuppressLint("ApplySharedPref")
    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        if (redirectInstalledVariantConflict()) return;
        
        // Get analytics manager from SoccerApp
        analyticsManager = ((SoccerApp) getApplicationContext()).getAnalyticsManager();
        gameplayMilestones = new GameplayMilestones(
                getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE), analyticsManager);
        if (AnalyticsManager.isBangladesh() || (getIntent()!=null
                && (getIntent().getIntExtra("GameType",-1)==1 || getIntent().getIntExtra("GameType",-1)==2))) {
            firstWinTournamentPrompt=FirstWinTournamentPrompt.create(this,analyticsManager,
                    () -> getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
                            && gameEnded && dialogWinner!=null,
                    () -> { hideLoadingOverlay(); if(dialogWinner!=null) dialogWinner.dismiss(); },
                    offer -> {
                        PendingTournamentPromotion.select(this,offer.id,FirebaseAuth.getInstance().getUid(),
                                System.currentTimeMillis(),"first_win");
                        startActivity(new Intent(this,MenuActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
                        finish();
                    }, this::finish);
        }
        
        // Early validation: ensure we have a valid Intent
        if (getIntent() == null) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: No Intent provided");
            Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_launch_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        
        // Track first game metrics (time to first game and first game completion)
        trackFirstGameMetrics();
        
        // Set up GameActivity-specific crash handling to capture game state
        Thread.UncaughtExceptionHandler originalHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                // Log game-specific state before delegating to global handler
                Log.e("TAG_Soccer", "🎮 GAME ACTIVITY CRASH DETECTED 🎮");
                String gameState = captureGameStateForDebugging();
                Log.e("TAG_Soccer", "GameActivity crash context: " + gameState);
                System.err.println("GAME ACTIVITY CRASH CONTEXT:");
                System.err.println(gameState);
            } catch (Exception e) {
                Log.e("TAG_Soccer", "Failed to capture game state during crash", e);
            }
            
            // Delegate to the original handler (which should be our enhanced ExceptionHandler)
            if (originalHandler != null) {
                originalHandler.uncaughtException(thread, throwable);
            }
        });
        
        //this.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        ArrayList<MoveTo> restoredMoves = restoreMoves(savedInstanceState);
        if (restoredMoves != null) {
            Winner       = savedInstanceState.getInt("Winner", -1);
            Moves = restoredMoves;
        }
        else {
            // Ensure Moves is properly initialized
            if (Moves == null) {
                Moves = new ArrayList<>();
            }
            // Default position in the middle of the field
            try {
                Moves.add( new MoveTo(getResources().getInteger(R.integer.intFieldHalfWidth),getResources().getInteger(R.integer.intFieldHalfHeight),0));
            } catch (Exception e) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to initialize default move", e);
                // Fallback to hardcoded values if resource access fails
                Moves.add(new MoveTo(3, 4, 0));
            }

            //Ticket #7  studying MINMAX situation whenall moves are own goal
            /*Moves.add( new MoveTo(3,3,0));
            Moves.add( new MoveTo(3,2,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(2,0,0));
            Moves.add( new MoveTo(1,1,0));
            Moves.add( new MoveTo(1,0,0));
            Moves.add( new MoveTo(2,1,0));
            Moves.add( new MoveTo(1,1,0));
            Moves.add( new MoveTo(1,2,0));
            Moves.add( new MoveTo(2,1,0));
            Moves.add( new MoveTo(2,2,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(2,1,0));
            Moves.add( new MoveTo(3,2,0));
            Moves.add( new MoveTo(4,1,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(4,2,0));
            Moves.add( new MoveTo(4,1,0));
            Moves.add( new MoveTo(5,1,0));
            Moves.add( new MoveTo(5,0,0));
            Moves.add( new MoveTo(4,1,0));
            Moves.add( new MoveTo(3,0,0));
            Moves.add( new MoveTo(4,0,1));*/


            //Ticket #6 studying MINMAX situation if Android should trunc the defeat branch
            //Moves.add( new MoveTo(3,2,1));

            //Ticket #5 studying MINMAX situation if Android should move into opposite direction
            /*Moves.add( new MoveTo(3,2,0));
            Moves.add( new MoveTo(4,3,0));
            Moves.add( new MoveTo(3,3,0));
            Moves.add( new MoveTo(4,4,0));
            Moves.add( new MoveTo(3,4,0));
            Moves.add( new MoveTo(4,5,0));
            Moves.add( new MoveTo(3,5,0));
            Moves.add( new MoveTo(3,6,0));
            Moves.add( new MoveTo(2,6,0));
            Moves.add( new MoveTo(1,7,0));
            Moves.add( new MoveTo(0,6,0));
            Moves.add( new MoveTo(0,5,1));*/

            //Ticket #4 studying MINMAX situation if Android win in this move (in the left corner)
            /*Moves.add( new MoveTo(2,7,0));
            Moves.add( new MoveTo(1,8,0));
            Moves.add( new MoveTo(0,7,0));
            Moves.add( new MoveTo(1,6,1));*/


            //Ticket #3 studying MINMAX situation if Android win in this move (on the corner of the Player's gate)
            //Moves.add( new MoveTo(2,8,1));

            //Ticket #2 studying MINMAX situation
            /*Moves.add( new MoveTo(2,0,0));
            Moves.add( new MoveTo(3,0,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(2,0,0));
            Moves.add( new MoveTo(2,1,0));
            Moves.add( new MoveTo(2,2,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(2,1,0));
            Moves.add( new MoveTo(3,0,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(4,1,0));
            Moves.add( new MoveTo(3,2,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(4,1,0));
            Moves.add( new MoveTo(5,0,0));*/


            //Ticket #1 situation for Android move (very long loop)
            /*Moves.add( new MoveTo(3,4,0));
            Moves.add( new MoveTo(3,3,1));
            Moves.add( new MoveTo(2,4,0));
            Moves.add( new MoveTo(1,3,1));
            Moves.add( new MoveTo(0,4,1));
            Moves.add( new MoveTo(1,5,0));
            Moves.add( new MoveTo(2,4,0));
            Moves.add( new MoveTo(2,3,1));
            Moves.add( new MoveTo(3,4,1));
            Moves.add( new MoveTo(2,4,1));
            Moves.add( new MoveTo(2,5,0));
            Moves.add( new MoveTo(3,4,0));
            Moves.add( new MoveTo(4,3,1));
            Moves.add( new MoveTo(3,3,1));
            Moves.add( new MoveTo(2,3,1));
            Moves.add( new MoveTo(1,3,1));
            Moves.add( new MoveTo(0,3,1));
            Moves.add( new MoveTo(1,4,0));
            Moves.add( new MoveTo(1,3,0));
            Moves.add( new MoveTo(0,2,0));
            Moves.add( new MoveTo(1,1,1));
            Moves.add( new MoveTo(0,1,1));
            Moves.add( new MoveTo(1,0,1));
            Moves.add( new MoveTo(1,1,1));
            Moves.add( new MoveTo(1,2,0));
            Moves.add( new MoveTo(2,1,1));
            Moves.add( new MoveTo(1,1,1));
            Moves.add( new MoveTo(2,0,1));
            Moves.add( new MoveTo(2,1,1));
            Moves.add( new MoveTo(2,2,0));
            Moves.add( new MoveTo(3,1,1));
            Moves.add( new MoveTo(2,1,1));
            Moves.add( new MoveTo(3,2,0));
            Moves.add( new MoveTo(3,1,0));
            Moves.add( new MoveTo(3,0,1));
            Moves.add( new MoveTo(2,0,1));
            Moves.add( new MoveTo(3,1,1));
            Moves.add( new MoveTo(4,2,0));
            Moves.add( new MoveTo(4,1,1));*/


        }

        GameType=getIntent().getIntExtra("GameType",0);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Game Type entered: " + GameType);

        // Validate GameType to prevent invalid states
        if (GameType < 0 || GameType > 3) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Invalid GameType: " + GameType);
            Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_launch_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (GameType == 3) {
            matchPath = getIntent().getStringExtra("matchPath");
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": matchPath=" + matchPath);
            String localNickname = getIntent().getStringExtra("localNickname");

            if (matchPath == null || localNickname == null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Missing matchPath or localNickname");
                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_launch_failed), Toast.LENGTH_LONG).show();
                finish();
                return;
            }

            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user == null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": User not signed in");
                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.please_log_in_to_continue), Toast.LENGTH_LONG).show();
                finish();
                return;
            }

            String localUid = user.getUid();
            db = FirebaseFirestore.getInstance();   // assign to the field

            // 🔹 Show waiting screen immediately
            setContentView(R.layout.view_waiting_for_opponent);

            // grab the reference once
            matchRef = db.document(matchPath);

            matchRef.get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Match not found: " + matchPath);
                        Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.match_not_found), Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    player0Uid = doc.getString("player0");
                    player1Uid = doc.getString("player1");


                    if (player0Uid == null || player1Uid == null) {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": player0 or player1 field is missing");
                        Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.invalid_match_record), Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    // Determine who we are (0 or 1) and set up nicknames
                    localPlayerIndex = localUid.equals(player0Uid) ? 0 : 1;  // assign to the field
                    // Look up the remote player’s nickname
                    String remoteUid = localPlayerIndex == 0 ? player1Uid : player0Uid;

                    db.collection("users").document(remoteUid).get()
                            .addOnSuccessListener(remoteDoc -> {
                                String remoteNickname = UserDisplayName.from(remoteDoc);
                                // after you fetch remoteNickname…
                                if (localPlayerIndex == 0) {
                                    player0Name = localNickname;
                                    player1Name = remoteNickname;
                                } else {
                                    player1Name = localNickname;
                                    player0Name = remoteNickname;
                                }

                                // grab initial clock values
                                // safely extract the two clocks:
                                Long rawT0 = doc.getLong("remainingTime0");
                                Long rawT1 = doc.getLong("remainingTime1");

                                if (rawT0 == null || rawT1 == null) {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Clock fields missing on read!");
                                    throw new IllegalStateException("Missing remainingTime0/1 fields");
                                }
                                remainingTime0 = rawT0;
                                remainingTime1 = rawT1;

                                // Read turnStartTime as a Timestamp or null
                                turnStartTimeTs = doc.getTimestamp("turnStartTime");
                                turnStartTime = (turnStartTimeTs != null) ? turnStartTimeTs.toDate().getTime() : null;

                                // ── Adjust ONLY the active player's clock ──
                                int currentTurn =
                                        Objects.requireNonNull(doc.getLong("turn")).intValue();

                                if (turnStartTime != null) {          // clock already running
                                    if (currentTurn == 0) {
                                        remainingTime0 = computeTimeLeftSecs(remainingTime0,
                                                turnStartTime);
                                    } else {
                                        remainingTime1 = computeTimeLeftSecs(remainingTime1,
                                                turnStartTime);
                                    }
                                }

                                // CREATE your GameView exactly once
                                initGameView();
                                if (remoteProfileListener != null) remoteProfileListener.remove();
                                remoteProfileListener = db.collection("users").document(remoteUid)
                                        .addSnapshotListener((profile, error) -> {
                                            if (error != null || profile == null || isDestroyed()) return;
                                            String currentName = UserDisplayName.from(profile);
                                            if (localPlayerIndex == 0) player1Name = currentName;
                                            else player0Name = currentName;
                                            if (gameView != null) gameView.setPlayerNames(player0Name, player1Name);
                                        });

                                // ── Wire up real‐time “moves” listener ──
                                movesRef = matchRef.collection("moves");

                                // MOVE listener → only calls replaceMoves(...)
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Attaching Firestore listener to: matches/" + matchPath + "/moves");
                                // Set up moves listener with error handling
                                try {
                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Setting up moves listener for path: " + movesRef.getPath());
                                    movesListener = movesRef
                                        .orderBy("createdAt")
                                        .addSnapshotListener(this::onMovesUpdate);
                                } catch (Exception movesListenerEx) {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to set up moves listener", movesListenerEx);
                                }

                                // Set up clock listener with error handling
                                try {
                                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Setting up clock listener for match");
                                    clockListener = matchRef.addSnapshotListener(this::onClockUpdate);
                                } catch (Exception clockListenerEx) {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to set up clock listener", clockListenerEx);
                                }
                            })
                            .addOnFailureListener(e -> {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Failed to load opponent info.", e);
                                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.failed_to_load_opponent), Toast.LENGTH_LONG).show();
                                finish();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Failed to load match", e);
                    Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.network_error), Toast.LENGTH_LONG).show();
                    finish();
                });

            return;
        }



        SharedPreferences sharedPreferences =
                PreferenceManager.getDefaultSharedPreferences(this);

        if (sharedPreferences != null && sharedPreferences.contains("android_level")) {
            try {
                String levelStr = sharedPreferences.getString("android_level", "0");
                androidLevel = Double.parseDouble(levelStr);
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": Preference android_level=" + androidLevel);
            } catch (NumberFormatException e) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Invalid android_level preference, using default", e);
                androidLevel = 0;
            }
        }

        //Log.d("TAG_Soccer", getClass().getSimpleName() + ".onCreate" + ": GameActivity.onCreate entered");
        if (GameType != 3) {
            // Additional validation before creating GameView
            if (Moves == null || Moves.isEmpty()) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Moves list is null or empty for GameType " + GameType);
                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_launch_failed), Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            
                try {
                    gameView = new GameView(this, Moves, GameType, androidLevel);
                    attachGameViewWithOverlay(gameView);

                getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        new AlertDialog.Builder(GameActivity.this)
                                .setTitle(R.string.leave_game_title)
                                .setMessage(R.string.exit_confirm_message)
                                .setPositiveButton(R.string.yes, (dialog, which) -> finish())
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                    }
                });
            } catch (Exception e) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onCreate: Failed to create GameView", e);
                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_launch_failed), Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            
            // Set up hand tutorial dialog callback for GameType 1 and 2
            if (gameView != null && gameView.getField() != null) {
                gameView.getField().setHandTutorialDialogCallback(this::showHandTutorialDialog);
            }

        }

        if(savedInstanceState != null && savedInstanceState.getBoolean("alertShown")){
            Winner=savedInstanceState.getInt("Winner");
//            showWinner(Winner);
        }
    }

    private void startClock(int playerIndex, long remainingMillis) {
        if (gameEnded) return;              // ⬅️ hard gate
        // cancel any existing
        if (turnTimer != null) turnTimer.cancel();
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".startClock" + ": Started");
        turnTimer = new CountDownTimer(remainingMillis, 1000) {
            @Override public void onTick(long msUntilFinished) {
/*                long t0 = remainingTime0;
                long t1 = remainingTime1;
                if (playerIndex == 0)  t0 = msUntilFinished / 1000;
                else                   t1 = msUntilFinished / 1000;
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onTick" + ": t0=" + t0 + ", t1=" + t1);
                gameView.updateTimes(t0, t1, turnStartTime);*/
                if (playerIndex == 0)  remainingTime0 = msUntilFinished / 1000;
                else                   remainingTime1 = msUntilFinished / 1000;
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onTick" + ": remainingTime0=" + remainingTime0 + ", remainingTime1=" + remainingTime1);
                gameView.updateTimes(remainingTime0, remainingTime1, turnStartTime);

            }
            @Override public void onFinish() {
                // ⏱ local clock reached 0 – call helper
                handleTimeout(playerIndex);
            }
        }.start();
    }

    /**
     * Writes “timeout” result if the match is still active and no winner recorded.
     * @param timedOutPlayer 0 or 1
     */
    private void handleTimeout(int timedOutPlayer) {
        if (GameType != 3) return;          // PvP-online only

        final String winnerUid =
                timedOutPlayer == 0 ? player1Uid : player0Uid;

        db.runTransaction((Transaction.Function<Void>) txn -> {
                    DocumentSnapshot snap = txn.get(matchRef);

                    boolean stillActive   = "active".equals(snap.getString("status"));
                    boolean noWinnerYet   = snap.getString("winner") == null;
                    if (stillActive && noWinnerYet) {
                        Map<String, Object> update = new HashMap<>();
                        update.put("winner",   winnerUid);
                        update.put("status",   "completed");
                        update.put("reason",   "timeout");
                        update.put("remainingTime" + timedOutPlayer, 0);
                        update.put("updatedAt", FieldValue.serverTimestamp());
                        txn.update(matchRef, update);
                    }
                    return null;
                }).addOnSuccessListener(v -> {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleTimeout"
                                + ": 🏆 Timeout result recorded");
                        // ⏹️  stop the local countdown immediately
                        runOnUiThread(() -> {
                            if (turnTimer != null) {
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleTimeout"
                                        + ": Stopping clock...");
                                turnTimer.cancel();
                                turnTimer = null;      // hygiene – prevents reuse
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleTimeout"
                                        + ": Calling showWinner");
                                int winner = (timedOutPlayer == 0) ? 1 : 0;
                                showWinner(winner);           // dialog now sees reason="timeout"
                            }
                        });
                })
                .addOnFailureListener(e -> {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".handleTimeout"
                                + ": ❌ Failed to record timeout", e);
                        stopClock();
                });
    }

    private void onClockUpdate(DocumentSnapshot snap, FirebaseFirestoreException e) {
        try {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Started");
            
            // Check for Firestore errors first
            if (e != null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Firestore error in clock update", e);
                return;
            }
            
            // Check for null or non-existent snapshot
            if (snap == null) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Received null snapshot");
                return;
            }
            
            if (!snap.exists()) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Received non-existent snapshot");
                return;
            }
            
            if (matchRef != null && matchRef.getPath().startsWith("tournaments/")) {
                String[] parts = matchRef.getPath().split("/");
                String status = snap.getString("status");
                if (parts.length == 4 && !snap.getMetadata().hasPendingWrites()) {
                    String stage = "completed".equals(status) ? "match_completed" : InvitationAvailability.active(status) ? "match_started" : null;
                    if (stage != null) recordInvitationMatchStage(parts[1], matchRef.getPath(), stage);
                }
            }

            // Check game state
            if (gameEnded) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Game already ended, ignoring update");
                return;   // board frozen
            }
            
            // Process winner/reason information safely
            String serverWinner = null;
            String reason = null;
            try {
                serverWinner = snap.getString("winner");
                reason = snap.getString("reason");
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": serverWinner=" + serverWinner + ", reason=" + reason);
            } catch (Exception ex) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to read winner/reason fields", ex);
            }
            
            if (serverWinner != null && Winner == -1) {      // nobody has shown a dialog yet
                try {
                    int winnerIdx = serverWinner.equals(player0Uid) ? 0 : 1;
                    if ("timeout".equals(reason) || "abandon".equals(reason)) {              // optional filter
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Showing winner due to " + reason);
                        runOnUiThread(() -> {
                            try {
                                showWinner(winnerIdx);
                            } catch (Exception showWinnerEx) {
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate: Failed to show winner dialog", showWinnerEx);
                            }
                        });
                        return;                                  // nothing else to update
                    }
                } catch (Exception winnerEx) {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Error processing winner information", winnerEx);
                }
            }

            // Check match status safely
            String status = null;
            try {
                status = snap.getString("status");
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Match status=" + status);
            } catch (Exception statusEx) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to read status field", statusEx);
            }
            
            if (!"active".equals(status)) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": ️ 🎯 Match not active, ignoring update");
                return;                                  // match over → ignore update
            }

            // Read timing information safely
            Long rawT0;
            Long rawT1;
            Long turn;
            
            try {
                rawT0 = snap.getLong("remainingTime0");
                rawT1 = snap.getLong("remainingTime1");
                turn = snap.getLong("turn");
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Read timing fields - rawT0=" + rawT0 + ", rawT1=" + rawT1 + ", turn=" + turn);
            } catch (Exception timingEx) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to read timing fields", timingEx);
                return;
            }
            
            // Read turnStartTime safely
            try {
                turnStartTimeTs = snap.getTimestamp("turnStartTime");
                turnStartTime = (turnStartTimeTs != null) ? turnStartTimeTs.toDate().getTime() : null;
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": turnStartTime=" + ((turnStartTime == null) ? "null" : String.valueOf(turnStartTime)));
            } catch (Exception timestampEx) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to read turnStartTime", timestampEx);
                turnStartTimeTs = null;
                turnStartTime = null;
            }

            // Validate required fields
            if (rawT0 == null || rawT1 == null || turn == null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Clock fields missing on update! rawT0=" + rawT0 + ", rawT1=" + rawT1 + ", turn=" + turn);
                return; // Don't throw exception, just return - the data might be in an intermediate state
            }
            
            remainingTime0 = rawT0;
            remainingTime1 = rawT1;
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate"
                    + ": remainingTime0="+remainingTime0
                    + " remainingTime1="+remainingTime1
                    + " turnStartTime="+((turnStartTime == null) ? "null" : String.valueOf(turnStartTime))
                    + " turn="+turn
                    + " clockStartAttempted="+clockStartAttempted);

            //Continue only if times changed...
            if(previousRemainingTime0==remainingTime0 && previousRemainingTime1==remainingTime1 && Objects.equals(previousTurnSTartTime, turnStartTime)) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate"
                        + ": Times the same as previously, exiting");
                return;
            }

            previousRemainingTime0 = remainingTime0;
            previousRemainingTime1 = remainingTime1;
            previousTurnSTartTime = turnStartTime;

            // Update game view safely
            try {
                if (gameView != null) {
                    gameView.updateTimes(remainingTime0, remainingTime1, turnStartTime);
                } else {
                    Log.w("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": gameView is null, cannot update times");
                }
            } catch (Exception gameViewEx) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to update game view", gameViewEx);
            }

            DocumentReference matchRefThisSnap = snap.getReference();

        //reseting the flag if the turn was nullified
        if (clockStartAttempted && turnStartTimeTs == null ) {
            clockStartAttempted=false;
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Flag clockStartAttempted=false");
            stopClock();
        }

        // Fix condition to use ts (which is now a Timestamp)
        if (!clockStartAttempted && turnStartTimeTs == null && turn.intValue() == localPlayerIndex) {

            db.runTransaction((Transaction.Function<Void>) txn -> {
                DocumentSnapshot ds = txn.get(matchRefThisSnap);     // ❷ read inside txn
                if (ds.getTimestamp("turnStartTime") == null) {
                    // Prepare updates for the match document
                    Map<String, Object> matchUpdates = new HashMap<>();
                    matchUpdates.put("turnStartTime", FieldValue.serverTimestamp());
                    matchUpdates.put("updatedAt", FieldValue.serverTimestamp());
                    txn.update(matchRef, matchUpdates);           // ❸ write once
                }
                return null;
            })
            .addOnSuccessListener(unused -> {
                clockStartAttempted = true; // Prevent repeat attempts!
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": turnStartTime updated by player " + localPlayerIndex);
                matchRefThisSnap.get()
                        .addOnSuccessListener(updatedSnap -> {
                            turnStartTimeTs = updatedSnap.getTimestamp("turnStartTime");
                            turnStartTime = (turnStartTimeTs != null) ? turnStartTimeTs.toDate().getTime() : null;
                            runOnUiThread(() -> gameView.updateTimes(remainingTime0, remainingTime1, turnStartTime));
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Clock started for player " + localPlayerIndex);
                            //turnStartTimeMs = System.currentTimeMillis();
                            long remSecs = localPlayerIndex==0 ? remainingTime0 : remainingTime1;
                            startClock(localPlayerIndex, remSecs*1000);
                        })
                        .addOnFailureListener(err -> Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Failed to re-fetch turnStartTime and start the clock",err));
            })
            .addOnFailureListener(ex -> {
                clockStartAttempted = false; // Allow retry if failed
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": turnStartTime update failed", ex);
            });
        }
        /*  ⏱  If a valid turnStartTime exists and we haven’t started a
        countdown on _this_ device yet, start it now — no matter whose
        turn it is.  */
        if (!clockStartAttempted && turnStartTimeTs != null) {
            clockStartAttempted = true;        // prevent double-starts

            long remSecs = (turn.intValue() == 0) ? remainingTime0 : remainingTime1;
            long timeLeft  = computeTimeLeft(remSecs, turnStartTime);
            startClock(turn.intValue(), timeLeft);

            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate"
                            + ": Clock started locally for player " + turn);
        }
        
        } catch (Exception ex) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate" + ": Unexpected error in onClockUpdate", ex);
            // Additional context logging
            try {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate: Context - gameEnded=" + gameEnded + 
                      ", Winner=" + Winner + 
                      ", localPlayerIndex=" + localPlayerIndex + 
                      ", clockStartAttempted=" + clockStartAttempted);
                if (snap != null) {
                    snap.getReference();
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate: Document path=" + snap.getReference().getPath());
                }
                
                // Capture detailed game state
                String gameState = captureGameStateForDebugging();
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate: " + gameState);
                
            } catch (Exception contextEx) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onClockUpdate: Failed to log context", contextEx);
            }
        }

    }

    public void stopClock(){
        runOnUiThread(() -> {
            if(turnTimer!=null) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".stopClock"
                        + ": Stopping clock...");
                turnTimer.cancel();
                turnTimer = null;
            }
        });
    }
    
    /**
     * Captures current game state for debugging purposes
     * This method is called when errors occur to provide context
     */
    private String captureGameStateForDebugging() {
        StringBuilder state = new StringBuilder();
        
        try {
            state.append("=== GAME STATE DEBUG INFO ===\n");
            state.append("Activity Class: ").append(getClass().getSimpleName()).append("\n");
            state.append("Match Path: ").append(matchPath != null ? matchPath : "null").append("\n");
            state.append("Local Player Index: ").append(localPlayerIndex).append("\n");
            state.append("Player0 Name: ").append(player0Name != null ? player0Name : "null").append("\n");
            state.append("Player1 Name: ").append(player1Name != null ? player1Name : "null").append("\n");
            state.append("Winner: ").append(Winner).append("\n");
            state.append("Game Ended: ").append(gameEnded).append("\n");
            state.append("Game Type: ").append(GameType).append("\n");
            state.append("Moves Count: ").append(Moves != null ? Moves.size() : 0).append("\n");
            state.append("Remaining Time 0: ").append(remainingTime0).append("\n");
            state.append("Remaining Time 1: ").append(remainingTime1).append("\n");
            state.append("Turn Start Time: ").append(turnStartTime != null ? turnStartTime : "null").append("\n");
            state.append("Clock Start Attempted: ").append(clockStartAttempted).append("\n");
            state.append("Turn Timer Active: ").append(turnTimer != null).append("\n");
            state.append("Activity Finishing: ").append(isFinishing()).append("\n");
            state.append("Activity Destroyed: ").append(isDestroyed()).append("\n");
            
            // Firebase related state
            if (db != null) {
                state.append("Firestore Instance: Available\n");
            } else {
                state.append("Firestore Instance: null\n");
            }
            
            if (matchRef != null) {
                state.append("Match Reference: ").append(matchRef.getPath()).append("\n");
            } else {
                state.append("Match Reference: null\n");
            }
            
            if (movesRef != null) {
                state.append("Moves Reference: ").append(movesRef.getPath()).append("\n");
            } else {
                state.append("Moves Reference: null\n");
            }
            
            // UI state
            if (gameView != null) {
                state.append("GameView: Available\n");
            } else {
                state.append("GameView: null\n");
            }
            
            if (dialogWinner != null) {
                state.append("Winner Dialog: ").append(dialogWinner.isShowing() ? "Showing" : "Hidden").append("\n");
            } else {
                state.append("Winner Dialog: null\n");
            }
            
            state.append("=== END GAME STATE ===\n");
            
        } catch (Exception e) {
            state.append("ERROR capturing game state: ").append(e.getMessage()).append("\n");
        }
        
        return state.toString();
    }
    private void initGameView() {
        gameView = new GameView(
                this,
                Moves,
                GameType,
                player0Name,
                player1Name,
                localPlayerIndex,
                remainingTime0,
                remainingTime1,
                turnStartTime
        );
        gameView.setMoveCallback(this::sendMoveToFirestore);
        attachGameViewWithOverlay(gameView);

        // optional: back‐press handler, etc. as you had it

        getOnBackPressedDispatcher().addCallback(GameActivity.this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                new AlertDialog.Builder(GameActivity.this)
                        .setTitle(R.string.leave_game_title)
                        .setMessage(R.string.exit_forfeit_message)
                        .setPositiveButton(R.string.yes, (dialog, which) -> {
                            if (matchPath != null) {
                                String loserUid = Objects.requireNonNull(FirebaseAuth.getInstance().getCurrentUser()).getUid();
                                String winnerUid = loserUid.equals(player0Uid) ? player1Uid : player0Uid;

                                Map<String, Object> update = new HashMap<>();
                                update.put("winner", winnerUid);
                                update.put("status", "completed");
                                update.put("reason", "abandon");

                                // 🔄 Update match document
                                matchRef.update(update)
                                        .addOnSuccessListener(unused -> Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleOnBackPressed"
                                                + ": 🏳️ Match marked as forfeited"))
                                        .addOnFailureListener(err -> Log.e("TAG_Soccer", getClass().getSimpleName() + ".handleOnBackPressed"
                                                + ": ❌ Failed to update match", err));

                                // 📤 Add a dummy move to trigger opponent's listener
                                /*Map<String, Object> forfeitMove = new HashMap<>();
                                forfeitMove.put("x", -1);
                                forfeitMove.put("y", -1);
                                forfeitMove.put("p", localPlayerIndex);
                                forfeitMove.put("createdAt", FieldValue.serverTimestamp());

                                matchRef.collection("moves").add(forfeitMove)
                                        .addOnSuccessListener(unused -> Log.d("TAG_Soccer", getClass().getSimpleName() + ".handleOnBackPressed" + ": 📨 Forfeit move added"))
                                        .addOnFailureListener(e -> Log.e("TAG_Soccer", getClass().getSimpleName() + ".handleOnBackPressed" + ": ❌ Failed to send forfeit move", e));*/
                            }

                            finish();
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
            }
        });
        
        // Set up hand tutorial dialog callback
        if (gameView != null && gameView.getField() != null) {
            gameView.getField().setHandTutorialDialogCallback(this::showHandTutorialDialog);
        }

    }
    
    /**
     * Show dialog asking user if they want to continue showing hand tutorial
     */
    private void showHandTutorialDialog() {
        runOnUiThread(() -> {
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.hand_tutorial_dialog_title)
                    .setMessage(R.string.hand_tutorial_dialog_message)
                    .setPositiveButton(R.string.hand_tutorial_dialog_yes, (d, which) -> {
                        if (gameView != null && gameView.getField() != null) {
                            gameView.getField().onHandTutorialDialogResponse(true);
                        }
                    })
                    .setNegativeButton(R.string.hand_tutorial_dialog_no, (d, which) -> {
                        if (gameView != null && gameView.getField() != null) {
                            gameView.getField().onHandTutorialDialogResponse(false);
                        }
                    })
                    .setCancelable(false)
                    .create();
            dialog.show();
        });
    }

    private void onMovesUpdate(QuerySnapshot snapshot, FirebaseFirestoreException e) {
        try {
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Started");
            
            if (e != null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Listen for moves failed", e);
                return;
            }
            
            if (snapshot == null) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Received null snapshot");
                return;
            }
            
            if (gameEnded) {
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Game already ended, ignoring moves update");
                return;   // board frozen
            }
            
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Processing moves. Snapshot Size: " + snapshot.size());

            ArrayList<MoveTo> newMoves = new ArrayList<>();
            try {
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    try {
                        Long xVal = doc.getLong("x");
                        Long yVal = doc.getLong("y");
                        Long pVal = doc.getLong("p");
                        
                        if (xVal == null || yVal == null || pVal == null) {
                            Log.w("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Move document missing required fields, skipping: " + doc.getId());
                            continue;
                        }
                        
                        int x = xVal.intValue();
                        int y = yVal.intValue();
                        int p = pVal.intValue();
                        newMoves.add(new MoveTo(x, y, p));
                        
                    } catch (Exception moveEx) {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Failed to parse move document: " + doc.getId(), moveEx);
                    }
                }
            } catch (Exception iterEx) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Failed to iterate through move documents", iterEx);
                return;
            }

            if (newMoves.isEmpty()) {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": No valid moves found in Firestore yet — skipping view creation");
                return;
            }

            runOnUiThread(() -> {
                try {
                    if (gameView != null) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate" + ": Replacing moves: newMoves.size=" + newMoves.size());
                        gameView.replaceMoves(newMoves);
                        gameView.invalidate();

                        int winner = gameView.checkWinnerFromMoves(newMoves);
                        if (winner != -1 && this.Winner == -1) {
                            showWinner(winner);
                        }
                    } else {
                        Log.w("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: gameView is null, cannot update moves");
                    }
                } catch (Exception uiEx) {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Failed to update UI with moves", uiEx);
                }
            });
            
        } catch (Exception ex) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Unexpected error in moves update", ex);
            try {
                String gameState = captureGameStateForDebugging();
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: " + gameState);
            } catch (Exception contextEx) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".onMovesUpdate: Failed to capture context", contextEx);
            }
        }
    }

    private void sendMoveToFirestore(int x, int y, int p) {
        // very first lines of sendMoveToFirestore(...)
        if (gameEnded) {
            Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.game_is_over), Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String,Object> moveData = new HashMap<>();
        moveData.put("x", x);
        moveData.put("y", y);
        moveData.put("p", p);
        moveData.put("createdAt", FieldValue.serverTimestamp());

        if(p!=this.localPlayerIndex){
            //Stop the clock
            stopClock();

/*            long prevRemainingSecs = localPlayerIndex == 0 ? remainingTime0 : remainingTime1;
            long prevRemainingMs = prevRemainingSecs * 1000L;
            long nowMs = System.currentTimeMillis();
            long elapsed = nowMs - turnStartTimeMs;
            long myNewRemainingMs = Math.max(prevRemainingMs - elapsed, 0L);

            // Prepare updates for the match document
            Map<String,Object> matchUpdates = new HashMap<>();
            matchUpdates.put("remainingTime" + localPlayerIndex,
                    myNewRemainingMs / 1000L);        // write back in seconds
            matchUpdates.put("turn", p);
            matchUpdates.put("turnStartTime", null); // next player will set it
            matchUpdates.put("updatedAt", FieldValue.serverTimestamp());*/

            // Send the move
            movesRef.add(moveData)
                    .addOnSuccessListener(docRef -> {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Sent move (change turn). x="+x+" y="+y+" p="+p);
                        turnStartTime=null;
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Updating GameView");
                        gameView.updateTimes(remainingTime0,remainingTime1,null);
                    })

/*                    .addOnSuccessListener(docRef -> matchRef.update(matchUpdates)
                            .addOnSuccessListener(aVoid -> {
                                // Reset local turn/clock flags here if needed
                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Sent move an updated match");
                                turnStartTime=null;
                                gameView.updateTimes(remainingTime0,remainingTime1,null);
                                // clockStartAttempted = false; // So next time this device's turn comes, it'll try to start the clock
                                // Optionally reset local timing state
                            })
                            .addOnFailureListener(err -> Log.e("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Failed to update match")))*/
                    .addOnFailureListener(err -> {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Failed to send move");
                        Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.failed_to_send_move, err), LENGTH_SHORT).show();
                    });
        } else {
            // Send the move
            movesRef.add(moveData)
                    .addOnSuccessListener(docRef -> Log.d("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Sent move (bouncing). x="+x+" y="+y+" p="+p))
                    .addOnFailureListener(err -> {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".sendMoveToFirestore" + ": Failed to send move");
                        Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.failed_to_send_move, err), LENGTH_SHORT).show();
                    });
        }
    }

    // Covers direct launches and a second variant installed while this game is backgrounded.
    private boolean redirectInstalledVariantConflict() {
        if (!BangladeshMigrationHelper.shouldShowUninstallGlobalPrompt(this)) return false;
        startActivity(new Intent(this, MenuActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (redirectInstalledVariantConflict()) return;
        if (!alertShown && Winner != -1) {
            showWinner(Winner);
        }
    }

    @Override
    public void onSaveInstanceState(Bundle outState)
    {
        //---save whatever you need to persist—
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onSaveInstanceState" + ": Started");
        //Moves=gameView.GetMoves();

        outState.putParcelableArrayList("Moves",Moves);

        if (Winner != -1) {
            outState.putInt("Winner", Winner);
        }

        if (dialogWinner != null) {          // was visible
            dialogWinner.dismiss();          // prevent leaked-window
            dialogWinner = null;
            alertShown   = false;            // <--- **allow it to be shown again**
        }

        super.onSaveInstanceState(outState);
    }

    /**
     * Prepends tutorial message to winner message if tutorial messages are enabled and message type is appropriate
     */
    private String prependTutorialMessageIfNeeded(String winnerMessage) {
        if (gameView != null && gameView.getField() != null && gameView.getField().isTutorialMessagesEnabled()) {
            Field.TutorialMessageType msgType = gameView.getField().getTutorialMessageType();
            if (msgType == Field.TutorialMessageType.GOAL || 
                msgType == Field.TutorialMessageType.OWN_GOAL || 
                msgType == Field.TutorialMessageType.NO_MOVES || 
                msgType == Field.TutorialMessageType.OPPONENT_GOAL) {
                String tutorialMsg = gameView.getField().getTutorialMessageString();
                return tutorialMsg + "\n\n" + winnerMessage;
            }
        }
        return winnerMessage;
    }

    public void showWinner(int Winner) {
        if (alertShown) return;
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": Started. Winner = " + Winner);
        alertShown = true;
        gameEnded = true;
        if (movesListener != null) {  // extra hygiene
            movesListener.remove();
        }
        gameView.setInputEnabled(false);   // freeze the board
        final String sPlayer0, sPlayer1;
        this.Winner = Winner;
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setCancelable(false);

        // ❱❱ stop the clock as soon as we show the winner dialog
        stopClock();
        if (clockListener != null) {
            clockListener.remove();
        }

        switch (GameType) {
            case 2 -> {
                sPlayer0 = SafeStringFormatter.safeGetString(this, R.string.player_label);
                sPlayer1 = SafeStringFormatter.safeGetString(this, R.string.android_label);
            }
            case 3 -> {
                sPlayer0 = player0Name != null ? player0Name : SafeStringFormatter.safeGetString(this, R.string.player_with_number, 0);
                sPlayer1 = player1Name != null ? player1Name : SafeStringFormatter.safeGetString(this, R.string.player_with_number, 1);
            }
            default -> { //case 1 :-)
                sPlayer0 = SafeStringFormatter.safeGetString(this, R.string.player_with_number, 1);
                sPlayer1 = SafeStringFormatter.safeGetString(this, R.string.player_with_number, 2);
            }
        }

        if (GameType == 3) {
            final String sWinner = (Winner == 0 ? sPlayer0 : sPlayer1);
            final String sLooser= (Winner == 0 ? sPlayer1 : sPlayer0);

            if(matchPath == null) {
                Log.e("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": Failed to load match reason");
                Toast.makeText(this, SafeStringFormatter.safeGetString(this, R.string.fatal_error_matchpath_null), Toast.LENGTH_LONG).show();
                throw new IllegalStateException("Fatal error matchPath == null");
            }
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            DocumentReference matchRef = this.matchRef;    // already points to the right doc
            com.google.android.gms.tasks.TaskCompletionSource<Boolean> winConfirmation=
                    new com.google.android.gms.tasks.TaskCompletionSource<>();

            db.runTransaction(transaction -> {
                        DocumentSnapshot snap = transaction.get(matchRef);
                        // did we write or not?
                        boolean didWrite = snap.exists() && snap.getString("winner") == null;
                        if (didWrite) {
                            String winnerUid = (Winner == 0 ? player0Uid : player1Uid);
                            Map<String,Object> update = new HashMap<>();
                            update.put("winner",  winnerUid);
                            update.put("status",  "completed");
                            update.put("reason",  "goal");
                            transaction.update(matchRef, update);
                        }
                        // return whether we actually wrote
                        return didWrite;
                    })
                    .addOnSuccessListener(didWrite -> {
                        if (didWrite) {
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": 🏆 Match result recorded");
                        } else {
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": 🏆 Match result already recorded by other client");
                        }
                        {
                            // A remote result is eligible only after a confirmed completed match write/read.
                            matchRef.get(com.google.firebase.firestore.Source.SERVER).addOnSuccessListener(result -> {
                                String uid=FirebaseAuth.getInstance().getUid();
                                boolean completed="completed".equals(result.getString("status"));
                                boolean won=uid!=null && uid.equals(result.getString("winner"));
                                if (completed) {
                                    var user=FirebaseAuth.getInstance().getCurrentUser();
                                    gameplayMilestones.completed(won,3,user!=null && user.isAnonymous());
                                }
                                winConfirmation.trySetResult(completed && won);
                            }).addOnFailureListener(winConfirmation::trySetException);
                        }
                    })
                    .addOnFailureListener(e -> {
                        if(winConfirmation!=null)winConfirmation.trySetException(e);
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": ❌ Failed to record match result", e);
                    });


            // Global/non-winning results are immediate; BD first wins select one result window asynchronously.
            String defaultMsg = SafeStringFormatter.safeGetString(this, R.string.winner_is, sWinner);
            defaultMsg = prependTutorialMessageIfNeeded(defaultMsg);
            
            builder.setMessage(defaultMsg);
            builder.setPositiveButton(R.string.close, (dialog, which) -> finish());
            
            // make sure we're still alive before showing dialog
            if (!isFinishing() && !isDestroyed()) {
                dialogWinner = builder.create();
                Log.d("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": result window prepared: "+defaultMsg);
                presentWinnerDialog(winConfirmation==null?null:winConfirmation.getTask());
            } else {
                Log.w("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": Tried to show dialog when activity is finishing or destroyed");
                return;
            }

            // Asynchronously fetch additional match details (reason) and update dialog if available
            matchRef.get()
                    .addOnSuccessListener(
                            GameActivity.this,      // ← executor tied to this Activity's main looper
                            doc -> {
                                String reason = doc.getString("reason");
                                if (reason != null && !reason.equals("goal")) {
                                    // Only update dialog if there's a special reason (timeout/abandon)
                                    String msg="";
                                    if ("timeout".equals(reason)) {
                                        msg = SafeStringFormatter.safeGetString(GameActivity.this, R.string.winner_timeout, sLooser);
                                    } else if ("abandon".equals(reason)) {
                                        msg = SafeStringFormatter.safeGetString(GameActivity.this, R.string.winner_abandon, sLooser);
                                    }
                                    
                                    if (!msg.isEmpty()) {
                                        msg += SafeStringFormatter.safeGetString(GameActivity.this, R.string.winner_is, sWinner);
                                        
                                        // Update the dialog message if it's still showing
                                        if (dialogWinner != null && dialogWinner.isShowing()) {
                                            Log.d("TAG_Soccer", GameActivity.this.getClass().getSimpleName() + ".showWinner" + ": Updating dialogWinner message: "+msg);
                                            dialogWinner.setMessage(msg);
                                        }
                                    }
                                }
                            })
                    .addOnFailureListener(err -> {
                        Log.e("TAG_Soccer", GameActivity.this.getClass().getSimpleName() + ".showWinner" + ": Failed to load match reason (non-critical)", err);
                        // Don't show error toast since dialog is already showing with default message
                    });
            return; // Avoid showing duplicate dialog below
        }

        // GameType 1 or 2 fallback
        String defaultMsg = SafeStringFormatter.safeGetString(this, R.string.winner_is, (Winner == 0 ? sPlayer0 : sPlayer1));
        defaultMsg = prependTutorialMessageIfNeeded(defaultMsg);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".showWinner" + ": dialogWinner defaultMsg="+defaultMsg);
        builder.setMessage(defaultMsg);
        builder.setPositiveButton(R.string.close, (dialog, which) -> finish());
        dialogWinner = builder.create();
        if (firstWinTournamentPrompt==null) {
            dialogWinner.show();
            trackFirstGameWinMetric(Winner);
            if (GameplayMilestones.playerWon(GameType,Winner,localPlayerIndex)) gameplayMilestones.won(GameType);
            return;
        }
        
        // Track first game win metric
        trackFirstGameWinMetric(Winner);
        presentWinnerDialog(null);
    }

    private void presentWinnerDialog(com.google.android.gms.tasks.Task<Boolean> confirmation) {
        Runnable standard=()->{
            if (isFinishing() || isDestroyed()) return;
            hideLoadingOverlay();
            if(dialogWinner!=null && !dialogWinner.isShowing()) dialogWinner.show();
        };
        if (firstWinTournamentPrompt==null
                || !FirstWinTournamentPrompt.playerWon(GameType,Winner,localPlayerIndex)) {
            if (firstWinTournamentPrompt==null && confirmation!=null) {
                confirmation.addOnCompleteListener(task -> {
                    if(task.isSuccessful() && Boolean.TRUE.equals(task.getResult())) gameplayMilestones.won(GameType);
                });
            }
            // Non-winning results retain their immediate standard result window.
            standard.run();return;
        }
        if (loadingMessageView!=null)loadingMessageView.setText(R.string.menu_loading_message);
        if (loadingOverlay!=null)loadingOverlay.setVisibility(View.VISIBLE);
        firstWinTournamentPrompt.completedWin(confirmation==null
                ? com.google.android.gms.tasks.Tasks.forResult(true):confirmation,standard,GameType);
    }
    
    /**
     * Track metrics for time to first game
     */
    private void trackFirstGameMetrics() {
        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        
        // Track time to first game (only once)
        if (!prefs.getBoolean("first_game_started", false)) {
            long firstOpenTime = prefs.getLong("first_open_timestamp", 0);
            if (firstOpenTime == 0) {
                // If first_open_timestamp doesn't exist, set it now (shouldn't happen normally)
                prefs.edit().putLong("first_open_timestamp", System.currentTimeMillis()).apply();
                firstOpenTime = System.currentTimeMillis();
            }
            
            long timeToFirstGame = System.currentTimeMillis() - firstOpenTime;
            analyticsManager.trackTimeToFirstGame(timeToFirstGame);
            
            // Mark that first game has started
            prefs.edit().putBoolean("first_game_started", true).apply();
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".trackFirstGameMetrics: First game started, time=" + (timeToFirstGame / 1000) + "s");
        }
    }
    
    /**
     * Track first game win/loss metric
     */
    private void trackFirstGameWinMetric(int winner) {
        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        
        // Track games played as anonymous user (for games_played_before_signup metric)
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null && currentUser.isAnonymous()) {
            int gamesPlayed = prefs.getInt("games_played_as_anonymous", 0);
            prefs.edit().putInt("games_played_as_anonymous", gamesPlayed + 1).apply();
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".trackFirstGameWinMetric: Anonymous games count=" + (gamesPlayed + 1));
        }
        
        // Historical first-completed-game metric (including losses), plus its clearly named replacement.
        if (!prefs.getBoolean("first_game_completed", false)) {
            // Determine if the user won (player 0 in local games, or their player index in online games)
            boolean userWon = false;
            if (GameType == 1 || GameType == 2) {
                // In local games, we consider player 0 as the user
                // In vs Android games, player 0 is the human player
                userWon = (winner == 0);
            } else if (GameType == 3) {
                // In online games, check if the winner is the local player
                userWon = (winner == localPlayerIndex);
            }
            
            boolean isAnonymous = currentUser != null && currentUser.isAnonymous();
            
            gameplayMilestones.completed(userWon, GameType, isAnonymous);
            Log.d("TAG_Soccer", getClass().getSimpleName() + ".trackFirstGameWinMetric: First game completed, won=" + userWon);
        }
    }

    @Override
    protected void onDestroy() {
        if(firstWinTournamentPrompt!=null) firstWinTournamentPrompt.stop();
        if (remoteProfileListener != null) remoteProfileListener.remove();
        if (movesListener != null) movesListener.remove();
        if (clockListener != null) clockListener.remove();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // nothing to do – we stay portrait regardless
    }
    private final java.util.Set<String> invitationMatchStages = new java.util.HashSet<>();
    private void recordInvitationMatchStage(String tournament, String matchPath, String stage) {
        String key = matchPath + ":" + stage;
        if (invitationMatchStages.add(key)) InvitationDiagnostics.record(this, tournament, stage, "success", "none", "none");
    }

}
