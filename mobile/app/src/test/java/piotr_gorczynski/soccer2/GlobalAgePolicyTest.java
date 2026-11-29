package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class GlobalAgePolicyTest {
    private Context context;
    @Before public void reset() {
        PlayAgeAccess.allow();
        context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences("global_age_policy_v1", Context.MODE_PRIVATE).edit().clear().commit();
    }
    @Test public void unknownDoesNotGrantGlobalAccessOrOptionalCollection() {
        assertEquals(GlobalAgePolicy.Band.UNKNOWN, GlobalAgePolicy.band(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.canEnter(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.allowsOptionalCollection(context));
    }
    @Test public void under13CannotEnterGlobal() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.UNDER_13);
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.canEnter(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.allowsOptionalCollection(context));
    }
    @Test public void teenCanPlayWithoutOptionalCollection() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.TEEN);
        assertTrue(GlobalAgePolicy.canEnter(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.allowsOptionalCollection(context));
        if (GlobalAgePolicy.applies()) {
            assertFalse(ConsentUtils.isAnalyticsAllowed(context));
            assertFalse(ConsentUtils.isPersonalisedAllowed(context));
        }
    }
    @Test public void adultStillRequiresSeparateConsentChecks() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.ADULT);
        assertTrue(GlobalAgePolicy.canEnter(context));
        assertTrue(GlobalAgePolicy.allowsOptionalCollection(context));
    }
    @Test public void invalidStoredValueFailsClosed() {
        context.getSharedPreferences("global_age_policy_v1", Context.MODE_PRIVATE)
                .edit().putString("declared_band", "invalid").commit();
        assertEquals(GlobalAgePolicy.Band.UNKNOWN, GlobalAgePolicy.band(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.allowsOptionalCollection(context));
    }
    @Test public void persistedDeclarationSurvivesNewContext() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.TEEN);
        assertEquals(GlobalAgePolicy.Band.TEEN, GlobalAgePolicy.band(context.getApplicationContext()));
    }
    @Test public void adultDeclarationCannotBypassUnresolvedPlayAccess() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.ADULT);
        PlayAgeAccess.reset();
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.canEnter(context));
        assertEquals(!GlobalAgePolicy.applies(), GlobalAgePolicy.allowsOptionalCollection(context));
    }
}
