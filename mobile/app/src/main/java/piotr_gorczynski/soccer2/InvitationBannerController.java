package piotr_gorczynski.soccer2;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** Owns one notification focus, its server subscription, request deadline and countdown. */
final class InvitationBannerController {
    enum Mode { HIDDEN, LOADING, PENDING, EXPIRED, UNAVAILABLE, ERROR }
    record Reply(String status, boolean sender, long expiresAt, long serverNow, String tournamentId) {}
    record State(Mode mode, String id, String tournamentId, long remaining, String reason) {}
    interface Stop { void close(); }
    interface Source {
        void fetch(String id, Consumer<Reply> success, Consumer<String> failure);
        Stop watch(String id, Consumer<String> serverStatus, Consumer<String> failure);
    }
    private final Source source;
    private final Consumer<State> render;
    private final Consumer<String> consumed;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final InvitationClock clock = new InvitationClock();
    private final Set<String> consumedIds = new LinkedHashSet<>();
    private final Set<String> expiredIds = new LinkedHashSet<>();
    private State state = new State(Mode.HIDDEN, null, null, 0, "none");
    private Stop subscription;
    private long generation, request;
    private boolean active;

    InvitationBannerController(Source source, Consumer<State> render, Consumer<String> consumed,
                               Collection<String> restoredConsumedIds) {
        this(source, render, consumed, restoredConsumedIds, java.util.List.of());
    }
    InvitationBannerController(Source source, Consumer<State> render, Consumer<String> consumed,
                               Collection<String> restoredConsumedIds, Collection<String> restoredExpiredIds) {
        this.source = source; this.render = render; this.consumed = consumed;
        if (restoredConsumedIds != null) restoredConsumedIds.stream().filter(InvitationBannerController::validId)
                .forEach(this::remember);
        if (restoredExpiredIds != null) restoredExpiredIds.stream().filter(InvitationBannerController::validId)
                .forEach(id -> rememberIn(expiredIds, id));
    }
    State state() { return state; }
    ArrayList<String> consumedIds() { return new ArrayList<>(consumedIds); }
    ArrayList<String> expiredIds() { return new ArrayList<>(expiredIds); }
    private static boolean validId(String id) { return id != null && id.matches("[A-Za-z0-9_-]{1,128}"); }
    private void emit(Mode mode, String id, String tournament, long remaining, String reason) {
        state = new State(mode, id, tournament, remaining, reason); render.accept(state);
    }
    private boolean current(long token) { return active && token == generation; }
    private void cancelWork() {
        request++;
        timer.removeCallbacksAndMessages(null);
        if (subscription != null) subscription.close();
        subscription = null;
    }
    void stop() { active = false; generation++; cancelWork(); }
    private void remember(String id) {
        rememberIn(consumedIds, id);
    }
    private static void rememberIn(Set<String> ids, String id) {
        ids.add(id);
        while (ids.size() > 32) ids.remove(ids.iterator().next());
    }
    void open(String id) {
        if (active && Objects.equals(state.id(), id)) return;
        stop();
        if (!validId(id) || consumedIds.contains(id)) {
            if (validId(id)) consumed.accept(id);
            emit(Mode.HIDDEN, null, null, 0, "none"); return;
        }
        if (expiredIds.contains(id)) { emit(Mode.EXPIRED, id, null, 0, "none"); return; }
        active = true;
        final long token = generation;
        emit(Mode.LOADING, id, null, 0, "none");
        try {
            Stop watch = source.watch(id, status -> {
                if (!current(token)) return;
                // Only authoritative terminal snapshots affect focus. Pending snapshots
                // cannot restart a clock or overrule an accepted/cancelled response.
                if (!"pending".equals(status)) terminal(status);
            }, reason -> {
                if (current(token)) error(reason);
            });
            if (current(token)) subscription = watch; else if (watch != null) watch.close();
            if (current(token) && state.mode() != Mode.ERROR) fetch(token);
        } catch (RuntimeException ignored) { if (current(token)) error("temporary_failure"); }
    }
    void retry() {
        if (state.mode() != Mode.ERROR) return;
        String id = state.id(); stop(); open(id);
    }
    private void fetch(long token) {
        timer.removeCallbacksAndMessages(null);
        final long read = ++request;
        String id = state.id();
        emit(Mode.LOADING, id, state.tournamentId(), 0, "none");
        timer.postDelayed(() -> {
            if (current(token) && read == request && state.mode() == Mode.LOADING) error("network");
        }, 30000);
        try {
            source.fetch(id, reply -> {
                if (!current(token) || read != request) return;
                timer.removeCallbacksAndMessages(null); request++;
                // Status takes precedence over the invitation's original deadline.
                if (!"pending".equals(reply.status())) { terminal(reply.status()); return; }
                if (reply.sender() || reply.expiresAt() <= 0 || reply.serverNow() <= 0) {
                    terminal("missing"); return;
                }
                if (reply.expiresAt() <= reply.serverNow()) { terminal("expired"); return; }
                clock.synchronize(reply.expiresAt(), reply.serverNow(), SystemClock.elapsedRealtime());
                emit(Mode.PENDING, id, reply.tournamentId(), clock.remaining(SystemClock.elapsedRealtime()), "none");
                timer.postDelayed(() -> tick(token), 1000);
            }, reason -> {
                if (current(token) && read == request) error(reason);
            });
        } catch (RuntimeException ignored) {
            if (current(token) && read == request) error("temporary_failure");
        }
    }
    private void tick(long token) {
        if (!current(token) || state.mode() != Mode.PENDING) return;
        long remaining = clock.remaining(SystemClock.elapsedRealtime());
        if (remaining == 0) {
            // Reconcile with the server: another session may already have accepted.
            // A local clock reaching zero must never turn an accepted invite into expired.
            fetch(token); return;
        }
        emit(Mode.PENDING, state.id(), state.tournamentId(), remaining, "none");
        timer.postDelayed(() -> tick(token), 1000);
    }
    private void error(String reason) {
        stop();
        emit(Mode.ERROR, state.id(), state.tournamentId(), 0, reason);
    }
    private void terminal(String status) {
        String id = state.id(); stop();
        if ("accepted".equals(status) || "cancelled".equals(status)) {
            remember(id); consumed.accept(id);
            emit(Mode.HIDDEN, null, null, 0, "none");
        } else {
            if ("expired".equals(status)) rememberIn(expiredIds, id);
            emit("expired".equals(status) ? Mode.EXPIRED : Mode.UNAVAILABLE, id, null, 0, "none");
        }
    }
    void accepted(String id) {
        // Successful acceptance is authoritative, even before a snapshot arrives.
        if (validId(id)) { remember(id); consumed.accept(id); }
        if (!Objects.equals(state.id(), id)) return;
        stop(); emit(Mode.HIDDEN, null, null, 0, "none");
    }
}
