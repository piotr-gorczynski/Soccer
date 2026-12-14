package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.widget.Toast;
import java.util.Set;

/** ADB-only DEV test entry. Not compiled into release artifacts. */
public class AgeSignalsTestActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (!"_dev".equals(BuildConfig.FLAVOR_environment) || !GlobalAgePolicy.applies()) { finish(); return; }
        String scenario = getIntent().getStringExtra("scenario");
        if (scenario == null || !Set.of("real", "optional", "under13", "teen13", "teen16", "adult",
                "pending", "declined", "approved", "network", "timeout", "mandatory_not_shared", "mandatory_verify").contains(scenario)) {
            finish(); return;
        }
        var prefs = getSharedPreferences("age_debug_test", 0);
        if (scenario.equals("real")) {
            String original = prefs.getString("original_band", null);
            if (original != null) GlobalAgePolicy.declare(this, GlobalAgePolicy.Band.valueOf(original));
            // Explicit override: clearing alone now selects the local-debug default.
            prefs.edit().clear().putString("scenario", "real").commit();
        } else {
            if (!prefs.contains("original_band")) prefs.edit().putString("original_band", GlobalAgePolicy.band(this).name()).commit();
            prefs.edit().putString("scenario", scenario).commit();
            GlobalAgePolicy.declare(this, GlobalAgePolicy.Band.UNKNOWN);
        }
        PlayAgeAccess.reset();
        ConsentUtils.updateFirebaseAnalyticsConsent(this);
        Toast.makeText(this, "DEBUG SIMULATION: " + scenario, Toast.LENGTH_LONG).show();
        startActivity(new Intent(this, GlobalAgeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
