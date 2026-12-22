package com.xiaojw.qlyprop;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** 接收 Hook 进程发来的激活心跳，持久化保存最后激活时间与包名。 */
public class StateReceiver extends BroadcastReceiver {
    public static final String ACTION_ACTIVE = "com.xiaojw.qlyprop.ACTION_HOOK_ACTIVE";
    private static final String PREFS = "qlyprop_state";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !ACTION_ACTIVE.equals(intent.getAction())) return;
        String pkg = intent.getStringExtra("pkg");
        long ts = intent.getLongExtra("ts", System.currentTimeMillis());
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit()
                .putLong("last_active_ts", ts)
                .putString("last_active_pkg", pkg == null ? "" : pkg)
                .putInt("active_count", sp.getInt("active_count", 0) + 1)
                .commit();
    }
}
