package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.app.Application;
import android.os.Looper;
import java.util.ArrayList;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class PlayAgeDebugFactoryTest {
    @Before public void devGlobalOnly() {
        assumeTrue(BuildConfig.DEBUG && "_dev".equals(BuildConfig.FLAVOR_environment) && GlobalAgePolicy.applies());
    }
    private PlayAgeSignalsClient.Decision decision(String scenario) {
        try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
            Activity a=controller.get();
            a.getSharedPreferences("age_debug_test",0).edit().putString("scenario",scenario).commit();
            var results=new ArrayList<PlayAgeSignalsClient.Decision>();
            PlayAgeClientFactory.create(a).check(a,results::add);
            shadowOf(Looper.getMainLooper()).idle();
            a.getSharedPreferences("age_debug_test",0).edit().clear().commit();
            assertEquals(1,results.size());
            return results.get(0);
        }
    }
    @Test public void sharedAgeScenariosUseSdkEvaluation() {
        assertEquals(PlayAgeSignalsClient.Outcome.UNDER_13,decision("under13").outcome());
        assertTrue(decision("teen13").teenOnly());
        assertTrue(decision("teen16").teenOnly());
        assertFalse(decision("adult").teenOnly());
    }
    @Test public void sharingAndVerificationScenarios() {
        assertEquals(PlayAgeSignalsClient.Outcome.LOCAL_DECLARATION,decision("optional").outcome());
        assertEquals(PlayAgeSignalsClient.Outcome.VERIFY_IN_PLAY,decision("mandatory_not_shared").outcome());
        assertEquals(PlayAgeSignalsClient.Outcome.VERIFY_IN_PLAY,decision("mandatory_verify").outcome());
    }
    @Test public void approvalAndFailureScenarios() {
        assertEquals(PlayAgeSignalsClient.Outcome.PARENT_APPROVAL,decision("pending").outcome());
        assertEquals(PlayAgeSignalsClient.Outcome.PARENT_APPROVAL,decision("declined").outcome());
        assertEquals(PlayAgeSignalsClient.Outcome.ALLOWED,decision("approved").outcome());
        assertEquals(PlayAgeSignalsClient.Outcome.RETRY,decision("network").outcome());
    }
}
