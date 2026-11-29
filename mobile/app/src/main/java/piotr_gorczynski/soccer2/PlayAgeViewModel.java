package piotr_gorczynski.soccer2;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/** Survives rotation without issuing a second Play sharing prompt. No saved-state age data. */
public class PlayAgeViewModel extends ViewModel {
    private final MutableLiveData<PlayAgeSignalsClient.Decision> result = new MutableLiveData<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int generation;
    private boolean started;
    boolean returningFromPlay;
    LiveData<PlayAgeSignalsClient.Decision> result() { return result; }

    void start(Activity activity, PlayAgeSignalsClient client, boolean retry) {
        if (started && !retry) return;
        started = true;
        PlayAgeAccess.reset();
        int request = ++generation;
        result.setValue(null);
        handler.postDelayed(() -> complete(request,
                new PlayAgeSignalsClient.Decision(PlayAgeSignalsClient.Outcome.RETRY, false)), 30_000);
        try {
            client.check(activity, decision -> complete(request, decision), () -> generation == request);
        } catch (RuntimeException ignored) {
            complete(request, new PlayAgeSignalsClient.Decision(PlayAgeSignalsClient.Outcome.RETRY, false));
        }
    }

    private void complete(int request, PlayAgeSignalsClient.Decision decision) {
        if (generation != request) return;
        ++generation; // Reject late callbacks after a timeout/retry/first completion.
        result.setValue(decision);
    }

    @Override protected void onCleared() {
        ++generation;
        handler.removeCallbacksAndMessages(null);
    }
}
