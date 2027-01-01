package com.edisound.player.service;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;

/**
 * Handles media button events from wired headsets and BlackBerry hardware media keys.
 */
public class MediaButtonReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_MEDIA_BUTTON.equals(intent.getAction())) {
            KeyEvent event = (KeyEvent) intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
            if (event == null || event.getAction() != KeyEvent.ACTION_DOWN) return;

            Intent serviceIntent = new Intent(context, PlaybackService.class);
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_HEADSETHOOK:
                    serviceIntent.setAction(PlaybackService.ACTION_TOGGLE_PLAY);
                    context.startService(serviceIntent);
                    break;
                case KeyEvent.KEYCODE_MEDIA_PLAY:
                    serviceIntent.setAction(PlaybackService.ACTION_PLAY);
                    context.startService(serviceIntent);
                    break;
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                    serviceIntent.setAction(PlaybackService.ACTION_PAUSE);
                    context.startService(serviceIntent);
                    break;
                case KeyEvent.KEYCODE_MEDIA_NEXT:
                    serviceIntent.setAction(PlaybackService.ACTION_NEXT);
                    context.startService(serviceIntent);
                    break;
                case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    serviceIntent.setAction(PlaybackService.ACTION_PREV);
                    context.startService(serviceIntent);
                    break;
            }
        }
    }
}
