package com.realtek.crossshare;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootCompletedReceiver extends BroadcastReceiver {

    private static final String TAG = "CrossshareBootCompletedReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        LogUtils.d(TAG, "Received action: " + action);
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            startBackgroundService(context);
        }
    }

    private void startBackgroundService(Context context) {
        try {
            Intent serviceIntent = new Intent(context, FloatClipboardService.class);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
            LogUtils.d(TAG, "Background service started");
        } catch (Exception e) {
            LogUtils.e(TAG, "Failed to start background service: " + e.getMessage());
        }
    }

}
