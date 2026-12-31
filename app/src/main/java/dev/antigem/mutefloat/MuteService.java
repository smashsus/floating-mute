package dev.antigem.mutefloat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.ImageView;

public class MuteService extends Service {
    private static final String CHANNEL_ID = "mute_button";
    private static final int NOTIF_ID = 41;
    static final String ACTION_STOP = "dev.antigem.mutefloat.ACTION_STOP";

    private static final int[] STREAMS = {
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_RING,
            AudioManager.STREAM_ALARM,
            AudioManager.STREAM_NOTIFICATION,
            AudioManager.STREAM_SYSTEM
    };

    private WindowManager wm;
    private ImageView button;
    private WindowManager.LayoutParams params;
    private AudioManager audio;
    private boolean muted = false;
    private int buttonSize;
    private int edgeMargin;
    private int screenW;
    private int screenH;
    private int touchSlop;

    @Override
    public void onCreate() {
        super.onCreate();
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        buttonSize = dp(56);
        edgeMargin = dp(4);
        updateScreenSize();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startForeground(NOTIF_ID, buildNotification());
        if (button == null) showButton();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateScreenSize();
        if (button != null && params != null) {
            params.x = clamp(params.x, edgeMargin, maxX());
            params.y = clamp(params.y, edgeMargin, maxY());
            wm.updateViewLayout(button, params);
        }
    }

    @Override
    public void onDestroy() {
        if (button != null) {
            try {
                wm.removeViewImmediate(button);
            } catch (Exception ignored) {
            }
            button = null;
        }
        if (muted) {
            applyMute(false);
            muted = false;
        }
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void updateScreenSize() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowManager w = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            Rect r = w.getCurrentWindowMetrics().getBounds();
            screenW = r.width();
            screenH = r.height();
        } else {
            screenW = getResources().getDisplayMetrics().widthPixels;
            screenH = getResources().getDisplayMetrics().heightPixels;
        }
    }

    private int maxX() {
        return Math.max(edgeMargin, screenW - buttonSize - edgeMargin);
    }

    private int maxY() {
        return Math.max(edgeMargin, screenH - buttonSize - edgeMargin);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private void showButton() {
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);

        button = new ImageView(this);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dp(14);
        button.setPadding(pad, pad, pad, pad);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        params = new WindowManager.LayoutParams(
                buttonSize, buttonSize, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;

        // Reflect the actual stream state if the service was restarted.
        try {
            muted = audio.isStreamMute(AudioManager.STREAM_MUSIC);
        } catch (Exception e) {
            muted = false;
        }

        params.x = maxX();
        params.y = clamp((int) (screenH * 0.28f), edgeMargin, maxY());
        render();

        button.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX, downRawY;
            private int startX, startY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = e.getRawX();
                        downRawY = e.getRawY();
                        startX = params.x;
                        startY = params.y;
                        dragging = false;
                        v.setAlpha(0.7f);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        int dx = Math.round(e.getRawX() - downRawX);
                        int dy = Math.round(e.getRawY() - downRawY);
                        if (!dragging && dx * dx + dy * dy > touchSlop * touchSlop) {
                            dragging = true;
                            v.setAlpha(1f);
                        }
                        if (dragging) {
                            params.x = clamp(startX + dx, edgeMargin, maxX());
                            params.y = clamp(startY + dy, edgeMargin, maxY());
                            wm.updateViewLayout(button, params);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        v.setAlpha(1f);
                        if (dragging) {
                            dragging = false;
                            // Snap to the nearest side edge.
                            params.x = (params.x + buttonSize / 2 < screenW / 2) ? edgeMargin : maxX();
                            wm.updateViewLayout(button, params);
                        } else {
                            toggleMute();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        v.setAlpha(1f);
                        dragging = false;
                        return true;
                }
                return false;
            }
        });

        wm.addView(button, params);
    }

    private void render() {
        button.setImageResource(muted ? R.drawable.ic_speaker_off : R.drawable.ic_speaker_on);
        button.setBackgroundResource(muted ? R.drawable.bg_muted : R.drawable.bg_unmuted);
        button.setContentDescription(getString(muted ? R.string.cd_muted : R.string.cd_unmuted));
    }

    private void toggleMute() {
        muted = !muted;
        applyMute(muted);
        render();
    }

    private void applyMute(boolean mute) {
        for (int s : STREAMS) {
            try {
                boolean streamMuted = audio.isStreamMute(s);
                if (mute == streamMuted) continue;
                audio.adjustStreamVolume(s,
                        mute ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
            } catch (Exception ignored) {
            }
        }
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }

        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        PendingIntent stopPi = PendingIntent.getService(this, 1,
                new Intent(this, MuteService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return b.setSmallIcon(R.drawable.ic_stat_mute)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(0, getString(R.string.action_remove), stopPi)
                .build();
    }
}
