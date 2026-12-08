package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import com.google.firebase.functions.FirebaseFunctions;
import java.util.HashMap;
import java.util.Map;

/** Server invitation survives Home, rotation, process death and listener retries. */
public class WaitingActivity extends BaseActivity {
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final InvitationClock clock = new InvitationClock();
    private ListenerRegistration inviteListener, matchListener;
    private String inviteId, uid, tournamentId;
    private boolean launched, cancelling, expiring, terminal;
    private int generation;
    private AlertDialog backDialog;
    private TextView message, countdown;
    private Button retry, cancel;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.view_waiting_for_opponent);
        inviteId = getIntent().getStringExtra("inviteId");
        uid = FirebaseAuth.getInstance().getUid();
        if (inviteId == null || !inviteId.matches("[A-Za-z0-9_-]{1,128}") || uid == null) { finish(); return; }
        message = findViewById(R.id.waitingMessage);
        countdown = findViewById(R.id.countdown);
        cancel = findViewById(R.id.cancelInviteBtn);
        retry = findViewById(R.id.retryInviteBtn);
        retry.setOnClickListener(v -> load());
        cancel.setOnClickListener(v -> cancel("button"));
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (launched || terminal) { finish(); return; }
                if (cancelling || backDialog != null && backDialog.isShowing()) return;
                backDialog = new AlertDialog.Builder(WaitingActivity.this)
                    .setTitle(R.string.cancel_invite).setMessage(R.string.leave_waiting_confirm)
                    .setPositiveButton(R.string.yes, (dialog, which) -> cancel("back"))
                    .setNegativeButton(R.string.no, null).show();
            }
        });
    }
    @Override protected void onStart() { super.onStart(); if (uid != null && message != null) load(); }
    private boolean current(int request) {
        return request == generation && !isFinishing() && !isDestroyed() && uid.equals(FirebaseAuth.getInstance().getUid());
    }
    private void clean() {
        generation++;
        timer.removeCallbacksAndMessages(null);
        if (inviteListener != null) inviteListener.remove();
        if (matchListener != null) matchListener.remove();
        inviteListener = null; matchListener = null;
    }
    private void load() {
        clean(); terminal = false; cancelling = false; expiring = false;
        final int request = generation;
        message.setText(R.string.menu_loading_message);
        retry.setVisibility(View.GONE); countdown.setText(""); cancel.setEnabled(true);
        timer.postDelayed(() -> { if (current(request)) failure(); }, 30000);
        FirebaseFirestore.getInstance().collection("invitations").document(inviteId).get(Source.SERVER)
            .addOnSuccessListener(this, doc -> {
                if (!current(request)) return;
                if (!doc.exists()) { end("invitation_missing"); return; }
                if (!uid.equals(doc.getString("from"))) { end("not_invitation_party"); return; }
                tournamentId = doc.getString("tournamentId");
                // The callable supplies server time; device time never expires an invitation.
                FirebaseFunctions.getInstance("us-central1").getHttpsCallable("getInvitationStatus")
                    .call(Map.of("invitationId", inviteId)).addOnCompleteListener(this, result -> {
                        if (!current(request)) return;
                        if (!result.isSuccessful() || !(result.getResult().getData() instanceof Map<?, ?> data)) { failure(); return; }
                        timer.removeCallbacksAndMessages(null);
                        if (!(data.get("expireAtMs") instanceof Number expiry) || !(data.get("serverNowMs") instanceof Number now)
                                || !Boolean.TRUE.equals(data.get("isSender"))) { end("invalid_invitation"); return; }
                        clock.synchronize(expiry.longValue(), now.longValue(), SystemClock.elapsedRealtime());
                        message.setText(R.string.waiting_for_opponent);
                        String opponent = doc.getString("to");
                        if (opponent != null) FirebaseFirestore.getInstance().collection("users").document(opponent).get()
                            .addOnSuccessListener(this, user -> {
                                if (current(request) && !terminal) message.setText(getString(R.string.waiting_for_opponent_named, UserDisplayName.from(user)));
                            });
                        handle((String) data.get("status"), (String) data.get("matchPath"));
                        if (terminal || launched) return;
                        inviteListener = doc.getReference().addSnapshotListener((snapshot, error) -> {
                            if (!current(request)) return;
                            if (error != null) { failure(); return; }
                            if (snapshot == null || !snapshot.exists()) { end("invitation_missing"); return; }
                            if (!snapshot.getMetadata().hasPendingWrites()) handle(snapshot.getString("status"),
                                snapshot.getString("acceptedMatchPath") != null ? snapshot.getString("acceptedMatchPath") : snapshot.getString("matchPath"));
                        });
                        tick(request);
                    });
            }).addOnFailureListener(this, error -> { if (current(request)) failure(); });
    }
    private void handle(String status, String path) {
        if (launched || terminal) return;
        switch (status == null ? "" : status) {
            case "cancelled" -> end("invitation_cancelled");
            case "expired" -> end("invitation_expired");
            case "accepted" -> {
                if (matchListener != null) return;
                if (!validPath(path)) { end("invalid_match_state"); return; }
                listenForMatch(path);
            }
            case "pending" -> { }
            default -> end("invalid_invitation");
        }
    }
    static boolean validPath(String path) {
        return path != null && path.matches("(?:matches/[A-Za-z0-9_-]{1,128}|tournaments/[A-Za-z0-9_-]{1,128}/matches/[A-Za-z0-9_-]{1,128})");
    }
    private void listenForMatch(String path) {
        if (matchListener != null) return;
        final int request = generation;
        countdown.setText("");
        matchListener = FirebaseFirestore.getInstance().document(path).addSnapshotListener((doc, error) -> {
            if (!current(request) || launched || terminal) return;
            if (error != null) { failure(); return; }
            if (doc == null || !doc.exists()) { end("invalid_match_state"); return; }
            if (!uid.equals(doc.getString("player0")) && !uid.equals(doc.getString("player1"))) { end("not_match_player"); return; }
            String status = doc.getString("status");
            if (InvitationAvailability.active(status) || "completed".equals(status)) launchGame(path);
            else end("invalid_match_state");
        });
    }
    private void tick(int request) {
        if (!current(request) || launched || terminal || matchListener != null) return;
        long remaining = clock.remaining(SystemClock.elapsedRealtime());
        countdown.setText(InvitationClock.format(remaining));
        if (remaining == 0) {
            if (expiring) return;
            expiring = true;
            Map<String, Object> values = new HashMap<>(); values.put("invitationId", inviteId); values.put("source", "timer");
            timer.postDelayed(() -> { if (current(request)) failure(); }, 30000);
            FirebaseFunctions.getInstance("us-central1").getHttpsCallable("expireInvite").call(values)
                .addOnCompleteListener(this, task -> {
                    if (!current(request)) return;
                    if (task.isSuccessful() && task.getResult().getData() instanceof Map<?, ?> data) {
                        handle((String) data.get("status"), (String) data.get("matchPath"));
                    } else if ("not_expired".equals(InvitationErrors.reason(task.getException()))) load();
                    else failure();
                });
        } else timer.postDelayed(() -> tick(request), 1000);
    }
    private void cancel(String source) {
        if (cancelling || launched || terminal) return;
        cancelling = true; cancel.setEnabled(false);
        final int request = generation;
        timer.postDelayed(() -> { if (current(request) && cancelling) failure(); }, 30000);
        FirebaseFunctions.getInstance("us-central1").getHttpsCallable("cancelInvite")
            .call(Map.of("invitationId", inviteId, "source", source)).addOnCompleteListener(this, task -> {
                if (!current(request)) return;
                if (!task.isSuccessful()) { failure(); return; }
                if (task.getResult().getData() instanceof Map<?, ?> data && "accepted".equals(data.get("status"))) {
                    cancelling = false; cancel.setEnabled(true); handle("accepted", (String) data.get("matchPath"));
                } else {
                    InvitationDiagnostics.record(this, tournamentId, "cancelled", "success", "none", source);
                    end("invitation_cancelled");
                }
            });
    }
    private void failure() {
        clean(); cancelling = false; expiring = false;
        message.setText(R.string.invite_connection_retry); countdown.setText("");
        retry.setVisibility(View.VISIBLE); cancel.setEnabled(true);
        InvitationDiagnostics.record(this, tournamentId, "failed", "failure", "network", "none");
    }
    private void end(String reason) {
        if (terminal || launched) return;
        terminal = true;
        if ("invitation_expired".equals(reason)) InvitationDiagnostics.record(this, tournamentId, "expired", "success", "none", "timer");
        Toast.makeText(this, InvitationErrors.message(reason), Toast.LENGTH_LONG).show();
        clean(); finish();
    }
    protected void launchGame(String path) {
        if (launched || terminal) return;
        launched = true; clean();
        startActivity(new Intent(this, GameActivity.class).putExtra("matchPath", path).putExtra("GameType", 3)
            .putExtra("localNickname", getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE).getString("nickname", getString(R.string.player_label))));
        finish();
    }
    @Override protected void onStop() {
        clean(); if (backDialog != null) backDialog.dismiss(); super.onStop();
    }
    @Override protected void onDestroy() { clean(); super.onDestroy(); }
}
