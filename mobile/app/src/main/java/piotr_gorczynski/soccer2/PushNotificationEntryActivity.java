package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import androidx.core.content.IntentCompat;

/** Explicit, non-exported Activity entry: tap only, never called by FCM receipt. */
public class PushNotificationEntryActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent destination = IntentCompat.getParcelableExtra(getIntent(), "pushDestination", Intent.class);
        if (allowedDestination(destination)) {
            if (state == null) PushTelemetry.tapped(this, getIntent());
            startActivity(destination); // original Terms/age/Auth/owner routing remains intact
        } else startActivity(new Intent(this, MenuActivity.class));
        finish();
    }
    static boolean allowedDestination(Intent destination) {
        if (destination == null || destination.getComponent() == null
                || !BuildConfig.APPLICATION_ID.equals(destination.getComponent().getPackageName())) return false;
        String name = destination.getComponent().getClassName();
        return TermsEntryActivity.class.getName().equals(name) || SupportNotificationEntryActivity.class.getName().equals(name);
    }
}
