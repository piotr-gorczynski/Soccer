package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import android.view.View;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import android.content.Context;

public class MatchAdapter
        extends RecyclerView.Adapter<MatchAdapter.VH> {
    private final Context context;

    public static class VH extends RecyclerView.ViewHolder {
         final TextView opponent, presence, status, availability;
         final Button inviteBtn;
         final TextView inviteStats;

        // Cached for click handling
        DocumentSnapshot snap;
        String           oppUid;

         VH(View v) {
            super(v);
            opponent = v.findViewById(R.id.opponent);
            presence = v.findViewById(R.id.presence);
            status   = v.findViewById(R.id.status);
            availability = v.findViewById(R.id.inviteAvailability);
            inviteBtn = v.findViewById(R.id.inviteBtn);
            inviteStats = v.findViewById(R.id.inviteStats);
         }
    }

    /* ───── caches ───── */
    private final Map<String,com.google.firebase.firestore.ListenerRegistration> nameListeners = new HashMap<>();
    private final Map<String,String>  nickCache     = new HashMap<>();
    private final Map<String,String>  presCache     = new HashMap<>();       // uid → "online|active|offline"

    private final Map<String, Long> hbCache = new HashMap<>();   // heartbeat cache
    private final Map<String,String> inviteStatsCache = new HashMap<>();
    @SuppressWarnings("ClassCanBeRecord")
    private static final class RtdbSub {
        final DatabaseReference ref;
        final ValueEventListener l;
        RtdbSub(DatabaseReference ref, ValueEventListener l) {
            this.ref = ref; this.l = l;
        }
    }
    private final Map<String,RtdbSub> presSubs = new HashMap<>();

    private final List<DocumentSnapshot> matches = new ArrayList<>();
    private final String myUid;

    private final String tournamentId;
    private String tournamentName;
    private boolean showOutcome = false;
    private final Map<String, Boolean> pushAvailable = new HashMap<>();
    private final Map<String, Boolean> unavailable = new HashMap<>();

    /** return position of the doc that already has this ID, or -1 if none */
    private int indexForId(@NonNull String docId) {
        for (int i = 0; i < matches.size(); i++) {
            if (docId.equals(matches.get(i).getId())) return i;
        }
        return -1;
    }
    MatchAdapter(@NonNull Context context,
                 @NonNull String  myUid,
                 @NonNull String  tournamentId) {
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".<init>: Constructor stared...");
        this.context       = context;
        this.myUid         = myUid;
        this.tournamentId  = Objects.requireNonNull(tournamentId,
                "tournamentId must not be null");
        setHasStableIds(true);   // ✅ tell RecyclerView this adapter uses stable IDs
    }

    void setShowOutcome(boolean value) {
        this.showOutcome = value;
    }

    void setTournamentName(String name) {
        this.tournamentName = name;
    }

    @Override
    public long getItemId(int position) {
        // For Firestore: each match doc ID is already unique.
        // Turn it into a positive 64-bit value:
        return matches.get(position).getId().hashCode() & 0xffffffffL;
    }

    /* helper inside MatchAdapter ----------------------------------------- */
    private int indexForUid(@NonNull String uid) {
        for (int i = 0; i < matches.size(); i++) {
            DocumentSnapshot m = matches.get(i);
            String player0 = m.getString("player0"), player1 = m.getString("player1");
            if (uid.equals(player0) || uid.equals(player1)) return i;
        }
        return RecyclerView.NO_POSITION;
    }

    @Override
    public @NonNull VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_match, parent, false);
        VH h = new VH(view);

        // ✅ Set listener once
        h.inviteBtn.setOnClickListener(v -> {
            int position = h.getBindingAdapterPosition();
            DocumentSnapshot match = h.snap;
            if (match == null && position != RecyclerView.NO_POSITION) match = matches.get(position);
            if (match == null || !(context instanceof androidx.appcompat.app.AppCompatActivity activity)) return;
            String opponent = myUid.equals(match.getString("player0")) ? match.getString("player1") : match.getString("player0");
            if (!InvitationAvailability.canInvite(match.getString("status"), presCache.get(opponent),
                    Boolean.TRUE.equals(pushAvailable.get(opponent)), Boolean.TRUE.equals(unavailable.get(opponent)))) {
                bindAvailability(h, match.getString("status"), presCache.get(opponent));
                return;
            }
            InvitationSending.send(activity, opponent, tournamentId, match.getReference().getPath());
        });

        return h;
    }


    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        DocumentSnapshot m = matches.get(pos);
        h.snap   = m;                                       // 🆕 keep current doc
        h.oppUid = myUid.equals(m.getString("player0"))
                ? m.getString("player1")
                : m.getString("player0");


        String player0 = m.getString("player0");
        String player1 = m.getString("player1");
        String oppUid = myUid.equals(player0) ? player1 : player0;

        /* ----------- nickname lookup ----------- */
        String nick = nickCache.get(oppUid);
        if (!nameListeners.containsKey(oppUid)) {
            h.opponent.setText(nick != null ? nick : context.getString(R.string.menu_loading_message));

            nameListeners.put(oppUid, FirebaseFirestore.getInstance().collection("users").document(oppUid)
                    .addSnapshotListener((d, error) -> {
                        pushAvailable.put(oppUid, error == null && d != null && d.exists()
                                && InvitationAvailability.pushAvailable(d.getString("fcmInstallationId"),
                                d.getString("fcmToken"), d.getString("fcmErrorType")));
                        unavailable.put(oppUid, error == null && d != null && (!d.exists() || Boolean.TRUE.equals(d.get("accountDeleted"))));
                        String n = error != null || d == null
                                ? null : UserDisplayName.from(d);
                        if (n == null || n.trim().isEmpty()) n = context.getString(R.string.player_label);

                        nickCache.put(oppUid, n);
                        int idx = indexForUid(oppUid);          // or use the doc-id instead of UID
                        if (idx != RecyclerView.NO_POSITION) {
                            notifyItemChanged(idx, "nickname");             // refresh the *right* row
                        }
                    }));
        } else {
            h.opponent.setText(nick != null ? nick : context.getString(R.string.menu_loading_message));
        }

        /* ---------- PRESENCE (now from RTDB) ---------- */
        subscribeToPresence(oppUid);
        String pState = presCache.get(oppUid);
        if (pState == null) {
            h.presence.setText(context.getString(R.string.menu_loading_message));                // quick placeholder

        } else {                                    // we already have cached data
            String label;
            int colour = switch (pState) {
                case "online" -> {
                    label  = context.getString(R.string.presence_online);
                    yield ContextCompat.getColor(
                            h.itemView.getContext(), R.color.colorGreenDark);
                }
                case "active" -> {
                    Long cached = hbCache.get(oppUid);   // may be null
                    long lastHb = cached != null ? cached : 0L;
                    label = presenceLabel("active", lastHb);
                    yield ContextCompat.getColor(
                            h.itemView.getContext(), R.color.colorGreenDark);
                }
                default -> {
                    label  = presenceLabel(pState, 0L);
                    yield ContextCompat.getColor(
                            h.itemView.getContext(), R.color.colorGrey);
                }
            };

            h.presence.setText(label);
            h.presence.setTextColor(colour);
        }

        /* ----------- status label ----------- */
        String st = m.getString("status");          // scheduled | playing | completed

        String statusLabel = st;
        if (showOutcome && "completed".equals(st)) {
            String winner = m.getString("winner");
            if (winner != null) {
                statusLabel = winner.equals(myUid)
                        ? context.getString(R.string.match_completed_win)
                        : context.getString(R.string.match_completed_lose);
            }
        }

        h.status.setText(statusLabel);

        int colour = switch (Objects.requireNonNull(st)) {
            case "active", "playing"   -> ContextCompat.getColor(
                    h.itemView.getContext(), R.color.colorAccent);
            case "done", "completed" -> ContextCompat.getColor(
                    h.itemView.getContext(), R.color.colorGrey);
            default          -> ContextCompat.getColor(
                    h.itemView.getContext(), R.color.colorGreenDark);
        };
        h.status.setTextColor(colour);

        /* ----------- invitation statistics ----------- */
        String cachedStats = inviteStatsCache.get(oppUid);
        if (cachedStats == null) {
            h.inviteStats.setText(context.getString(R.string.loading_invite_stats));
            fetchInviteStats(oppUid, h);
        } else {
            h.inviteStats.setText(cachedStats);
        }
        

        // Determine button visibility
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".onBindViewHolder"
                + ": inviteBtn visibility logic: st=" + st + ", pState=" + pState);

        bindAvailability(h, st, pState);

    }

    @Override
    public void onBindViewHolder(@NonNull VH h,
                                 int position,
                                 @NonNull List<Object> payloads) {

        if (!payloads.isEmpty()) {
            // RecyclerView may merge independent asynchronous updates into one bind.
            for (Object tag : payloads) {

                // --- presence only ---
                if ("presence".equals(tag)) {
                    // ---- inside the payload branch for "presence" ----
                    String pState = Objects.requireNonNullElse(
                            presCache.get(h.oppUid),        // may be null
                            "offline");                     // safe fallback

                    long lastHb = 0L;
                    Long boxed   = hbCache.get(h.oppUid);   // could be null
                    if (boxed != null) lastHb = boxed;

                    // build label / colour safely
                    String label;
                    int colour = switch (pState) {
                        case "online"  -> {
                            label = context.getString(R.string.presence_online);
                            yield ContextCompat.getColor(
                                    h.itemView.getContext(), R.color.colorGreenDark);
                        }
                        case "active"  -> {
                            label = presenceLabel("active", lastHb);
                            yield ContextCompat.getColor(
                                    h.itemView.getContext(), R.color.colorGreenDark);
                        }
                        default        -> {
                            label = presenceLabel(pState, 0L);
                            yield ContextCompat.getColor(
                                    h.itemView.getContext(), R.color.colorGrey);
                        }
                    };
                    h.presence.setText(label);
                    h.presence.setTextColor(colour);

                    // 🧠 Also update invite button visibility here!
                    String status = (h.snap == null ? null : h.snap.getString("status"));
                    bindAvailability(h, status, pState);
                    continue;
                }

                // --- nickname only (optional) ---
                if ("nickname".equals(tag)) {
                    String nick = nickCache.get(h.oppUid);
                    h.opponent.setText(nick != null ? nick
                            : context.getString(R.string.player_label));
                    bindAvailability(h, (h.snap == null ? null : h.snap.getString("status")), presCache.get(h.oppUid));
                    continue;
                }

                // --- inviteStats only ---
                if ("inviteStats".equals(tag)) {
                    String stats = inviteStatsCache.get(h.oppUid);
                    if (stats != null) h.inviteStats.setText(stats);
                    continue;
                }
                onBindViewHolder(h, position);
                return;
            }
            return;
        }

        // No payload (or unknown) → do the full bind
        super.onBindViewHolder(h, position, payloads);
    }

    @Override public int getItemCount() { return matches.size(); }

    /* public helpers for the listener */
    void add(int incomingIdx, @NonNull DocumentSnapshot d) {
        int currentPos = indexForId(d.getId());

        if (currentPos != -1) {                     // ← already in the list
            if (currentPos == incomingIdx) {        // position unchanged
                set(currentPos, d);                 // just refresh row
            } else {                                // position changed → move it
                move(currentPos, incomingIdx, d);
            }
            return;                                 // ✅ no duplicate inserted
        }

        // truly new document
        matches.add(incomingIdx, d);
        notifyItemInserted(incomingIdx);
    }
    void set(int idx, DocumentSnapshot d){
        matches.set(idx, d);
        notifyItemChanged(idx);
        Log.d("TAG_Soccer", getClass().getSimpleName() + ".set"
                + ": 📌 notifyItemChanged(" + idx + ") triggered from nickname or presence update");
    }
    void move(int o,int n,DocumentSnapshot d){
        matches.remove(o); matches.add(n,d); notifyItemMoved(o,n); }
    void remove(int idx){ matches.remove(idx); notifyItemRemoved(idx); }

    /**
     * Drop the cached invite stats for a specific opponent and force a full rebind of the row.
     * This ensures fresh data is fetched from Firestore the next time it is bound.
     */
    void invalidateInviteStatsFor(@NonNull String oppUid) {
        inviteStatsCache.remove(oppUid);
        int idx = indexForUid(oppUid);
        if (idx != RecyclerView.NO_POSITION) {
            notifyItemChanged(idx);
        }
    }

    void refreshAfterResume() {
        // Keep the last known label while resumed rows resubscribe to RTDB.
        unsubscribeFromPresence();
        inviteStatsCache.clear();
        notifyDataSetChanged();
    }

    private boolean isCurrentPresenceListener(String uid, ValueEventListener listener) {
        RtdbSub subscription = presSubs.get(uid);
        return subscription != null && subscription.l == listener;
    }

    private void unsubscribeFromPresence() {
        for (RtdbSub sub : presSubs.values()) {
            sub.ref.removeEventListener(sub.l);
        }
        presSubs.clear();
    }

    @Override public void onDetachedFromRecyclerView(@NonNull RecyclerView rv) {
        super.onDetachedFromRecyclerView(rv);
        unsubscribeFromPresence();
        for (com.google.firebase.firestore.ListenerRegistration listener : nameListeners.values()) listener.remove();
        nameListeners.clear();
        nickCache.clear();
        pushAvailable.clear();
        unavailable.clear();
        presCache.clear();
        hbCache.clear();
    }

    private void fetchInviteStats(@NonNull String targetUid, @NonNull VH h) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        // Query for invites sent FROM current user TO opponent in this tournament
        db.collection("invitations")
                .whereEqualTo("from", myUid)
                .whereEqualTo("to", targetUid)
                .whereEqualTo("tournamentId", tournamentId)
                .get()
                .addOnSuccessListener(sentSnapshot -> {
                    int totalSent = sentSnapshot.size();
                    int totalSentAccepted = 0;
                    
                    for (DocumentSnapshot doc : sentSnapshot) {
                        String status = doc.getString("status");
                        if ("accepted".equals(status)) {
                            totalSentAccepted++;
                        }
                    }
                    
                    // Now query for received invites
                    final int finalTotalSent = totalSent;
                    final int finalTotalSentAccepted = totalSentAccepted;
                    
                    db.collection("invitations")
                            .whereEqualTo("from", targetUid)
                            .whereEqualTo("to", myUid)
                            .whereEqualTo("tournamentId", tournamentId)
                            .get()
                            .addOnSuccessListener(receivedSnapshot -> {
                                int totalReceived = receivedSnapshot.size();
                                int totalReceivedAccepted = 0;
                                
                                for (DocumentSnapshot doc : receivedSnapshot) {
                                    String status = doc.getString("status");
                                    if ("accepted".equals(status)) {
                                        totalReceivedAccepted++;
                                    }
                                }
                                
                                // Format: Sent: X (accepted: Y) | Received: Z (accepted: W)
                                String statsText = SafeStringFormatter.safeGetString(context, R.string.invite_stats_format, 
                                        finalTotalSent, finalTotalSentAccepted, totalReceived, totalReceivedAccepted);
                                inviteStatsCache.put(targetUid, statsText);
                                
                                int idx = indexForUid(targetUid);
                                if (idx != RecyclerView.NO_POSITION) {
                                    notifyItemChanged(idx, "inviteStats");
                                }
                            })
                            .addOnFailureListener(e -> {
                                // Fallback: show sent stats only
                                String statsText = SafeStringFormatter.safeGetString(context, R.string.invite_stats_format, 
                                        finalTotalSent, finalTotalSentAccepted, 0, 0);
                                inviteStatsCache.put(targetUid, statsText);
                                
                                int idx = indexForUid(targetUid);
                                if (idx != RecyclerView.NO_POSITION) {
                                    notifyItemChanged(idx, "inviteStats");
                                }
                                Log.e("TAG_Soccer", getClass().getSimpleName() + ".fetchInviteStats: Failed to fetch received invites", e);
                            });
                })
                .addOnFailureListener(e -> {
                    String errorText = SafeStringFormatter.safeGetString(context, R.string.invite_stats_format, 0, 0, 0, 0);
                    inviteStatsCache.put(targetUid, errorText);
                    
                    int idx = indexForUid(targetUid);
                    if (idx != RecyclerView.NO_POSITION) {
                        notifyItemChanged(idx, "inviteStats");
                    }
                    Log.e("TAG_Soccer", getClass().getSimpleName() + ".fetchInviteStats: Failed to fetch sent invites", e);
                });
    }

    private void bindAvailability(VH holder, String status, String presence) {
        boolean blocked = Boolean.TRUE.equals(unavailable.get(holder.oppUid));
        int explanation = InvitationAvailability.explanation(status, presence, Boolean.TRUE.equals(pushAvailable.get(holder.oppUid)), blocked);
        holder.inviteBtn.setVisibility(View.VISIBLE);
        holder.inviteBtn.setEnabled(InvitationAvailability.canInvite(status, presence, Boolean.TRUE.equals(pushAvailable.get(holder.oppUid)), blocked));
        if (holder.availability != null) {
            holder.availability.setText(explanation);
            holder.availability.setVisibility(View.VISIBLE);
        }
    }

    private void subscribeToPresence(String oppUid) {
        if (presSubs.containsKey(oppUid)) return;
        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("status").child(Objects.requireNonNull(oppUid));

        // one ValueEventListener per UID
        ValueEventListener l = new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snap) {
                if (!isCurrentPresenceListener(oppUid, this)) return;
                String stateStr   = snap.child("state").getValue(String.class);
                Long   lastHbBox  = snap.child("last_heartbeat").getValue(Long.class);
                long   lastHb     = usableHeartbeat(lastHbBox) ? lastHbBox : 0L;

                String state = "offline";
                if ("online".equals(stateStr)) {
                    state = "online";
                } else if (lastHb > 0L) {
                    state = "active";
                }

                presCache.put(oppUid, state);
                hbCache.put(oppUid, lastHb);    // for “Last seen …”

                int idx = indexForUid(oppUid);
                if (idx != RecyclerView.NO_POSITION) {
                    notifyItemChanged(idx, "presence");   // 🔄 partial update
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError e) {
                if (!isCurrentPresenceListener(oppUid, this)) return;
                handlePresenceReadFailure(oppUid);
                Log.w("TAG_Soccer", "Tournament presence read cancelled; code=" + e.getCode());
            }
        };

        presSubs.put(oppUid, new RtdbSub(ref, l));
        ref.addValueEventListener(l);
    }

    private void handlePresenceReadFailure(String uid) {
        presCache.put(uid, "unknown");
        hbCache.remove(uid);
        int idx = indexForUid(uid);
        if (idx != RecyclerView.NO_POSITION) notifyItemChanged(idx, "presence");
    }

    static boolean usableHeartbeat(Long timestamp) {
        return timestamp != null && timestamp > 0 && timestamp <= System.currentTimeMillis();
    }

    private String presenceLabel(String state, long heartbeat) {
        if ("active".equals(state)) {
            return usableHeartbeat(heartbeat)
                    ? context.getString(R.string.presence_last_seen, englishRelative(heartbeat))
                    : context.getString(R.string.presence_unavailable);
        }
        return context.getString("unknown".equals(state)
                ? R.string.presence_unavailable : R.string.presence_offline);
    }

    /** English relative time: "just now", "4 mins ago", "2 h ago", "yesterday", "5 days ago". */
    static String englishRelative(long eventTimeMillis) {
        long diff = System.currentTimeMillis() - eventTimeMillis;

        final long MIN  = 60_000L;
        final long HOUR = 60 * MIN;
        final long DAY  = 24 * HOUR;

        if (diff < MIN)  return "just now";

        if (diff < HOUR) {
            long m = diff / MIN;
            return m + " min" + (m == 1 ? "" : "s") + " ago";
        }

        if (diff < DAY) {
            long h = diff / HOUR;
            return h + " h ago";
        }

        if (diff < 2 * DAY) return "yesterday";

        long d = diff / DAY;          // diff ≥ 2 days  ⇒  d ≥ 2
        return d + " days ago";
    }
}

