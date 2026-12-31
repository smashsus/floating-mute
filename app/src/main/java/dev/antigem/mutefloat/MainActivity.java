package dev.antigem.mutefloat;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String KEY_ASKED = "asked";
    private boolean asked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) asked = savedInstanceState.getBoolean(KEY_ASKED, false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_ASKED, asked);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Settings.canDrawOverlays(this)) {
            startMuteService();
            finish();
            return;
        }
        if (!asked) {
            asked = true;
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivity(i);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
                } catch (Exception e2) {
                    Toast.makeText(this, "Allow display over other apps in settings", Toast.LENGTH_LONG).show();
                    finish();
                }
            }
        } else {
            // Came back without granting the permission.
            finish();
        }
    }

    private void startMuteService() {
        Intent i = new Intent(this, MuteService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(i);
        } else {
            startService(i);
        }
        Toast.makeText(this, "Floating mute button is on", Toast.LENGTH_SHORT).show();
    }
}
