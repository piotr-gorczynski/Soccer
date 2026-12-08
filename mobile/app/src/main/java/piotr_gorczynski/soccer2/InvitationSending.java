package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ViewModelProvider;
import java.util.IdentityHashMap;
import java.util.Map;

/** One sending implementation for the lobby, friends list and invitations list. */
final class InvitationSending {
    static InvitationSendModel model(AppCompatActivity activity) { return new ViewModelProvider(activity).get(InvitationSendModel.class); }
    static void attach(AppCompatActivity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        View existing = activity.findViewById(R.id.inviteSendingOverlay);
        View overlay = existing != null ? existing : activity.getLayoutInflater().inflate(R.layout.view_game_loading_overlay, content, false);
        overlay.setId(R.id.inviteSendingOverlay);
        if (existing == null) content.addView(overlay, new ViewGroup.LayoutParams(-1, -1));
        overlay.setClickable(true); overlay.setFocusable(true);
        ((TextView) overlay.findViewById(R.id.game_loading_message)).setText(R.string.sending_invitation);
        InvitationSendModel model = model(activity);
        Map<View, Boolean> controls = new IdentityHashMap<>();
        Runnable render = () -> {
            InvitationSendModel.State value = model.state.getValue();
            if (value == null || activity.isFinishing() || activity.isDestroyed()) return;
            if (value.busy()) disable(content, overlay, controls);
            else { controls.forEach(View::setEnabled); controls.clear(); }
            overlay.setVisibility(value.busy() ? View.VISIBLE : View.GONE);
            overlay.bringToFront();
            if (!activity.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED) || !model.consume(value)) return;
            if (value.inviteId() != null) {
                InvitationDiagnostics.record(activity, value.tournamentId(), "created", "success", "none", "none");
                activity.startActivity(new Intent(activity, WaitingActivity.class).putExtra("inviteId", value.inviteId()));
            } else {
                InvitationDiagnostics.record(activity, value.tournamentId(), "failed", "failure", value.reason(), "none");
                Toast.makeText(activity, InvitationErrors.message(value.reason()), Toast.LENGTH_LONG).show();
            }
        };
        model.state.observe(activity, ignored -> render.run());
        activity.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onResume(LifecycleOwner owner) { render.run(); }
        });
    }
    private static void disable(View view, View overlay, Map<View, Boolean> controls) {
        if (view == overlay) return;
        if (view.isClickable()) { controls.putIfAbsent(view, view.isEnabled()); view.setEnabled(false); }
        if (view instanceof ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) disable(group.getChildAt(i), overlay, controls);
    }
    static void send(AppCompatActivity activity, String uid, String tournamentId, String matchPath) {
        if (model(activity).send(uid, tournamentId, matchPath)) InvitationDiagnostics.record(activity, tournamentId, "attempted", "submit", "none", "none");
    }
}
