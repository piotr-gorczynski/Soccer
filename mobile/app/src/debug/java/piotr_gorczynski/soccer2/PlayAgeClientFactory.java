package piotr_gorczynski.soccer2;

import android.app.Activity;
import com.google.android.play.agesignals.*;
import com.google.android.play.agesignals.model.*;
import com.google.android.play.agesignals.testing.FakeAgeSignalsManager;
import java.util.Set;

/** Controlled responses exist only in debug sources, and only run in DEV Global. */
final class PlayAgeClientFactory {
    static PlayAgeSignalsClient create(Activity activity) {
        if (!"_dev".equals(BuildConfig.FLAVOR_environment) || !GlobalAgePolicy.applies())
            return new PlayAgeSignalsClient(activity);
        // Local DEV debug installs are not owned by Play. Use the official SDK fake
        // for an optional-sharing response; the user still declares their own age.
        // TEST/PROD and every release build retain the real service.
        String scenario = activity.getSharedPreferences("age_debug_test", 0).getString("scenario", "optional");
        if ("real".equals(scenario)) return new PlayAgeSignalsClient(activity);
        android.util.Log.i("TAG_Soccer", "DEV DEBUG Age Signals simulation: " + scenario);
        FakeAgeSignalsManager fake = new FakeAgeSignalsManager();
        if (scenario.equals("timeout")) {
            return new PlayAgeSignalsClient(fake) {
                @Override void check(Activity ignored, java.util.function.Consumer<Decision> callback,
                        java.util.function.BooleanSupplier active) {
                    // Intentionally unresolved: exercise the real ViewModel's 30-second timeout.
                }
            };
        }
        boolean mandatory = scenario.startsWith("mandatory");
        fake.setNextApplicableAgeFeaturesResult(ApplicableAgeFeaturesResult.builder()
                .setFeatures(mandatory ? Set.of(ApplicableAgeFeature.MANDATORY_SHARING) : Set.of()).build());
        int access = scenario.equals("optional") || scenario.equals("mandatory_not_shared")
                ? AgeSignalsStatus.NOT_SHARED : scenario.equals("mandatory_verify")
                ? AgeSignalsStatus.VERIFICATION_REQUIRED : AgeSignalsStatus.SHARED;
        fake.setNextAgeSignalsAccessResult(AgeSignalsAccessResult.builder().setAgeSignalsStatus(access).build());
        if (scenario.equals("network")) {
            fake.setNextAgeSignalsException(new AgeSignalsException(AgeSignalsErrorCode.NETWORK_ERROR));
        } else {
            AgeSignalsResult.Builder result = AgeSignalsResult.builder();
            if (scenario.equals("under13")) result.setAgeLower(0).setAgeUpper(12);
            else if (scenario.equals("adult")) result.setAgeLower(18);
            else if (scenario.equals("teen16")) result.setAgeLower(16).setAgeUpper(17);
            else result.setAgeLower(13).setAgeUpper(15);
            if (scenario.equals("pending")) result.setSignificantChangeStatus(SignificantChangeStatus.PENDING);
            if (scenario.equals("declined")) result.setSignificantChangeStatus(SignificantChangeStatus.DECLINED);
            if (scenario.equals("approved")) result.setSignificantChangeStatus(SignificantChangeStatus.APPROVED);
            fake.setNextAgeSignalsResult(result.build());
        }
        return new PlayAgeSignalsClient(fake);
    }
}
