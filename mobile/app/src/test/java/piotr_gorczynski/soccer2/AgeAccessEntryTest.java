package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class AgeAccessEntryTest {
    private Context context;
    @Before public void reset() {
        assumeTrue(GlobalAgePolicy.applies());
        context=ApplicationProvider.getApplicationContext();
        GlobalAgePolicy.declare(context,GlobalAgePolicy.Band.ADULT);
        PlayAgeAccess.reset();
    }
    @Test public void restoredActivityWithStoredAdultCannotBypassUnresolvedPlayCheck() {
        try(var consent=mockStatic(ConsentUtils.class);
            var activity=Robolectric.buildActivity(BaseActivity.class).create().start().resume()) {
            assertEquals(GlobalAgeActivity.class.getName(),shadowOf(activity.get()).getNextStartedActivity().getComponent().getClassName());
            assertTrue(activity.get().isFinishing());
            consent.verify(()->ConsentUtils.updateFirebaseAnalyticsConsent(activity.get()));
        }
    }
    @Test public void notificationWithStoredAdultCannotOpenConversationBeforeCheck() {
        try(var auth=mockStatic(com.google.firebase.auth.FirebaseAuth.class);
            var activity=Robolectric.buildActivity(SupportNotificationEntryActivity.class,
                    new Intent().putExtra(SupportConversationActivity.TICKET_ID,"test-ticket")).create()) {
            assertEquals(GlobalAgeActivity.class.getName(),shadowOf(activity.get()).getNextStartedActivity().getComponent().getClassName());
            assertNull(shadowOf(activity.get()).getNextStartedActivity());
            assertTrue(activity.get().isFinishing());
            auth.verifyNoInteractions();
        }
    }
}
