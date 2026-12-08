package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import android.content.SharedPreferences;

public class InvitationsActivity extends BaseActivity {

    RecyclerView invitationsRecyclerView;
    private final java.util.Map<String, String> invitationTournaments = new java.util.HashMap<>();
    private final java.util.Set<String> viewedInvitations = new java.util.HashSet<>();
    PendingInviteAdapter pendingAdapter;
    RecyclerView.AdapterDataObserver pendingInvitesObserver;
    PastInviteAdapter pastAdapter;
    RecyclerView.AdapterDataObserver pastInvitesObserver;
    SectionHeaderAdapter pendingHeaderAdapter;
    SectionHeaderAdapter pastHeaderAdapter;
    EmptyStateAdapter pendingEmptyAdapter;
    EmptyStateAdapter pastEmptyAdapter;
    ConcatAdapter concatAdapter;

    FirebaseFirestore db;
    FirebaseAuth auth;
    private Set<String> friendUids = new HashSet<>();

    private ListenerRegistration invitesSub;   // keep handle so we can remove it later
    private ListenerRegistration pastInvitesSub;
    private final android.os.Handler invitationUiTimer = new android.os.Handler(android.os.Looper.getMainLooper());
    private InvitationBannerController invitationBanner;
    private String focusedInviteId;
    private boolean focusedValid, gameLaunching, bannerResumed;
    private final Set<String> acceptingInvitations = new HashSet<>();
    private View inviteSendingOverlay;

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        focusInvitationFromNotification();

    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return; // BaseActivity may have redirected to the existing age/access gate.
        bannerResumed = true;
        gameLaunching = false;
        focusInvitationFromNotification();

        SharedPreferences prefs = getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
        prefs.edit().putLong(MenuActivity.PREF_LAST_INVITES_SEEN_TIMESTAMP, System.currentTimeMillis()).apply();
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invitations);
        InvitationSending.attach(this);
        inviteSendingOverlay = findViewById(R.id.inviteSendingOverlay);
        TextView sendingMessage = inviteSendingOverlay.findViewById(R.id.game_loading_message);
        sendingMessage.setText(R.string.sending_invitation);
        sendingMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!InvitationSending.model(InvitationsActivity.this).state.getValue().busy()) finish();
            }
        });

        Toolbar toolbar = findViewById(R.id.invitations_toolbar);
        setSupportActionBar(toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setTitle(R.string.pending_game_invitations);

        invitationsRecyclerView = findViewById(R.id.invitationsRecyclerView);
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        invitationsRecyclerView.setLayoutManager(layoutManager);
        disableChangeAnimations(invitationsRecyclerView);

        pendingAdapter = new PendingInviteAdapter(this, this::acceptInvite);
        pastAdapter = new PastInviteAdapter(this, (uid, tournamentId, matchPath, tournamentName) -> sendInviteViaCF(uid, tournamentId, matchPath, tournamentName), this::addFriend);
        pastAdapter.setFriendUids(friendUids);

        pendingHeaderAdapter = new SectionHeaderAdapter(getString(R.string.pending_invites));
        pastHeaderAdapter = new SectionHeaderAdapter(getString(R.string.past_invites));
        pendingEmptyAdapter = new EmptyStateAdapter(getString(R.string.no_pending_invites));
        pastEmptyAdapter = new EmptyStateAdapter(getString(R.string.no_past_invites));
        pendingEmptyAdapter.setVisible(false);
        pastEmptyAdapter.setVisible(false);

        concatAdapter = new ConcatAdapter(
                pendingHeaderAdapter,
                pendingEmptyAdapter,
                pendingAdapter,
                pastHeaderAdapter,
                pastEmptyAdapter,
                pastAdapter
        );
        invitationsRecyclerView.setAdapter(concatAdapter);

        pendingInvitesObserver = new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                onPendingInvitesChanged();
            }

            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                onPendingInvitesChanged();
            }

            @Override
            public void onItemRangeRemoved(int positionStart, int itemCount) {
                onPendingInvitesChanged();
            }
        };
        pendingAdapter.registerAdapterDataObserver(pendingInvitesObserver);

        pastInvitesObserver = new RecyclerView.AdapterDataObserver() {
            @Override
            public void onChanged() {
                onPastInvitesChanged();
            }

            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                onPastInvitesChanged();
            }

            @Override
            public void onItemRangeRemoved(int positionStart, int itemCount) {
                onPastInvitesChanged();
            }
        };
        pastAdapter.registerAdapterDataObserver(pastInvitesObserver);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        listenForInvites();
        listenForPastInvites();
        loadFriends();
        findViewById(R.id.focusedInvitationStatus).setVisibility(View.GONE);
        invitationBanner = new InvitationBannerController(bannerSource(), this::renderInvitationBanner,
                this::consumeNotificationFocus,
                savedInstanceState == null ? null : savedInstanceState.getStringArrayList("consumedInvitationFocus"),
                savedInstanceState == null ? null : savedInstanceState.getStringArrayList("expiredInvitationFocus"));
        findViewById(R.id.focusedInvitationStatus).setOnClickListener(v -> invitationBanner.retry());
    }

    private void disableChangeAnimations(@NonNull RecyclerView recyclerView) {
        RecyclerView.ItemAnimator animator = recyclerView.getItemAnimator();
        if (animator instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) animator).setSupportsChangeAnimations(false);
        }

        // Recent RecyclerView versions can crash when animations are running while the
        // adapter dataset is invalidated and the view is being remeasured (see
        // DefaultItemAnimator#runPendingAnimations). Because InvitationsActivity updates the
        // lists by calling notifyDataSetChanged() followed by requestLayout(), it is safer to
        // disable the animator entirely so that RecyclerView never tries to operate on a null
        // ViewHolder during those layout passes.
        recyclerView.setItemAnimator(null);
    }

    // At the top of the class — keeps logcat tidy

    /**
     * Attempts to accept a pending invitation by calling the
     * Cloud Function `acceptInvite`.
     *
     * @param invitationId Firestore document ID of the invitation
     */
    private void acceptInvite(@NonNull String invitationId) {

        if (TextUtils.isEmpty(invitationId)) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": acceptInvite called with empty invitationId");
            Toast.makeText(this, getString(R.string.invitation_not_found), Toast.LENGTH_LONG).show();
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": User not signed-in");
            Toast.makeText(this, getString(R.string.must_log_in_to_accept_invites),
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (gameLaunching || !acceptingInvitations.add(invitationId)) return;
        invitationUiTimer.postDelayed(() -> {
            if (acceptingInvitations.remove(invitationId) && !gameLaunching && !isFinishing())
                Toast.makeText(this, R.string.invite_send_uncertain, Toast.LENGTH_LONG).show();
        }, 30000);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": Refreshing ID token…");
        user.getIdToken(/* forceRefresh = */ true)
                .addOnSuccessListener(this, tokenResult -> {
                    if (!acceptingInvitations.contains(invitationId)) return;
                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": Token refresh OK");

                    FirebaseFunctions functions = FirebaseFunctions.getInstance("us-central1");
                    Map<String, Object> data = Collections.singletonMap("invitationId", invitationId);

                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": Calling Cloud Function acceptInvite");
                    functions.getHttpsCallable("acceptInvite")
                            .call(data)

                            // ───────── success ─────────
                            .addOnSuccessListener(this, result -> {
                                if (!acceptingInvitations.remove(invitationId) || gameLaunching) return;
                                @SuppressWarnings("unchecked")
                                Map<String, Object> payload = (Map<String, Object>) result.getData();
                                String matchPath = payload != null ? (String) payload.get("matchPath") : null;

                                if (TextUtils.isEmpty(matchPath)) {
                                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": matchPath missing in response: " + payload);
                                    Toast.makeText(this, getString(R.string.invalid_response_from_server),
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }

                                Log.d("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": matchPath received: " + matchPath);
                                Toast.makeText(this, getString(R.string.invite_accepted_starting_game),
                                        Toast.LENGTH_SHORT).show();

                                SharedPreferences prefs =
                                        getSharedPreferences(LanguageManager.PREFS_FILE, MODE_PRIVATE);
                                String nickname = prefs.getString("nickname", "Player");

                                // Start game with matchPath, GameType 3, and local player nickname
                                if (invitationBanner != null) invitationBanner.accepted(invitationId);
                                gameLaunching = true;
                                InvitationDiagnostics.record(this, invitationTournaments.get(invitationId), "accepted", "success", "none", "list");
                                startActivity(new Intent(this, GameActivity.class)
                                        .putExtra("matchPath", matchPath)
                                        .putExtra("GameType", 3)
                                        .putExtra("localNickname", nickname));
                            })

                            // ───────── failure ─────────
                            .addOnFailureListener(this, e -> {
                                if (!acceptingInvitations.contains(invitationId)) return;
                                String reason = InvitationErrors.reason(e);
                                InvitationDiagnostics.record(this, invitationTournaments.get(invitationId), "failed", "failure", reason, "list");
                                Toast.makeText(this, InvitationErrors.message(reason), Toast.LENGTH_LONG).show();
                                acceptingInvitations.remove(invitationId);

                                /* ⬇️  remove the stale item locally so the list refreshes */
                                if (pendingAdapter != null && !java.util.Set.of("network", "timeout", "temporary_failure", "unknown").contains(reason)) {
                                    pendingAdapter.removeInviteById(invitationId);
                                    updatePendingInvitesEmptyState();
                                }
                            });

                })
                .addOnFailureListener(this, e -> {
                    acceptingInvitations.remove(invitationId);
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".acceptInvite" + ": Token refresh failed", e);
                    Toast.makeText(this, getString(R.string.authentication_error_try_again),
                            Toast.LENGTH_LONG).show();
                });
    }





    private void listenForInvites() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".listenForInvites: User not authenticated");
            finish();
            return;
        }
        String currentUserId = currentUser.getUid();

        // Remove previous subscription if exists
        if (invitesSub != null) {
            invitesSub.remove();
        }

        Query query = db.collection("invitations")
                .whereEqualTo("to", currentUserId)
                .whereEqualTo("status", "pending")
                .orderBy("expireAt");

        invitesSub = query.addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        if (pendingAdapter != null) {
                            pendingAdapter.clear();
                        }
                        pendingEmptyAdapter.setVisible(true);
                        logUiSnapshot("listenForInvites_error");
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".listenForInvites"
                                + ": Listen failed", e);
                        return;
                    }

                    List<DocumentSnapshot> pendingInvites = new ArrayList<>();

                    for (DocumentSnapshot doc : Objects.requireNonNull(querySnapshot)) {
                        // Expiration is authoritative on the server. A device clock
                        // must not hide a valid invitation. Acceptance validates TTL.
                        pendingInvites.add(doc);
                    }

                    if (pendingAdapter != null) {
                        pendingInvites.sort((left, right) -> {
                            Timestamp leftCreatedAt = left.getTimestamp("createdAt");
                            Timestamp rightCreatedAt = right.getTimestamp("createdAt");

                            long leftMillis = leftCreatedAt != null ? leftCreatedAt.toDate().getTime() : Long.MAX_VALUE;
                            long rightMillis = rightCreatedAt != null ? rightCreatedAt.toDate().getTime() : Long.MAX_VALUE;

                            return Long.compare(leftMillis, rightMillis);
                        });

                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForInvites: Showing " + pendingInvites.size() + " pending invites");
                        for (DocumentSnapshot invite : pendingInvites) {
                            Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForInvites: Pending invite ID: " + invite.getId());
                        }

                        pendingAdapter.setData(pendingInvites);
                        for (DocumentSnapshot item : pendingInvites) {
                            invitationTournaments.put(item.getId(), item.getString("tournamentId"));
                            if (viewedInvitations.add(item.getId())) InvitationDiagnostics.record(this, item.getString("tournamentId"), "viewed", "success", "none", "none");
                        }
                        scrollToFocusedInvitation();
                    }

                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForInvites: After setData, adapter reports " + pendingAdapter.getItemCount() + " items");

                    updatePendingInvitesEmptyState();
                    logUiSnapshot("listenForInvites_afterSetData");
                });
    }

    private void onPendingInvitesChanged() {
        updatePendingInvitesEmptyState();
        logUiSnapshot("pendingAdapterDataChanged");
    }

    private void updatePendingInvitesEmptyState() {
        if (pendingEmptyAdapter == null || pendingAdapter == null) {
            return;
        }

        boolean isEmpty = pendingAdapter.getItemCount() == 0;
        pendingEmptyAdapter.setVisible(isEmpty);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".updatePendingInvitesEmptyState: Empty message visible = " + isEmpty);
    }

    private void listenForPastInvites() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".listenForPastInvites: User not authenticated");
            finish();
            return;
        }
        String currentUserId = currentUser.getUid();

        // Remove previous subscription if exists
        if (pastInvitesSub != null) {
            pastInvitesSub.remove();
        }

        // Query without orderBy to avoid requiring complex composite index with whereIn
        // We'll sort the results client-side instead
        Query query = db.collection("invitations")
                .whereEqualTo("to", currentUserId)
                .whereIn("status", java.util.Arrays.asList("accepted", "cancelled", "expired"));

        pastInvitesSub = query.addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".listenForPastInvites: Listen failed", e);
                        pastAdapter.setData(Collections.emptyList());
                        pastEmptyAdapter.setVisible(true);
                        logUiSnapshot("listenForPastInvites_error");
                        return;
                    }

                    List<DocumentSnapshot> pastInvitesList = new ArrayList<>();
                    for (DocumentSnapshot doc : Objects.requireNonNull(querySnapshot)) {
                        pastInvitesList.add(doc);
                    }

                    // Sort by createdAt descending (newest first) - done client-side to avoid
                    // needing a complex composite index when using whereIn with orderBy
                    pastInvitesList.sort((left, right) -> {
                        Timestamp leftCreatedAt = left.getTimestamp("createdAt");
                        Timestamp rightCreatedAt = right.getTimestamp("createdAt");

                        // Use Long.MAX_VALUE for null timestamps to sort them at the end
                        long leftMillis = leftCreatedAt != null ? leftCreatedAt.toDate().getTime() : Long.MAX_VALUE;
                        long rightMillis = rightCreatedAt != null ? rightCreatedAt.toDate().getTime() : Long.MAX_VALUE;

                        // Descending order (newest first)
                        return Long.compare(rightMillis, leftMillis);
                    });

                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForPastInvites: Showing " + pastInvitesList.size() + " past invites");
                    for (DocumentSnapshot invite : pastInvitesList) {
                        Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForPastInvites: Past invite ID: " + invite.getId());
                    }

                    pastAdapter.setData(pastInvitesList);

                    Log.d("TAG_Soccer", getClass().getSimpleName() + ".listenForPastInvites: After setData, adapter reports " + pastAdapter.getItemCount() + " items");

                    updatePastInvitesEmptyState();
                    logUiSnapshot("listenForPastInvites_afterSetData");
                });
    }

    private void loadFriends() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.w("TAG_Soccer", getClass().getSimpleName() + ".loadFriends: User not signed-in");
            return;
        }

        db.collection("users")
                .document(currentUser.getUid())
                .collection("friends")
                .get()
                .addOnSuccessListener(snap -> {
                    Set<String> newFriendUids = new HashSet<>();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        newFriendUids.add(doc.getId());
                    }
                    friendUids = newFriendUids;
                    pastAdapter.setFriendUids(friendUids);
                })
                .addOnFailureListener(e -> {
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".loadFriends: Failed to load friends", e);
                    friendUids = new HashSet<>();
                    pastAdapter.setFriendUids(friendUids);
                });
    }

    private void onPastInvitesChanged() {
        updatePastInvitesEmptyState();
        logUiSnapshot("pastAdapterDataChanged");
    }

    private void updatePastInvitesEmptyState() {
        if (pastEmptyAdapter == null || pastAdapter == null) {
            return;
        }

        boolean isEmpty = pastAdapter.getItemCount() == 0;
        pastEmptyAdapter.setVisible(isEmpty);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".updatePastInvitesEmptyState: Empty message visible = " + isEmpty);
    }

    private void logUiSnapshot(@NonNull String source) {
        if (invitationsRecyclerView == null) {
            return;
        }

        invitationsRecyclerView.post(() -> {
            RecyclerView.LayoutManager layoutManager = invitationsRecyclerView.getLayoutManager();
            int childCount = invitationsRecyclerView.getChildCount();
            int totalItems = concatAdapter != null ? concatAdapter.getItemCount() : -1;

            int firstVisible = -1;
            int lastVisible = -1;
            if (layoutManager instanceof LinearLayoutManager linearLayoutManager) {
                firstVisible = linearLayoutManager.findFirstVisibleItemPosition();
                lastVisible = linearLayoutManager.findLastVisibleItemPosition();
            }

            Log.d("TAG_Soccer", getClass().getSimpleName() + "." + source
                    + ": RecyclerView childCount=" + childCount
                    + ", totalAdapterItems=" + totalItems
                    + ", firstVisible=" + firstVisible
                    + ", lastVisible=" + lastVisible);

            for (int i = 0; i < childCount; i++) {
                View child = invitationsRecyclerView.getChildAt(i);
                int adapterPosition = invitationsRecyclerView.getChildAdapterPosition(child);
                CharSequence summary = null;

                TextView header = child.findViewById(R.id.sectionTitle);
                if (header != null) {
                    summary = header.getText();
                } else {
                    TextView inviteTitle = child.findViewById(R.id.inviteReceivedAndStatus);
                    if (inviteTitle != null) {
                        summary = inviteTitle.getText();
                    } else {
                        TextView emptyMessage = child.findViewById(R.id.emptyMessage);
                        if (emptyMessage != null) {
                            summary = emptyMessage.getText();
                        }
                    }
                }

                Log.d("TAG_Soccer", getClass().getSimpleName() + "." + source
                        + ": child[" + i + "] adapterPos=" + adapterPosition
                        + (summary != null ? ", text=" + summary : ""));
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (invitationBanner != null) invitationBanner.stop();
        super.onDestroy();
        if (pendingAdapter != null && pendingInvitesObserver != null) {
            pendingAdapter.unregisterAdapterDataObserver(pendingInvitesObserver);
        }
        if (pendingAdapter != null) {
            pendingAdapter.removePresenceSubscriptions();
        }
        if (pastAdapter != null && pastInvitesObserver != null) {
            pastAdapter.unregisterAdapterDataObserver(pastInvitesObserver);
        }
        if (invitesSub != null) {
            invitesSub.remove();
        }
        if (pastInvitesSub != null) {
            pastInvitesSub.remove();
        }
    }

    private void addFriend(@NonNull String targetUid) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.e("TAG_Soccer", getClass().getSimpleName() + ".addFriend: User not signed-in");
            Toast.makeText(this, R.string.must_log_in_to_accept_invites, Toast.LENGTH_SHORT).show();
            return;
        }

        if (friendUids.contains(targetUid)) {
            Toast.makeText(this, R.string.already_friends, Toast.LENGTH_SHORT).show();
            return;
        }

        sendAddFriendViaCF(currentUser.getUid(), targetUid);
    }

    private void sendAddFriendViaCF(@NonNull String userId, @NonNull String friendId) {
        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("friendId", friendId);

        FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("addFriend")
                .call(data)
                .addOnSuccessListener(res -> {
                    Toast.makeText(this, R.string.friend_added, Toast.LENGTH_SHORT).show();
                    friendUids.add(friendId);
                    pastAdapter.addFriendUid(friendId);
                })
                .addOnFailureListener(e -> {
                    String text = SafeStringFormatter.safeGetString(this, R.string.failed_to_add_friend);
                    if (e instanceof FirebaseFunctionsException ffe) {
                        String reason = ffe.getMessage();
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".addFriend: addFriend failed: " + reason, ffe);
                        if (reason != null && !reason.isEmpty()) {
                            text = SafeStringFormatter.safeGetString(this, R.string.failed_to_add_friend_reason, reason);
                        }
                    } else {
                        Log.e("TAG_Soccer", getClass().getSimpleName() + ".addFriend: addFriend failed", e);
                    }
                    Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
                });
    }

    private void sendInviteViaCF(@NonNull String targetUid, String tournamentId, String matchPath, String tournamentName) {
        InvitationSending.send(this, targetUid, tournamentId, matchPath);
    }
    @Override
    public boolean onSupportNavigateUp() {
        if (InvitationSending.model(this).state.getValue().busy()) return true;
        finish();
        return true;
    }

    protected InvitationBannerController.Source bannerSource() {
        return new InvitationBannerController.Source() {
            @Override public void fetch(String id, java.util.function.Consumer<InvitationBannerController.Reply> success,
                                        java.util.function.Consumer<String> failure) {
                String session = auth.getUid();
                FirebaseFunctions.getInstance("us-central1").getHttpsCallable("getInvitationStatus")
                    .call(Map.of("invitationId", id)).addOnCompleteListener(task -> {
                        if (!Objects.equals(session, auth.getUid())) { failure.accept("authentication_required"); return; }
                        if (!task.isSuccessful()) { failure.accept(InvitationErrors.reason(task.getException())); return; }
                        if (task.getResult() == null || !(task.getResult().getData() instanceof Map<?, ?> data)
                                || !(data.get("status") instanceof String status) || !(data.get("isSender") instanceof Boolean sender)) {
                            failure.accept("invalid_invitation"); return;
                        }
                        success.accept(new InvitationBannerController.Reply(status, sender,
                                data.get("expireAtMs") instanceof Number n ? n.longValue() : 0,
                                data.get("serverNowMs") instanceof Number n ? n.longValue() : 0,
                                data.get("tournamentId") instanceof String t ? t : null));
                    });
            }
            @Override public InvitationBannerController.Stop watch(String id, java.util.function.Consumer<String> status,
                                                                   java.util.function.Consumer<String> failure) {
                String session = auth.getUid();
                ListenerRegistration subscription = db.collection("invitations").document(id).addSnapshotListener((doc, error) -> {
                    if (!Objects.equals(session, auth.getUid())) { failure.accept("authentication_required"); return; }
                    if (error != null) {
                        failure.accept(error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                                ? "not_invitation_party" : "network"); return;
                    }
                    if (doc == null || doc.getMetadata().isFromCache() || doc.getMetadata().hasPendingWrites()) return;
                    status.accept(doc.exists() ? doc.getString("status") : "missing");
                });
                return subscription::remove;
            }
        };
    }
    private void consumeNotificationFocus(String id) {
        if (id == null || !id.equals(getIntent().getStringExtra("inviteId"))) return;
        getIntent().removeExtra("inviteId");
        getIntent().removeExtra("fromNickname");
        getIntent().removeExtra("invitationSource");
        if (getIntent().getData() != null && "soccer-invitation".equals(getIntent().getData().getScheme())) getIntent().setData(null);
    }
    private void focusInvitationFromNotification() {
        if (invitationBanner == null || !bannerResumed) return;
        invitationBanner.open(getIntent().getStringExtra("inviteId"));
    }
    private void renderInvitationBanner(InvitationBannerController.State state) {
        if (isFinishing() || isDestroyed()) return;
        boolean newFocus = !focusedValid || !Objects.equals(focusedInviteId, state.id());
        focusedValid = state.mode() == InvitationBannerController.Mode.PENDING;
        focusedInviteId = focusedValid ? state.id() : null;
        TextView banner = findViewById(R.id.focusedInvitationStatus);
        banner.setVisibility(state.mode() == InvitationBannerController.Mode.HIDDEN ? View.GONE : View.VISIBLE);
        switch (state.mode()) {
            case LOADING -> banner.setText(R.string.menu_loading_message);
            case EXPIRED -> banner.setText(R.string.invite_expired);
            case UNAVAILABLE -> banner.setText(R.string.invite_no_longer_available);
            case ERROR -> banner.setText(InvitationErrors.message(state.reason()));
            case PENDING -> {
                String nickname = getIntent().getStringExtra("fromNickname");
                banner.setText(getString(R.string.invite_from_format, nickname == null ? getString(R.string.player_label) : nickname)
                        + " • " + InvitationClock.format(state.remaining()));
                if (newFocus) {
                    pendingAdapter.focus(state.id()); scrollToFocusedInvitation();
                    InvitationDiagnostics.record(this, state.tournamentId(), "opened", "shown", "none", "notification");
                }
            }
            case HIDDEN -> { }
        }
        if (!focusedValid) pendingAdapter.focus(null);
    }
    @Override protected void onSaveInstanceState(@NonNull Bundle out) {
        if (invitationBanner != null) {
            out.putStringArrayList("consumedInvitationFocus", invitationBanner.consumedIds());
            out.putStringArrayList("expiredInvitationFocus", invitationBanner.expiredIds());
        }
        super.onSaveInstanceState(out);
    }
    private void scrollToFocusedInvitation() {
        if (!focusedValid || focusedInviteId == null || pendingAdapter == null || concatAdapter == null) return;
        int position = pendingAdapter.positionOf(focusedInviteId);
        if (position < 0) return;
        int offset = 0;
        for (RecyclerView.Adapter<?> adapter : concatAdapter.getAdapters()) {
            if (adapter == pendingAdapter) break;
            offset += adapter.getItemCount();
        }
        invitationsRecyclerView.scrollToPosition(offset + position);
    }
    @Override protected void onPause() {
        bannerResumed = false;
        if (invitationBanner != null) invitationBanner.stop();
        focusedValid = false;
        invitationUiTimer.removeCallbacksAndMessages(null);
        acceptingInvitations.clear();
        super.onPause();
    }

}
