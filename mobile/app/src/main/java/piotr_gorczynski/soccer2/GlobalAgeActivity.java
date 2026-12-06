package piotr_gorczynski.soccer2;

import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import androidx.lifecycle.ViewModelProvider;

/** Neutral declaration, not a substitute for legally required Play age assurance. */
public class GlobalAgeActivity extends BaseActivity {
    private PlayAgeViewModel model;
    private boolean teenOnly;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (!GlobalAgePolicy.applies() || GlobalAgePolicy.canEnter(this)) {
            continueToMenu();
            return;
        }
        // Never expose a previous declaration while a fresh Play check is pending.
        showChecking();
        model = new ViewModelProvider(this).get(PlayAgeViewModel.class);
        model.result().observe(this, decision -> {
            if (decision == null) { showChecking(); return; }
            switch (decision.outcome()) {
                case ALLOWED, LOCAL_DECLARATION -> {
                    teenOnly = decision.teenOnly();
                    // A local adult declaration inconsistent with Play cannot grant entry.
                    // Ask for a fresh local declaration, rather than exporting Play's age to SDKs.
                    if (teenOnly && GlobalAgePolicy.band(this) == GlobalAgePolicy.Band.ADULT)
                        GlobalAgePolicy.declare(this, GlobalAgePolicy.Band.UNKNOWN);
                    PlayAgeAccess.allow();
                    if (GlobalAgePolicy.canEnter(this)) {
                        ConsentUtils.updateFirebaseAnalyticsConsent(this);
                        continueToMenu();
                    } else showDeclaration();
                }
                case UNDER_13 -> showStatus(R.string.global_age_unavailable, false, false);
                case VERIFY_IN_PLAY -> showStatus(R.string.global_age_verify, true, true);
                case PARENT_APPROVAL -> showStatus(R.string.global_age_parent, true, true);
                case RETRY -> showStatus(R.string.global_age_error, true, false);
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (model == null) return;
        boolean retry = model.returningFromPlay;
        model.returningFromPlay = false;
        checkPlay(retry);
    }

    private void checkPlay(boolean retry) {
        try {
            model.start(this, PlayAgeClientFactory.create(this), retry);
        } catch (RuntimeException ignored) {
            PlayAgeAccess.reset();
            showStatus(R.string.global_age_error, true, false);
        }
    }

    private void showStatus(int messageId, boolean retry, boolean openPlay) {
        LinearLayout content = container();
        TextView message = new TextView(this);
        message.setText(messageId);
        content.addView(message);
        if (messageId == R.string.global_age_checking) content.addView(new ProgressBar(this));
        if (retry) {
            Button again = new Button(this);
            again.setText(R.string.global_age_retry);
            again.setOnClickListener(v -> checkPlay(true));
            content.addView(again);
        }
        if (openPlay) {
            Button play = new Button(this);
            play.setText(R.string.global_age_open_play);
            play.setOnClickListener(v -> {
                try {
                    model.returningFromPlay = true;
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store"))
                            .setPackage("com.android.vending"));
                } catch (ActivityNotFoundException ignored) {
                    model.returningFromPlay = false;
                    showStatus(R.string.global_age_error, true, false);
                }
            });
            content.addView(play);
        }
        Button close = new Button(this);
        close.setText(R.string.global_age_close);
        close.setOnClickListener(v -> finishAffinity());
        content.addView(close);
        display(content);
    }

    private void showChecking() {
        // Reuse the normal localized loading UI, without the age-group heading
        // or declaration controls. Access remains blocked until Play completes.
        setContentView(R.layout.view_game_loading_overlay);
        findViewById(R.id.game_loading_overlay).setBackgroundColor(getColor(R.color.colorWhite));
        ((TextView) findViewById(R.id.game_loading_message)).setText(R.string.menu_loading_message);
    }

    private LinearLayout container() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(this);
        title.setText(R.string.global_age_title);
        title.setTextSize(24);
        content.addView(title);
        return content;
    }

    private void display(LinearLayout content) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        setContentView(scroll);
    }

    private void showDeclaration() {
        LinearLayout content = container();
        if (GlobalAgePolicy.band(this) == GlobalAgePolicy.Band.UNDER_13) {
            TextView message = new TextView(this);
            message.setText(R.string.global_age_unavailable);
            content.addView(message);
            Button close = new Button(this);
            close.setText(R.string.global_age_close);
            close.setOnClickListener(v -> finishAffinity());
            content.addView(close);
        } else {
            TextView message = new TextView(this);
            message.setText(R.string.global_age_explanation);
            content.addView(message);
            RadioGroup choices = new RadioGroup(this);
            int[] labels = {R.string.global_age_under_13, R.string.global_age_teen, R.string.global_age_adult};
            for (int i = 0; i < labels.length; i++) {
                RadioButton choice = new RadioButton(this);
                choice.setId(View.generateViewId());
                choice.setText(labels[i]);
                if (i == 2 && teenOnly) choice.setEnabled(false);
                choices.addView(choice);
            }
            content.addView(choices);
            Button next = new Button(this);
            next.setText(R.string.global_age_continue);
            next.setEnabled(false);
            choices.setOnCheckedChangeListener((group, checked) -> next.setEnabled(checked != -1));
            next.setOnClickListener(v -> {
                int index = choices.indexOfChild(choices.findViewById(choices.getCheckedRadioButtonId()));
                if (index < 0) return;
                GlobalAgePolicy.Band[] bands = {GlobalAgePolicy.Band.UNDER_13,
                        GlobalAgePolicy.Band.TEEN, GlobalAgePolicy.Band.ADULT};
                GlobalAgePolicy.declare(this, bands[index]);
                ConsentUtils.updateFirebaseAnalyticsConsent(this);
                if (GlobalAgePolicy.canEnter(this)) continueToMenu();
                else recreate();
            });
            content.addView(next);
        }
        display(content);
    }

    private void continueToMenu() {
        startActivity(new Intent(this, MenuActivity.class));
        finish();
    }
}
