package com.takeruf.nagi;

import android.app.Activity;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Standalone test-APK activities cannot use Kotlin runtime supplied only by the target APK. */
public final class NotificationFixtures {
    public static class Viewer extends Activity {
        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            String text;
            try (InputStream input = getContentResolver().openInputStream(getIntent().getData());
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                text = output.toString(StandardCharsets.UTF_8.name());
            } catch (Exception error) { throw new AssertionError(error); }
            TextView view = new TextView(this);
            view.setText((this instanceof ViewerA ? "A: " : "B: ") + text);
            view.setTextSize(24);
            setContentView(view);
        }
    }
    public static class ViewerA extends Viewer {}
    public static class ViewerB extends Viewer {}

    public static class Control extends Activity {
        @Override public void onCreate(Bundle state) {
            super.onCreate(state);
            if (getIntent().getBooleanExtra("reset", false))
                getPackageManager().clearPackagePreferredActivities(getPackageName());
            configure(ViewerA.class, "a");
            configure(ViewerB.class, "b");
            TextView view = new TextView(this);
            view.setText("QA viewers configured");
            view.setTextSize(24);
            setContentView(view);
        }
        private void configure(Class<?> type, String key) {
            getPackageManager().setComponentEnabledSetting(new ComponentName(this, type),
                getIntent().getBooleanExtra(key, false) ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
        }
    }
}
