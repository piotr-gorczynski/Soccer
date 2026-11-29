package piotr_gorczynski.soccer2;

import android.app.Activity;
import com.google.android.play.agesignals.AgeSignalsAccessRequest;
import com.google.android.play.agesignals.AgeSignalsManager;
import com.google.android.play.agesignals.AgeSignalsManagerFactory;
import com.google.android.play.agesignals.AgeSignalsRequest;
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest;
import com.google.android.play.agesignals.model.AgeSignalsStatus;
import com.google.android.play.agesignals.model.ApplicableAgeFeature;
import com.google.android.play.agesignals.model.SignificantChangeStatus;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;

/** Play data is used solely for age-appropriate app access. Never log the response,
 * exception, age bounds, source, approval date or installId, or export them to SDKs.
 */
class PlayAgeSignalsClient {
    enum Outcome { ALLOWED, LOCAL_DECLARATION, UNDER_13, VERIFY_IN_PLAY, PARENT_APPROVAL, RETRY }
    record Decision(Outcome outcome, boolean teenOnly) {}
    private final AgeSignalsManager manager;

    PlayAgeSignalsClient(Activity activity) {
        this(AgeSignalsManagerFactory.create(activity.getApplicationContext()));
    }
    PlayAgeSignalsClient(AgeSignalsManager manager) { this.manager = manager; }

    void check(Activity activity, Consumer<Decision> callback) {
        check(activity, callback, () -> true);
    }

    void check(Activity activity, Consumer<Decision> callback, BooleanSupplier active) {
        manager.getApplicableAgeFeatures(ApplicableAgeFeaturesRequest.builder().build())
                .addOnSuccessListener(features -> {
                    if (!active.getAsBoolean()) return;
                    if (activity.isFinishing() || activity.isDestroyed()) { retry(callback); return; }
                    boolean mandatory = features.features().contains(ApplicableAgeFeature.MANDATORY_SHARING);
                    manager.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(activity).build())
                            .addOnSuccessListener(access -> {
                                if (!active.getAsBoolean()) return;
                                Integer status = access.ageSignalsStatus();
                                if (status != null && status == AgeSignalsStatus.NOT_SHARED) {
                                    callback.accept(new Decision(mandatory ? Outcome.VERIFY_IN_PLAY
                                            : Outcome.LOCAL_DECLARATION, false));
                                } else if (status != null && status == AgeSignalsStatus.VERIFICATION_REQUIRED) {
                                    callback.accept(new Decision(Outcome.VERIFY_IN_PLAY, false));
                                } else if (status != null && status == AgeSignalsStatus.SHARED) {
                                    manager.checkAgeSignals(AgeSignalsRequest.builder().build())
                                            .addOnSuccessListener(signal -> {
                                                if (active.getAsBoolean()) callback.accept(evaluate(
                                                        signal.ageLower(), signal.ageUpper(), signal.significantChangeStatus()));
                                            })
                                            .addOnFailureListener(ignored -> retry(callback));
                                } else retry(callback);
                            }).addOnFailureListener(ignored -> retry(callback));
                }).addOnFailureListener(ignored -> retry(callback));
    }

    static Decision evaluate(Integer lower, Integer upper, Integer change) {
        if (change != null && (change == SignificantChangeStatus.PENDING
                || change == SignificantChangeStatus.DECLINED)) {
            return new Decision(Outcome.PARENT_APPROVAL, false);
        }
        // Unknown future approval states cannot silently grant app access.
        if (change != null && change != SignificantChangeStatus.APPROVED) return new Decision(Outcome.RETRY, false);
        if (lower == null || lower < 0 || lower > 18 || (upper != null && (upper < lower || upper > 18))) {
            return new Decision(Outcome.RETRY, false);
        }
        if (upper != null && upper < 13) return new Decision(Outcome.UNDER_13, false);
        // A custom band spanning the minimum age cannot establish 13+ eligibility.
        if (lower < 13) return new Decision(Outcome.VERIFY_IN_PLAY, false);
        return new Decision(Outcome.ALLOWED, lower < 18);
    }

    private static void retry(Consumer<Decision> callback) {
        callback.accept(new Decision(Outcome.RETRY, false));
    }
}
