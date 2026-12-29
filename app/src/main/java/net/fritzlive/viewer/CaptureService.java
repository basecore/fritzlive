package net.fritzlive.viewer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

public final class CaptureService extends Service {
    static final String STOP = "net.fritzlive.viewer.STOP";
    private static final String CHANNEL = "capture";
    private static final int ID = 41;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private NotificationManager nm;
    private PowerManager.WakeLock wakeLock;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!Engine.I.isRunning()) { stopSelf(); return; }
            nm.notify(ID, build());
            handler.postDelayed(this, 5000);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "FritzLive Mitschnitt", NotificationManager.IMPORTANCE_LOW));
        Notification n = build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(ID, n);
        if (intent != null && STOP.equals(intent.getAction())) {
            Engine.I.stop();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (wakeLock == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fritzlive:capture");
            wakeLock.acquire();
        }
        if (!Engine.I.hasPassword()) {
            android.content.SharedPreferences sp = getSharedPreferences("viewer", MODE_PRIVATE);
            Engine.I.configure(sp.getString("ip", "192.168.178.1"), sp.getString("user", ""),
                    Vault.load(this), sp.getString("iface", "1-lan"));
        }
        if (!Engine.I.hasPassword()) {
            stopSelf();
            return START_NOT_STICKY;
        }
        Engine.I.start(getApplicationContext());
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 5000);
        return START_STICKY;
    }

    private Notification build() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent po = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Intent stop = new Intent(this, CaptureService.class).setAction(STOP);
        PendingIntent ps = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action action = new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_live), "Stopp", ps).build();
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_live)
                .setContentTitle("FritzLive")
                .setContentText(Engine.I.statusLine())
                .setOngoing(true)
                .setContentIntent(po)
                .addAction(action)
                .build();
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        Engine.I.stop();
        super.onDestroy();
    }
}
