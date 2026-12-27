package com.x1y9.app;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { PenBridgeService.start(c); }
}
