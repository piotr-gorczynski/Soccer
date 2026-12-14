package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.RadioGroup;
import androidx.test.core.app.ApplicationProvider;
import org.junit.Before;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static org.mockito.Mockito.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class)
public class GlobalAgeActivityTest {
    private Context context;
    private org.mockito.MockedStatic<com.google.android.play.agesignals.AgeSignalsManagerFactory> factory;
    private com.google.android.play.agesignals.testing.FakeAgeSignalsManager play;
    @Before public void reset() {
        assumeTrue(GlobalAgePolicy.applies());
        context = ApplicationProvider.getApplicationContext();
        // These tests inject Google's SDK factory; explicitly request that path.
        context.getSharedPreferences("age_debug_test",0).edit().putString("scenario","real").commit();
        PlayAgeAccess.reset();
        play = spy(new com.google.android.play.agesignals.testing.FakeAgeSignalsManager());
        play.setNextApplicableAgeFeaturesResult(com.google.android.play.agesignals.ApplicableAgeFeaturesResult
                .builder().setFeatures(java.util.Set.of()).build());
        play.setNextAgeSignalsAccessResult(com.google.android.play.agesignals.AgeSignalsAccessResult.builder()
                .setAgeSignalsStatus(com.google.android.play.agesignals.model.AgeSignalsStatus.NOT_SHARED).build());
        factory = mockStatic(com.google.android.play.agesignals.AgeSignalsManagerFactory.class);
        factory.when(() -> com.google.android.play.agesignals.AgeSignalsManagerFactory.create(any()))
                .thenReturn(play);
        context.getSharedPreferences("global_age_policy_v1", Context.MODE_PRIVATE).edit().clear().commit();
    }
    @After public void closeFactory() {
        if (factory != null) factory.close(); PlayAgeAccess.reset();
        if (context != null) context.getSharedPreferences("age_debug_test",0).edit().clear().commit();
    }

    @Test public void noAgeIsPreselectedAndContinueIsDisabled() {
        try (var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            View root = controller.get().findViewById(android.R.id.content);
            assertEquals(-1, find(root, RadioGroup.class).getCheckedRadioButtonId());
            assertFalse(find(root, Button.class).isEnabled());
        }
    }

    @Test public void pendingRecheckShowsOnlyNeutralLoadingThenResumesMenu() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.ADULT);
        var pending = new com.google.android.gms.tasks.TaskCompletionSource<
                com.google.android.play.agesignals.ApplicableAgeFeaturesResult>();
        doReturn(pending.getTask()).when(play).getApplicableAgeFeatures(any());
        try (MockedStatic<ConsentUtils> consent = mockStatic(ConsentUtils.class);
             var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            GlobalAgeActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            assertNotNull(activity.findViewById(R.id.game_loading_overlay));
            assertEquals(context.getString(R.string.menu_loading_message),
                    ((android.widget.TextView) activity.findViewById(R.id.game_loading_message)).getText());
            assertNull(find(root, RadioGroup.class));
            assertNull(find(root, Button.class));
            assertFalse(PlayAgeAccess.approved());
            assertNull(shadowOf(activity).getNextStartedActivity());
            pending.setResult(com.google.android.play.agesignals.ApplicableAgeFeaturesResult
                    .builder().setFeatures(java.util.Set.of()).build());
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(MenuActivity.class.getName(), shadowOf(activity).getNextStartedActivity()
                    .getComponent().getClassName());
        }
    }

    @Test public void teenDeclarationContinuesToMenuAndPersistsChoice() {
        try (MockedStatic<ConsentUtils> consent = mockStatic(ConsentUtils.class);
             var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            GlobalAgeActivity activity = controller.get();
            View root = activity.findViewById(android.R.id.content);
            RadioGroup choices = find(root, RadioGroup.class);
            choices.check(choices.getChildAt(1).getId());
            find(root, Button.class).performClick();
            assertEquals(GlobalAgePolicy.Band.TEEN, GlobalAgePolicy.band(context));
            assertFalse(GlobalAgePolicy.allowsOptionalCollection(context));
            assertEquals(MenuActivity.class.getName(), shadowOf(activity).getNextStartedActivity()
                    .getComponent().getClassName());
            consent.verify(() -> ConsentUtils.updateFirebaseAnalyticsConsent(activity));
        }
    }

    @Test public void blockedDeclarationDoesNotOfferAnotherAgeChoiceAfterRestart() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.UNDER_13);
        try (var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            View root = controller.get().findViewById(android.R.id.content);
            assertNull(find(root, RadioGroup.class));
            assertEquals(context.getString(R.string.global_age_close), find(root, Button.class).getText());
            assertNull(shadowOf(controller.get()).getNextStartedActivity());
        }
    }

    @Test public void mandatoryVerificationCannotReachLocalAgeChoices() {
        play.setNextApplicableAgeFeaturesResult(com.google.android.play.agesignals.ApplicableAgeFeaturesResult.builder()
                .setFeatures(java.util.Set.of(com.google.android.play.agesignals.model.ApplicableAgeFeature.MANDATORY_SHARING)).build());
        play.setNextAgeSignalsAccessResult(com.google.android.play.agesignals.AgeSignalsAccessResult.builder()
                .setAgeSignalsStatus(com.google.android.play.agesignals.model.AgeSignalsStatus.VERIFICATION_REQUIRED).build());
        try (var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertNull(find(controller.get().findViewById(android.R.id.content), RadioGroup.class));
            assertFalse(PlayAgeAccess.approved());
            assertNull(shadowOf(controller.get()).getNextStartedActivity());
        }
    }

    @Test public void teenPlaySignalCannotReuseAnInconsistentAdultDeclaration() {
        GlobalAgePolicy.declare(context, GlobalAgePolicy.Band.ADULT);
        play.setNextAgeSignalsAccessResult(com.google.android.play.agesignals.AgeSignalsAccessResult.builder()
                .setAgeSignalsStatus(com.google.android.play.agesignals.model.AgeSignalsStatus.SHARED).build());
        play.setNextAgeSignalsResult(com.google.android.play.agesignals.AgeSignalsResult.builder()
                .setAgeLower(13).setAgeUpper(15).build());
        try (var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            assertEquals(GlobalAgePolicy.Band.UNKNOWN, GlobalAgePolicy.band(context));
            RadioGroup choices = find(controller.get().findViewById(android.R.id.content), RadioGroup.class);
            assertNotNull(choices);
            assertFalse(choices.getChildAt(2).isEnabled());
            assertFalse(GlobalAgePolicy.allowsOptionalCollection(context));
            assertNull(shadowOf(controller.get()).getNextStartedActivity());
        }
    }

    @Test public void rotationDoesNotStartAnotherPlayPrompt() {
        try (var controller = Robolectric.buildActivity(GlobalAgeActivity.class).setup()) {
            shadowOf(android.os.Looper.getMainLooper()).idle();
            controller.recreate();
            shadowOf(android.os.Looper.getMainLooper()).idle();
            verify(play, times(1)).getApplicableAgeFeatures(any());
            verify(play, times(1)).requestAgeSignalsAccess(any());
        }
    }

    private static <T extends View> T find(View root, Class<T> type) {
        if (type.isInstance(root) && !(root instanceof android.widget.RadioButton)) return type.cast(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                T match = find(group.getChildAt(i), type);
                if (match != null) return match;
            }
        }
        return null;
    }
}
