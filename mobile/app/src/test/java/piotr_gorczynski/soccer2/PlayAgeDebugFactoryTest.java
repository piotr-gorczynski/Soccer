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
    @Test public void defaultLocalDebugResponseStillRequiresUserAgeAndPreservesDeclaration() {
        try (var controller=Robolectric.buildActivity(Activity.class).setup()) {
            Activity activity=controller.get();
            activity.getSharedPreferences("age_debug_test",0).edit().clear().commit();
            GlobalAgePolicy.declare(activity,GlobalAgePolicy.Band.UNKNOWN);
            var results=new ArrayList<PlayAgeSignalsClient.Decision>();
            PlayAgeClientFactory.create(activity).check(activity,results::add);
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(PlayAgeSignalsClient.Outcome.LOCAL_DECLARATION,results.get(0).outcome());
            assertEquals(GlobalAgePolicy.Band.UNKNOWN,GlobalAgePolicy.band(activity));
            GlobalAgePolicy.declare(activity,GlobalAgePolicy.Band.TEEN);
            results.clear();PlayAgeClientFactory.create(activity).check(activity,results::add);
            shadowOf(Looper.getMainLooper()).idle();
            assertEquals(GlobalAgePolicy.Band.TEEN,GlobalAgePolicy.band(activity));
            GlobalAgePolicy.declare(activity,GlobalAgePolicy.Band.UNKNOWN);
        }
    }
    @Test public void realTestEntryStoresExplicitOverrideRatherThanDefaultSimulation() throws ClassNotFoundException {
        Activity activity=Robolectric.buildActivity(Activity.class).setup().get();
        activity.getSharedPreferences("age_debug_test",0).edit().putString("scenario","optional").commit();
        var entry=Class.forName("piotr_gorczynski.soccer2.AgeSignalsTestActivity").asSubclass(Activity.class);
        try(var controller=Robolectric.buildActivity(entry,
                new android.content.Intent().putExtra("scenario","real")).create()) {
            assertEquals("real",activity.getSharedPreferences("age_debug_test",0).getString("scenario",null));
        } finally {activity.getSharedPreferences("age_debug_test",0).edit().clear().commit();activity.finish();}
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
