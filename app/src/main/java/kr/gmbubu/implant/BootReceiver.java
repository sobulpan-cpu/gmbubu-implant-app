package kr.gmbubu.implant;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 휴대폰을 다시 켜면 알람이 지워지므로, 저장해 둔 일정으로 다시 겁니다. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            RecallScheduler.apply(c);
        }
    }
}
