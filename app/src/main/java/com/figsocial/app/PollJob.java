package com.figsocial.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

// Yedek: uygulama kapaliyken, servis calismiyorsa yaklasik 15 dakikada bir kontrol eder.
public class PollJob extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(() -> {
            try {
                Checker.run(this, 30000);
            } catch (Exception ignored) {
                // Ag hatasi: bir sonraki turda yeniden denenir.
            }
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
