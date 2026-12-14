package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.app.Application;
import com.google.android.play.agesignals.AgeSignalsManager;
import com.google.android.play.agesignals.AgeSignalsManagerFactory;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.mockito.Mockito.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,application=Application.class)
public class PlayAgeFactoryIsolationTest {
    @Test public void onlyDevDebugGlobalCanSimulateAndRealOverrideAlwaysUsesPlay() {
        try(var controller=Robolectric.buildActivity(Activity.class).setup();
            var factory=mockStatic(AgeSignalsManagerFactory.class)) {
            Activity activity=controller.get();
            factory.when(()->AgeSignalsManagerFactory.create(any())).thenReturn(mock(AgeSignalsManager.class));
            boolean local=BuildConfig.DEBUG && "_dev".equals(BuildConfig.FLAVOR_environment) && GlobalAgePolicy.applies();
            for(String scenario:new String[]{null,"optional","adult","real"}) {
                activity.getSharedPreferences("age_debug_test",0).edit().clear().putString("scenario",scenario).commit();
                factory.clearInvocations();
                PlayAgeClientFactory.create(activity);
                if(local && !"real".equals(scenario)) factory.verifyNoInteractions();
                else factory.verify(()->AgeSignalsManagerFactory.create(activity.getApplicationContext()));
            }
            activity.getSharedPreferences("age_debug_test",0).edit().clear().commit();
        }
    }
}
