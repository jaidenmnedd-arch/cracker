package com.fuel.tracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Notifier.REMIND.equals(i.getAction())) Notifier.remind(c);
        Notifier.update(c);
        Notifier.schedule(c);
    }
}
