package piotr_gorczynski.soccer2;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.google.android.gms.tasks.Task;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.HttpsCallableResult;
import java.util.HashMap;
import java.util.Map;

/** Retains an in-flight call across rotation. A UI timeout does not cancel the server request. */
public class InvitationSendModel extends ViewModel {
    interface Gateway { Task<HttpsCallableResult> send(Map<String, Object> values); }
    record State(boolean busy, String inviteId, String reason, String tournamentId, long sequence) {}
    final MutableLiveData<State> state = new MutableLiveData<>(new State(false, null, "none", null, 0));
    private final Gateway gateway;
    private final java.util.function.Supplier<String> session;
    private String requestSession;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private long sequence, consumed;
    private Runnable timeout;
    public InvitationSendModel() { this(values -> FirebaseFunctions.getInstance("us-central1").getHttpsCallable("createInvite").call(values), () -> com.google.firebase.auth.FirebaseAuth.getInstance().getUid()); }
    InvitationSendModel(Gateway gateway) { this(gateway, () -> "test-session"); }
    InvitationSendModel(Gateway gateway, java.util.function.Supplier<String> session) { this.gateway = gateway; this.session = session; }
    boolean send(String uid, String tournamentId, String matchPath) {
        if (state.getValue().busy()) return false;
        final long request = ++sequence;
        requestSession = session.get();
        state.setValue(new State(true, null, "none", tournamentId, request));
        Map<String, Object> values = new HashMap<>();
        values.put("toUid", uid);
        if (tournamentId != null) values.put("tournamentId", tournamentId);
        if (matchPath != null) values.put("matchPath", matchPath);
        timeout = () -> {
            if (sequence == request && state.getValue().busy()) state.setValue(new State(false, null, "timeout", tournamentId, request));
        };
        timer.postDelayed(timeout, 30000);
        try {
            gateway.send(values).addOnCompleteListener(task -> {
                if (request != sequence || !state.getValue().busy()) return;
                timer.removeCallbacks(timeout);
                if (!java.util.Objects.equals(requestSession, session.get())) {
                    consumed = request;
                    state.setValue(new State(false, null, "authentication_required", tournamentId, request));
                    return;
                }
                String invitationId = null, reason = "none";
                if (task.isSuccessful() && task.getResult() != null && task.getResult().getData() instanceof Map<?, ?> payload
                        && payload.get("inviteId") instanceof String result && result.matches("[A-Za-z0-9_-]{1,128}")) invitationId = result;
                else reason = task.isSuccessful() ? "invalid_invitation" : InvitationErrors.reason(task.getException());
                state.setValue(new State(false, invitationId, reason, tournamentId, request));
            });
        } catch (RuntimeException error) {
            timer.removeCallbacks(timeout);
            state.setValue(new State(false, null, "temporary_failure", tournamentId, request));
        }
        return true;
    }
    boolean consume(State value) {
        if (!java.util.Objects.equals(requestSession, session.get())) return false;
        if (value.busy() || value.sequence() == 0 || consumed == value.sequence()) return false;
        consumed = value.sequence(); return true;
    }
    @Override protected void onCleared() { sequence++; timer.removeCallbacksAndMessages(null); }
}
