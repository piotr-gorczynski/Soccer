package piotr_gorczynski.soccer2;

import android.app.Application;
import android.content.Context;
import androidx.appcompat.app.AppCompatActivity;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import java.util.Collections;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;
import androidx.appcompat.app.AlertDialog;
import org.mockito.MockedConstruction;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 34)
public class TournamentNotificationHelperTest {
    public static class Host extends AppCompatActivity {
        @Override public void onCreate(android.os.Bundle state) {
            setTheme(androidx.appcompat.R.style.Theme_AppCompat);
            super.onCreate(state);
        }
    }
    private ActivityController<Host> host() {
        return Robolectric.buildActivity(Host.class).setup().visible();
    }
    private boolean shown(Host activity) {
        return activity.getSharedPreferences("TournamentNotifications", Context.MODE_PRIVATE)
                .getStringSet("shown_tournaments", Collections.emptySet()).contains("cup");
    }
    @Test public void visibleResumedHostShowsAndMarksOnlyOnce() {
        ActivityController<Host> c = host(); Host activity = c.get();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        android.app.Dialog first = ShadowDialog.getLatestDialog();
        assertNotNull(first); assertTrue(first.isShowing()); assertTrue(shown(activity));
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertSame(first, ShadowDialog.getLatestDialog());
        c.pause().stop(); assertFalse(first.isShowing()); c.destroy();
    }
    @Test public void stoppedHostDoesNotConsumeReminderAndResumeCanRetry() {
        ActivityController<Host> c = host(); Host activity = c.get(); c.pause().stop();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertFalse(shown(activity)); assertNull(ShadowDialog.getLatestDialog());
        c.restart().start().resume().visible();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertTrue(shown(activity)); assertTrue(ShadowDialog.getLatestDialog().isShowing());
        c.pause().stop().destroy();
    }
    @Test public void pausedHostDoesNotShow() {
        ActivityController<Host> c = host(); Host activity = c.get(); c.pause();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertFalse(shown(activity)); assertNull(ShadowDialog.getLatestDialog());
        c.stop().destroy();
    }
    @Test public void rotationDismissesOldDialogAndDoesNotShowDuplicate() {
        ActivityController<Host> c = host(); Host activity = c.get();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        android.app.Dialog old = ShadowDialog.getLatestDialog();
        c.recreate();
        assertFalse(old.isShowing());
        TournamentNotificationHelper.showTournamentStartedDialog(c.get(), "cup", "Cup");
        assertTrue(shown(c.get()));
        assertSame(old, ShadowDialog.getLatestDialog());
        c.pause().stop().destroy();
    }
    @Test public void destroyedHostDoesNotShowOrMark() {
        ActivityController<Host> c = host(); Host activity = c.get(); c.pause().stop().destroy();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertFalse(shown(activity)); assertNull(ShadowDialog.getLatestDialog());
    }
    @Test public void finishingHostDoesNotShowOrMark() {
        ActivityController<Host> c = host(); Host activity = c.get(); activity.finish();
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertFalse(shown(activity)); assertNull(ShadowDialog.getLatestDialog());
        c.pause().stop().destroy();
    }
    @Test public void rejectedWindowTokenDoesNotCrashOrConsumeReminder() {
        ActivityController<Host> c = host(); Host activity = c.get();
        AlertDialog rejected = mock(AlertDialog.class);
        doThrow(new android.view.WindowManager.BadTokenException("revoked token"))
                .when(rejected).show();
        try (MockedConstruction<AlertDialog.Builder> ignored = mockConstruction(
                AlertDialog.Builder.class, withSettings().defaultAnswer(RETURNS_SELF),
                (builder, context) -> when(builder.create()).thenReturn(rejected))) {
            TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
            verify(rejected).show(); assertFalse(shown(activity));
        }
        TournamentNotificationHelper.showTournamentStartedDialog(activity, "cup", "Cup");
        assertTrue(shown(activity)); assertTrue(ShadowDialog.getLatestDialog().isShowing());
        c.pause().stop().destroy();
    }
}
