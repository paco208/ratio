package io.github.paco208.ratio.ui;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;

/** Runs file work off the main thread and hands the result back to the main thread. */
public final class Background {

    public interface OnResult<T> {
        void accept(T result);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Background() {
    }

    public static <T> void run(ExecutorService executor, Callable<T> work, OnResult<T> onResult,
                               OnResult<Exception> onError) {
        executor.execute(() -> {
            try {
                T result = work.call();
                MAIN.post(() -> onResult.accept(result));
            } catch (Exception e) {
                MAIN.post(() -> onError.accept(e));
            }
        });
    }
}
