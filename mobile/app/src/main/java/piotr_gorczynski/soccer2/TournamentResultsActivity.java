package piotr_gorczynski.soccer2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import java.util.Objects;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.functions.FirebaseFunctions;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TournamentResultsActivity extends BaseActivity {
    static final String EXTRA_PARTICIPANTS_ONLY = "participantsOnly";
    private boolean participantsOnly;
    private com.google.firebase.firestore.ListenerRegistration profileNamesListener;

    private StandingsAdapter adapter;
    private RecyclerView standingsList;
    private final List<StandingEntry> standings = new ArrayList<>();
    private final List<String> payoutMethodCodes = new ArrayList<>();
    private LinearLayout paymentDetailsPanel;
    private Spinner paymentMethodSpinner;
    private EditText paymentAccountNumber;
    private EditText paymentFirstName;
    private EditText paymentLastName;
    private ListenerRegistration recipientListener;
    private Map<String, Object> privateRecipientInfo;
    private TextView paymentPrizeSummary;
    private TextView paymentTieSummary;
    private TextView paymentDetailsStatus;
    private TextView paymentIssueMessage;
    private TextView paymentTransferDetails;
    private Button savePaymentDetailsButton;
    private Button reportPaymentProblemButton;
    private LinearLayout paymentSupportTicketsContainer;
    private DocumentSnapshot winnerPayment;
    private DocumentSnapshot winnerTournament;
    private ListenerRegistration paymentListener;
    private ListenerRegistration supportTicketListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        participantsOnly = getIntent().getBooleanExtra(EXTRA_PARTICIPANTS_ONLY, false);
        setContentView(R.layout.activity_tournament_results);
        PrivacyPolicyLinks.bind(this, R.id.payoutPrivacyLink);

        Toolbar toolbar = findViewById(R.id.results_toolbar);
        setSupportActionBar(toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);

        standingsList = findViewById(R.id.standingsList);
        standingsList.setLayoutManager(new LinearLayoutManager(this));

        adapter = new StandingsAdapter(standings, participantsOnly);
        standingsList.setAdapter(adapter);

        paymentDetailsPanel = findViewById(R.id.paymentDetailsPanel);
        paymentMethodSpinner = findViewById(R.id.paymentMethodSpinner);
        paymentAccountNumber = findViewById(R.id.paymentAccountNumber);
        paymentFirstName = findViewById(R.id.paymentFirstName);
        paymentLastName = findViewById(R.id.paymentLastName);
        paymentPrizeSummary = findViewById(R.id.paymentPrizeSummary);
        paymentTieSummary = findViewById(R.id.paymentTieSummary);
        paymentDetailsStatus = findViewById(R.id.paymentDetailsStatus);
        paymentIssueMessage = findViewById(R.id.paymentIssueMessage);
        paymentTransferDetails = findViewById(R.id.paymentTransferDetails);
        savePaymentDetailsButton = findViewById(R.id.savePaymentDetailsButton);
        reportPaymentProblemButton = findViewById(R.id.reportPaymentProblemButton);
        paymentSupportTicketsContainer = findViewById(R.id.paymentSupportTicketsContainer);

        if (isPrizeDetailsOnly()) {
            standingsList.setVisibility(View.GONE);
            String paymentId = getIntent().getStringExtra("paymentId");
            if (TextUtils.isEmpty(paymentId)) {
                finish();
                return;
            }
            loadPrizePayment(paymentId);
        } else {
            String tid = getIntent().getStringExtra("tournamentId");
            if (tid != null) loadTournament(tid);
        }
    }

    protected boolean isPrizeDetailsOnly() {
        return false;
    }

    @Override protected void onStart() {
        super.onStart();
        if (adapter != null) adapter.setPresenceActive(true);
    }

    @Override protected void onStop() {
        if (adapter != null) adapter.setPresenceActive(false);
        super.onStop();
    }

    private void loadPrizePayment(String paymentId) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (paymentListener != null) paymentListener.remove();
        paymentListener = db.collection("payments").document(paymentId)
                .addSnapshotListener((payment, error) -> {
                    if (error != null || payment == null || !payment.exists()) {
                        paymentDetailsPanel.setVisibility(View.GONE);
                        return;
                    }
                    winnerPayment = payment;
                    listenForRecipientDetails();
                    listenForSupportTickets(payment.getId(),
                            FirebaseAuth.getInstance().getCurrentUser().getUid());
                    String tournamentId = payment.getString("tournamentId");
                    if (TextUtils.isEmpty(tournamentId)) return;
                    db.collection("tournaments").document(tournamentId).get()
                            .addOnSuccessListener(tournament -> {
                                if (!tournament.exists()) return;
                                String name = tournament.getString("name");
                                winnerTournament = tournament;
                                Objects.requireNonNull(getSupportActionBar()).setTitle(
                                        TextUtils.isEmpty(name) ? getString(R.string.my_prizes) : name);
                                String regulationId = tournament.getString("regulation");
                                if (TextUtils.isEmpty(regulationId)) return;
                                db.collection("regulations").document(regulationId).get()
                                        .addOnSuccessListener(this::showPaymentDetailsForm)
                                        .addOnFailureListener(regulationError ->
                                                paymentDetailsPanel.setVisibility(View.GONE));
                            });
                });
    }
    @SuppressLint("NotifyDataSetChanged")
    private void loadTournament(String tid) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (participantsOnly) {
            TextView status = findViewById(R.id.participantsStatus);
            status.setVisibility(View.VISIBLE);
            status.setText(R.string.menu_loading_message);
        }

        db.collection("tournaments").document(tid).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) return;
                    Objects.requireNonNull(getSupportActionBar())
                            .setTitle(doc.getString("name"));
                    winnerTournament = doc;
                    if (!participantsOnly) loadWinnerPayment(tid, doc.getString("regulation"));
                });

        // Step 1: fetch all participants
        db.collection("tournaments").document(tid)
                .collection("participants").get()
                .addOnSuccessListener(partSnap -> {

                    Map<String, StandingEntry> scoreMap = new java.util.HashMap<>();
                    for (DocumentSnapshot part : partSnap) {
                        scoreMap.put(part.getId(), new StandingEntry(part.getId()));
                    }

                    if (participantsOnly) {
                        loadParticipantNames(db, scoreMap);
                        return;
                    }

                    // Step 2: fetch all matches and count wins
                    db.collection("tournaments").document(tid)
                            .collection("matches").get()
                            .addOnSuccessListener(matchSnap -> {
                                for (DocumentSnapshot match : matchSnap) {
                                    String winner = match.getString("winner");
                                    if (winner == null || winner.isEmpty()) continue;

                                    StandingEntry entry = scoreMap.get(winner);
                                    if (entry != null) {
                                        entry.wins += 1;
                                    }
                                }

                                // Step 3: fetch all nicknames
                                List<String> uids = new ArrayList<>(scoreMap.keySet());
                                if (uids.isEmpty()) {
                                    standings.clear();
                                    adapter.notifyDataSetChanged();
                                    return;
                                }

                                if (profileNamesListener != null) profileNamesListener.remove();

                                profileNamesListener = db.collection("users").whereIn(FieldPath.documentId(), uids)
                    .addSnapshotListener((userSnap, error) -> {
                        if (error != null || userSnap == null || isDestroyed()) return;
                                            for (StandingEntry entry : scoreMap.values()) {
                                                entry.nickname = UserDisplayName.REMOVED;
                                                entry.activeProfile = false;
                                            }
                                            for (DocumentSnapshot user : userSnap) {
                                                StandingEntry e = scoreMap.get(user.getId());
                                                if (e != null) {
                                                    e.nickname = UserDisplayName.from(user);
                                                    e.activeProfile = !UserDisplayName.isRemoved(user);
                                                }
                                            }

                                            standings.clear();
                                            standings.addAll(scoreMap.values());

                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                                standings.sort(Comparator.comparingInt((StandingEntry e) -> e.wins).reversed());
                                            }
                                            assignMedals(standings);
                                            adapter.notifyDataSetChanged();
                                        });
                            });
                }).addOnFailureListener(error -> {
                    if (participantsOnly && !isDestroyed())
                        ((TextView) findViewById(R.id.participantsStatus)).setText(R.string.participants_load_error);
                });
    }

    private void loadParticipantNames(FirebaseFirestore db, Map<String, StandingEntry> entries) {
        List<String> ids = new ArrayList<>(entries.keySet());
        List<com.google.android.gms.tasks.Task<com.google.firebase.firestore.QuerySnapshot>> queries = new ArrayList<>();
        // Firestore supports at most 30 comparison values per IN query.
        for (int i = 0; i < ids.size(); i += 30)
            queries.add(db.collection("users").whereIn(FieldPath.documentId(),
                    ids.subList(i, Math.min(i + 30, ids.size()))).get());
        com.google.android.gms.tasks.Tasks.<com.google.firebase.firestore.QuerySnapshot>whenAllSuccess(queries)
                .addOnSuccessListener(snapshots -> {
                    if (isDestroyed() || isFinishing()) return;
                    for (StandingEntry entry : entries.values()) entry.nickname = UserDisplayName.REMOVED;
                    for (var snapshot : snapshots) for (DocumentSnapshot user : snapshot) {
                        StandingEntry entry = entries.get(user.getId());
                        if (entry != null) {
                            entry.nickname = UserDisplayName.from(user);
                            if (TextUtils.isEmpty(entry.nickname)) entry.nickname = getString(R.string.failed_to_load_nickname);
                            entry.activeProfile = !UserDisplayName.isRemoved(user);
                        }
                    }
                    standings.clear();
                    standings.addAll(entries.values());
                    standings.sort(Comparator.comparing((StandingEntry entry) -> entry.nickname,
                            String.CASE_INSENSITIVE_ORDER).thenComparing(entry -> entry.uid));
                    adapter.notifyDataSetChanged();
                    TextView status = findViewById(R.id.participantsStatus);
                    status.setText(R.string.no_tournament_participants);
                    status.setVisibility(standings.isEmpty() ? View.VISIBLE : View.GONE);
                }).addOnFailureListener(error -> {
                    if (!isDestroyed() && !isFinishing())
                        ((TextView) findViewById(R.id.participantsStatus)).setText(R.string.participants_load_error);
                });
    }

    private void loadWinnerPayment(String tournamentId, String regulationId) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null || TextUtils.isEmpty(regulationId)) {
            paymentDetailsPanel.setVisibility(View.GONE);
            return;
        }

        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (paymentListener != null) paymentListener.remove();
        paymentListener = db.collection("payments")
                .whereEqualTo("userId", userId)
                .whereEqualTo("tournamentId", tournamentId)
                .whereEqualTo("rank", 1)
                .limit(1)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null) {
                        paymentDetailsPanel.setVisibility(View.GONE);
                        return;
                    }
                    if (snapshot.isEmpty()) {
                        paymentDetailsPanel.setVisibility(View.GONE);
                        return;
                    }
                    winnerPayment = snapshot.getDocuments().get(0);
                    listenForRecipientDetails();
                    listenForSupportTickets(winnerPayment.getId(), userId);
                    db.collection("regulations").document(regulationId).get()
                            .addOnSuccessListener(this::showPaymentDetailsForm)
                            .addOnFailureListener(regulationError ->
                                    paymentDetailsPanel.setVisibility(View.GONE));
                });
    }

    @SuppressWarnings("unchecked")
    private void showPaymentDetailsForm(DocumentSnapshot regulation) {
        if (!regulation.exists() || winnerPayment == null) return;

        Object prizeRulesValue = regulation.get("prizeRules");
        if (!(prizeRulesValue instanceof Map)) return;
        Object methodsValue = ((Map<String, Object>) prizeRulesValue).get("payoutMethods");
        if (!(methodsValue instanceof List) || ((List<?>) methodsValue).isEmpty()) return;

        payoutMethodCodes.clear();
        List<String> methodLabels = new ArrayList<>();
        for (Object value : (List<?>) methodsValue) {
            if (!(value instanceof String) || TextUtils.isEmpty((String) value)) continue;
            String code = ((String) value).trim().toLowerCase(java.util.Locale.ROOT);
            if (BangladeshPayoutAccountValidator.isSupported(code) && !payoutMethodCodes.contains(code)) {
                payoutMethodCodes.add(code);
                methodLabels.add(formatPayoutMethod(code));
            }
        }
        if (payoutMethodCodes.isEmpty()) return;

        ArrayAdapter<String> methodsAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, methodLabels);
        methodsAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        paymentMethodSpinner.setAdapter(methodsAdapter);

        Number amount = winnerPayment.getDouble("amount");
        if (amount == null) amount = winnerPayment.getLong("amount");
        String currency = winnerPayment.getString("currency");
        String amountText = amount == null ? "" : formatAmount(amount);
        paymentPrizeSummary.setText(getString(
                R.string.payment_prize_summary, amountText, currency == null ? "" : currency));
        int tieCount = resolveTieCount(amount);
        if (tieCount > 1) {
            paymentTieSummary.setText(getString(
                    R.string.payment_joint_first_place_summary, tieCount));
            paymentTieSummary.setVisibility(View.VISIBLE);
        } else {
            paymentTieSummary.setVisibility(View.GONE);
        }

        String paymentStatus = winnerPayment.getString("status");
        populateRecipientDetails();

        setPaymentStatusMessage(paymentStatus);

        boolean editable = "awaiting_details".equals(paymentStatus)
                || "action_required".equals(paymentStatus);
        paymentMethodSpinner.setEnabled(editable);
        paymentAccountNumber.setEnabled(editable);
        paymentFirstName.setEnabled(editable);
        paymentLastName.setEnabled(editable);
        savePaymentDetailsButton.setEnabled(editable);
        savePaymentDetailsButton.setVisibility(editable ? View.VISIBLE : View.GONE);
        savePaymentDetailsButton.setOnClickListener(view -> savePaymentDetails());
        reportPaymentProblemButton.setOnClickListener(view -> showSupportDialog());
        paymentDetailsPanel.setVisibility(View.VISIBLE);
    }

    @SuppressWarnings("unchecked")
    private int resolveTieCount(Number paymentAmount) {
        if (!Boolean.TRUE.equals(winnerPayment.getBoolean("tied"))) return 1;

        Long storedTieCount = winnerPayment.getLong("tieCount");
        if (storedTieCount != null && storedTieCount > 1 && storedTieCount <= Integer.MAX_VALUE) {
            return storedTieCount.intValue();
        }

        if (winnerTournament == null || paymentAmount == null) return 0;
        Object prizePoolValue = winnerTournament.get("prizePool");
        if (!(prizePoolValue instanceof Map)) return 0;
        Object awardsValue = ((Map<String, Object>) prizePoolValue).get("awards");
        if (!(awardsValue instanceof List)) return 0;

        Map<Integer, Long> awardsByPlace = new HashMap<>();
        for (Object awardValue : (List<?>) awardsValue) {
            if (!(awardValue instanceof Map)) continue;
            Map<String, Object> award = (Map<String, Object>) awardValue;
            Object placeValue = award.get("place");
            Object amountValue = award.get("amount");
            if (placeValue instanceof Number && amountValue instanceof Number) {
                awardsByPlace.put(((Number) placeValue).intValue(),
                        ((Number) amountValue).longValue());
            }
        }

        Long rankValue = winnerPayment.getLong("rank");
        int rank = rankValue == null ? 1 : rankValue.intValue();
        long expectedAmount = paymentAmount.longValue();
        long combinedPrize = 0;
        for (int count = 1; count <= 100; count += 1) {
            combinedPrize += awardsByPlace.getOrDefault(rank + count - 1, 0L);
            if (count > 1 && combinedPrize / count == expectedAmount) return count;
        }
        return 0;
    }

    private void showSupportDialog() {
        if (winnerPayment == null) return;

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, 0, padding, 0);

        TextView categoryLabel = new TextView(this);
        categoryLabel.setText(R.string.payment_support_category_label);
        content.addView(categoryLabel);

        Spinner categorySpinner = new Spinner(this);
        String[] categoryLabels = {
                getString(R.string.payment_support_category_validation),
                getString(R.string.payment_support_category_method),
                getString(R.string.payment_support_category_not_received),
                getString(R.string.payment_support_category_other)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, categoryLabels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);
        content.addView(categorySpinner);

        EditText messageInput = new EditText(this);
        messageInput.setHint(R.string.payment_support_message_hint);
        messageInput.setMinLines(3);
        messageInput.setMaxLines(6);
        messageInput.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(1000)
        });
        content.addView(messageInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.payment_support_title)
                .setView(content)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.payment_support_send, null)
                .create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(view -> submitSupportTicket(
                        categorySpinner.getSelectedItemPosition(),
                        messageInput.getText().toString(), dialog)));
        dialog.show();
    }

    @SuppressWarnings("unchecked")
    private void submitSupportTicket(int selectedCategory, String message, AlertDialog dialog) {
        if (winnerPayment == null) return;
        String[] categoryCodes = {
                "validation_rejected", "payout_method_unavailable", "payment_not_received", "other"
        };
        if (selectedCategory < 0 || selectedCategory >= categoryCodes.length) return;

        Map<String, Object> data = new HashMap<>();
        data.put("paymentId", winnerPayment.getId());
        data.put("category", categoryCodes[selectedCategory]);
        data.put("message", message == null ? "" : message.trim());
        data.put("appVersion", BuildConfig.VERSION_NAME);
        data.put("appVariant", BuildConfig.FLAVOR);
        data.put("locale", java.util.Locale.getDefault().toLanguageTag());
        Object issue = winnerPayment.get("issue");
        if (issue instanceof Map) {
            Object code = ((Map<String, Object>) issue).get("code");
            if (code instanceof String) data.put("validationErrorCode", code);
        }

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("createSupportTicket")
                .call(data)
                .addOnSuccessListener(result -> {
                    dialog.dismiss();
                    Object resultData = result.getData();
                    String reference = "";
                    if (resultData instanceof Map) {
                        Object value = ((Map<String, Object>) resultData).get("reference");
                        if (value instanceof String) reference = (String) value;
                    }
                    Toast.makeText(this,
                            getString(R.string.payment_support_sent, reference),
                            Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(error -> {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(this, R.string.payment_support_failed, Toast.LENGTH_LONG).show();
                });
    }

    private void listenForSupportTickets(String paymentId, String userId) {
        if (supportTicketListener != null) supportTicketListener.remove();
        supportTicketListener = FirebaseFirestore.getInstance().collection("supportTickets")
                .whereEqualTo("paymentId", paymentId)
                .whereEqualTo("userId", userId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null || snapshot.isEmpty()) {
                        paymentSupportTicketsContainer.removeAllViews();
                        paymentSupportTicketsContainer.setVisibility(View.GONE);
                        return;
                    }
                    List<DocumentSnapshot> tickets = new ArrayList<>(snapshot.getDocuments());
                    tickets.sort((left, right) -> {
                        com.google.firebase.Timestamp leftTime = left.getTimestamp("updatedAt");
                        com.google.firebase.Timestamp rightTime = right.getTimestamp("updatedAt");
                        if (leftTime == null && rightTime == null) return 0;
                        if (leftTime == null) return 1;
                        if (rightTime == null) return -1;
                        return rightTime.compareTo(leftTime);
                    });
                    showSupportTickets(tickets);
                });
    }

    private void showSupportTickets(List<DocumentSnapshot> tickets) {
        paymentSupportTicketsContainer.removeAllViews();

        TextView heading = new TextView(this);
        heading.setText(R.string.payment_support_requests_title);
        heading.setTypeface(heading.getTypeface(), Typeface.BOLD);
        heading.setTextColor(getColor(R.color.colorGreenDark));
        heading.setPadding(0, dp(8), 0, dp(4));
        paymentSupportTicketsContainer.addView(heading);

        for (DocumentSnapshot ticket : tickets) {
            LinearLayout ticketView = new LinearLayout(this);
            ticketView.setOrientation(LinearLayout.VERTICAL);
            ticketView.setPadding(0, dp(8), 0, dp(8));

            String reference = ticket.getString("reference");
            String category = getSupportCategoryLabel(ticket.getString("category"));
            TextView summary = new TextView(this);
            summary.setText(getString(R.string.payment_support_ticket_summary,
                    reference == null ? ticket.getId() : reference, category));
            summary.setTypeface(summary.getTypeface(), Typeface.BOLD);
            ticketView.addView(summary);

            String userMessage = ticket.getString("message");
            TextView message = new TextView(this);
            setLabelAndValue(message,
                    getString(R.string.payment_support_your_message_label),
                    TextUtils.isEmpty(userMessage)
                            ? getString(R.string.payment_support_no_message) : userMessage);
            ticketView.addView(message);

            TextView status = new TextView(this);
            setLabelAndValue(status,
                    getString(R.string.payment_support_status_label),
                    getSupportStatusLabel(ticket.getString("status")));
            status.setTypeface(status.getTypeface(), Typeface.BOLD);
            status.setTextColor(getColor(R.color.colorGrey));
            ticketView.addView(status);

            String reply = ticket.getString("latestSupportReply");
            if (!TextUtils.isEmpty(reply)) {
                TextView replyView = new TextView(this);
                setLabelAndValue(replyView,
                        getString(R.string.payment_support_reply_label), reply);
                replyView.setTextColor(getColor(R.color.colorGrey));
                replyView.setPadding(0, dp(4), 0, 0);
                ticketView.addView(replyView);
            }

            paymentSupportTicketsContainer.addView(ticketView);
            View divider = new View(this);
            divider.setBackgroundColor(getColor(android.R.color.darker_gray));
            paymentSupportTicketsContainer.addView(divider,
                    new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        }
        paymentSupportTicketsContainer.setVisibility(View.VISIBLE);
    }

    private void setLabelAndValue(TextView view, String label, String value) {
        String text = label + " " + value;
        android.text.SpannableString styled = new android.text.SpannableString(text);
        styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),
                0, label.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(styled);
    }

    private String getSupportCategoryLabel(String category) {
        int resource = switch (category == null ? "" : category) {
            case "validation_rejected" -> R.string.payment_support_category_validation;
            case "payout_method_unavailable" -> R.string.payment_support_category_method;
            case "payment_not_received" -> R.string.payment_support_category_not_received;
            default -> R.string.payment_support_category_other;
        };
        return getString(resource);
    }

    private String getSupportStatusLabel(String status) {
        int resource = switch (status == null ? "" : status) {
            case "waiting_for_user" -> R.string.payment_support_status_waiting;
            case "resolved" -> R.string.payment_support_status_resolved;
            case "closed" -> R.string.payment_support_status_closed;
            default -> R.string.payment_support_status_open;
        };
        return getString(resource);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @SuppressWarnings("unchecked")
    private void setPaymentStatusMessage(String status) {
        int messageResource = switch (status == null ? "" : status) {
            case "ready_for_processing" -> R.string.payment_details_received;
            case "processing" -> R.string.payment_status_processing;
            case "sent" -> R.string.payment_status_sent;
            case "completed" -> R.string.payment_status_completed;
            case "action_required" -> R.string.payment_status_action_required;
            case "cancelled" -> R.string.payment_status_cancelled;
            default -> R.string.payment_details_required;
        };
        paymentDetailsStatus.setText(messageResource);
        paymentIssueMessage.setText("");
        paymentIssueMessage.setVisibility(View.GONE);
        paymentTransferDetails.setText("");
        paymentTransferDetails.setVisibility(View.GONE);

        if ("action_required".equals(status) && winnerPayment != null) {
            Object issueValue = winnerPayment.get("issue");
            if (issueValue instanceof Map) {
                Object message = ((Map<String, Object>) issueValue).get("userMessage");
                if (message instanceof String && !TextUtils.isEmpty((String) message)) {
                    paymentIssueMessage.setText((String) message);
                    paymentIssueMessage.setVisibility(View.VISIBLE);
                }
            }
        }

        if (("sent".equals(status) || "completed".equals(status)) && winnerPayment != null) {
            Object transferValue = winnerPayment.get("transfer");
            if (transferValue instanceof Map) {
                Map<String, Object> transfer = (Map<String, Object>) transferValue;
                Object provider = transfer.get("provider");
                Object reference = transfer.get("providerReference");
                if (provider instanceof String && reference instanceof String
                        && !TextUtils.isEmpty((String) provider)
                        && !TextUtils.isEmpty((String) reference)) {
                    paymentTransferDetails.setText(getString(
                            R.string.payment_transfer_details,
                            formatPayoutMethod((String) provider),
                            reference));
                    paymentTransferDetails.setVisibility(View.VISIBLE);
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (profileNamesListener != null) profileNamesListener.remove();
        if (paymentListener != null) paymentListener.remove();
        if (recipientListener != null) recipientListener.remove();
        if (supportTicketListener != null) supportTicketListener.remove();
        super.onDestroy();
    }

    private void savePaymentDetails() {
        if (winnerPayment == null || payoutMethodCodes.isEmpty()) return;
        int selected = paymentMethodSpinner.getSelectedItemPosition();
        if (selected < 0 || selected >= payoutMethodCodes.size()) return;

        String firstName = paymentFirstName.getText().toString().trim();
        String lastName = paymentLastName.getText().toString().trim();
        if (!BangladeshPayoutAccountValidator.isValidName(firstName)) {
            paymentFirstName.setError(getString(R.string.payment_name_required));
            return;
        }
        if (!BangladeshPayoutAccountValidator.isValidName(lastName)) {
            paymentLastName.setError(getString(R.string.payment_name_required));
            return;
        }
        String method = payoutMethodCodes.get(selected);
        String accountNumber = BangladeshPayoutAccountValidator.normalize(
                paymentAccountNumber.getText().toString());
        if (!BangladeshPayoutAccountValidator.isValid(method, accountNumber)) {
            int errorResource = switch (method) {
                case "bkash" -> R.string.payment_account_number_error_mobile;
                case "rocket" -> R.string.payment_account_number_error_rocket;
                default -> R.string.payment_account_number_error;
            };
            paymentAccountNumber.setError(getString(errorResource));
            return;
        }

        paymentAccountNumber.setText(accountNumber);

        Map<String, Object> recipientInfo = new HashMap<>();
        recipientInfo.put("firstName", firstName);
        recipientInfo.put("lastName", lastName);
        recipientInfo.put("walletProvider", method.toUpperCase(java.util.Locale.ROOT));
        recipientInfo.put("walletNumber", accountNumber);
        recipientInfo.put("submittedAt", FieldValue.serverTimestamp());

        savePaymentDetailsButton.setEnabled(false);
        Map<String, Object> update = new HashMap<>();
        update.put("recipientInfo", FieldValue.delete());
        update.put("recipientDetailsVersion", 2);
        update.put("status", "ready_for_processing");
        update.put("statusUpdatedAt", FieldValue.serverTimestamp());
        update.put("updatedAt", FieldValue.serverTimestamp());
        update.put("issue", FieldValue.delete());

        com.google.firebase.firestore.WriteBatch batch = FirebaseFirestore.getInstance().batch();
        batch.set(winnerPayment.getReference().collection("private").document("recipient"), recipientInfo);
        batch.update(winnerPayment.getReference(), update);
        batch.commit()
                .addOnSuccessListener(unused -> {
                    paymentDetailsStatus.setText(R.string.payment_details_received);
                    paymentMethodSpinner.setEnabled(false);
                    paymentAccountNumber.setEnabled(false);
                    paymentFirstName.setEnabled(false);
                    paymentLastName.setEnabled(false);
                    savePaymentDetailsButton.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.payment_details_received, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> {
                    savePaymentDetailsButton.setEnabled(true);
                    Toast.makeText(this, R.string.payment_details_save_failed, Toast.LENGTH_LONG).show();
                });
    }

    private void listenForRecipientDetails() {
        if (recipientListener != null) recipientListener.remove();
        privateRecipientInfo = null;
        recipientListener = winnerPayment.getReference().collection("private").document("recipient")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        savePaymentDetailsButton.setEnabled(false);
                        return;
                    }
                    privateRecipientInfo = snapshot != null && snapshot.exists() ? snapshot.getData() : null;
                    populateRecipientDetails();
                });
    }

    @SuppressWarnings("unchecked")
    private void populateRecipientDetails() {
        Map<String, Object> info = privateRecipientInfo;
        if (info == null) return;
        Object provider = info.get("walletProvider");
        int index = provider instanceof String
                ? payoutMethodCodes.indexOf(((String) provider).toLowerCase(java.util.Locale.ROOT)) : -1;
        if (index >= 0) paymentMethodSpinner.setSelection(index);
        Object number = info.get("walletNumber");
        if (number instanceof String) paymentAccountNumber.setText((String) number);
        if (info.get("firstName") instanceof String) paymentFirstName.setText((String) info.get("firstName"));
        if (info.get("lastName") instanceof String) paymentLastName.setText((String) info.get("lastName"));
    }

    private String formatPayoutMethod(String method) {
        return switch (method) {
            case "bkash" -> "bKash";
            case "rocket" -> "Rocket";
            case "remitly" -> "Remitly";
            default -> method;
        };
    }

    private String formatAmount(Number amount) {
        double value = amount.doubleValue();
        return value == Math.rint(value)
                ? String.valueOf(amount.longValue())
                : String.valueOf(value);
    }

    private void assignMedals(List<StandingEntry> list) {
        if (list.isEmpty()) return;
        
        int currentPosition = 1; // current rank position (1st, 2nd, 3rd, etc.)
        int prevWins = -1;
        int groupSize = 0;
        
        for (StandingEntry e : list) {
            // If wins changed, move to next position (accounting for group size)
            if (prevWins != -1 && e.wins != prevWins) {
                currentPosition += groupSize;
                groupSize = 0;
            }
            
            groupSize++;
            
            // Assign rank to all players
            e.rank = currentPosition;
            
            // Assign medal only for positions 1, 2, 3 AND if the player has won at least one game
            if (currentPosition <= 3 && e.wins > 0) {
                e.medalCategory = currentPosition;
            } else {
                e.medalCategory = 0;
            }
            
            prevWins = e.wins;
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    /** Internal structure for one row */
    static class StandingEntry {
        final String uid;
        String nickname;
        boolean activeProfile;
        int wins = 0;
        int medalCategory = 0; // 0=none,1=gold,2=silver,3=bronze
        int rank = 0; // actual rank position (1, 2, 3, etc.)

        StandingEntry(String uid) {
            this.uid = uid;
        }
    }


    /** RecyclerView adapter */
    static class StandingsAdapter extends RecyclerView.Adapter<StandingsAdapter.VH> {

        static class VH extends RecyclerView.ViewHolder {
            final TextView rank, player, points, presence;

            VH(android.view.View itemView) {
                super(itemView);
                rank = itemView.findViewById(R.id.rank);
                player = itemView.findViewById(R.id.player);
                points = itemView.findViewById(R.id.points);
                presence = itemView.findViewById(R.id.participantPresence);
            }
        }

        private final List<StandingEntry> data;
        private final boolean participantsOnly;
        private boolean presenceActive = true;
        private record Presence(String state, long heartbeat) {}
        private record PresenceSubscription(com.google.firebase.database.DatabaseReference ref,
                com.google.firebase.database.ValueEventListener listener) {}
        private final Map<String, Presence> presences = new HashMap<>();
        private final Map<String, PresenceSubscription> subscriptions = new HashMap<>();

        void setPresenceActive(boolean active) {
            presenceActive = active;
            if (!active) {
                subscriptions.values().forEach(sub -> sub.ref().removeEventListener(sub.listener()));
                subscriptions.clear();
                presences.clear();
            } else if (participantsOnly) notifyDataSetChanged();
        }

        @Override public void onDetachedFromRecyclerView(@NonNull RecyclerView view) {
            setPresenceActive(false);
            super.onDetachedFromRecyclerView(view);
        }

        private void bindPresence(VH holder, String uid) {
            Presence value = presences.get(uid);
            Context context = holder.itemView.getContext();
            String label = context.getString(R.string.menu_loading_message);
            int colour = R.color.colorGrey;
            if (value != null) {
                if ("online".equals(value.state())) {
                    label = context.getString(R.string.presence_online);
                    colour = R.color.colorGreenDark;
                } else if (MatchAdapter.usableHeartbeat(value.heartbeat())) {
                    label = context.getString(R.string.presence_last_seen, MatchAdapter.englishRelative(value.heartbeat()));
                    colour = R.color.colorGreenDark;
                } else label = context.getString("unknown".equals(value.state())
                        ? R.string.presence_unavailable : R.string.presence_offline);
            }
            holder.presence.setText(label);
            holder.presence.setTextColor(androidx.core.content.ContextCompat.getColor(context, colour));
            if (!presenceActive || subscriptions.containsKey(uid)) return;
            var ref = com.google.firebase.database.FirebaseDatabase.getInstance().getReference("status").child(uid);
            var listener = new com.google.firebase.database.ValueEventListener() {
                private void update(Presence presence) {
                    var current = subscriptions.get(uid);
                    if (!presenceActive || current == null || current.listener() != this) return;
                    presences.put(uid, presence);
                    for (int i = 0; i < data.size(); i++)
                        if (uid.equals(data.get(i).uid)) { notifyItemChanged(i); break; }
                }
                @Override public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    Long heartbeat = snapshot.child("last_heartbeat").getValue(Long.class);
                    update(new Presence(snapshot.child("state").getValue(String.class),
                            MatchAdapter.usableHeartbeat(heartbeat) ? heartbeat : 0L));
                }
                @Override public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                    update(new Presence("unknown", 0L));
                }
            };
            subscriptions.put(uid, new PresenceSubscription(ref, listener));
            ref.addValueEventListener(listener);
        }

        StandingsAdapter(List<StandingEntry> data) {
            this(data, false);
        }

        StandingsAdapter(List<StandingEntry> data, boolean participantsOnly) {
            this.data = data;
            this.participantsOnly = participantsOnly;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            android.view.View v = android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_standing, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            StandingEntry entry = data.get(position);
            holder.rank.setVisibility(participantsOnly ? View.GONE : View.VISIBLE);
            holder.points.setVisibility(participantsOnly ? View.GONE : View.VISIBLE);
            holder.presence.setVisibility(participantsOnly ? View.VISIBLE : View.GONE);
            if (participantsOnly) {
                holder.player.setText(entry.nickname);
                bindPresence(holder, entry.uid);
                holder.rank.setText("");
                holder.points.setText("");
                PlayerModeration.bind(holder.itemView, entry.uid, "tournament", entry.activeProfile);
                return;
            }
            String medal = null;
            switch (entry.medalCategory) {
                case 1 -> medal = "\uD83E\uDD47"; // 🥇
                case 2 -> medal = "\uD83E\uDD48"; // 🥈
                case 3 -> medal = "\uD83E\uDD49"; // 🥉
            }
            if (medal != null) {
                holder.rank.setText(medal);
            } else {
                holder.rank.setText(String.valueOf(entry.rank));
            }
            holder.player.setText(entry.nickname != null ? entry.nickname : entry.uid);
            PlayerModeration.bind(holder.itemView, entry.uid, "tournament", entry.activeProfile);
            Context context = holder.itemView.getContext();
            String formatted = context.getResources()
                    .getQuantityString(R.plurals.wins_format, entry.wins, entry.wins);
            holder.points.setText(formatted);
        }

        @Override
        public int getItemCount() {
            return data.size();
        }
    }
}
