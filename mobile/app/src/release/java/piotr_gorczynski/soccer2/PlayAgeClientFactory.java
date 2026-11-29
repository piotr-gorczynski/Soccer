package piotr_gorczynski.soccer2;

import android.app.Activity;

/** Release builds always use the real Play service. */
final class PlayAgeClientFactory {
    static PlayAgeSignalsClient create(Activity activity) {
        return new PlayAgeSignalsClient(activity);
    }
}
