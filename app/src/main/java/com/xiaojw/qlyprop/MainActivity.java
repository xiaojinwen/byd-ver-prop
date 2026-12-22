package com.xiaojw.qlyprop;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private static final String ACTION_PING = "com.xiaojw.qlyprop.ACTION_PING";
    private static final String ACTION_PONG = "com.xiaojw.qlyprop.ACTION_PONG";
    private static final String TARGET_PKG = "com.byd.clientstatuscollectionservice";
    private static final long PING_TIMEOUT = 1500L;

    private TextView statusView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private BroadcastReceiver pongReceiver;
    private boolean pongRegistered;
    private String pendingRid;

    private static final String[][] MAP = {
            {"13（Di3.0）", "13.1.22.2605271.1", "Di3.0_USER_SIGN_SM336_202605270121_Q2700"},
            {"15（Di3.0）", "15.1.22.2605271.1", "Di3.0_USER_SIGN_SM312_202605270811_Q2700"},
            {"18（Di3.0_1for2）", "18.1.2.2604230.1", "Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700"},
            {"21（Di4.0_1for2）", "21.1.2.2601220.1", "Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311"},
    };

    @Override
    protected void onResume() {
        super.onResume();
        registerPongReceiver();
        refreshStatus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        cancelPendingPing();
        unregisterPongReceiver();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));

        TextView title = new TextView(this);
        title.setText("千里眼属性伪装（LSPosed）");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setPadding(0, dp(14), 0, 0);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        statusView.setText("当前状态：点击「刷新状态」检测\n");
        root.addView(statusView);

        Button refresh = new Button(this);
        refresh.setText("刷新状态");
        refresh.setOnClickListener(new android.view.View.OnClickListener() {
            @Override
            public void onClick(android.view.View v) {
                refreshStatus();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        root.addView(refresh, lp);

        TextView info = new TextView(this);
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        info.setPadding(0, dp(16), 0, 0);
        info.setText(buildText());
        root.addView(info);

        ScrollView sv = new ScrollView(this);
        sv.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
    }

    private void registerPongReceiver() {
        if (pongRegistered) return;
        try {
            pongReceiver = new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent == null || !ACTION_PONG.equals(intent.getAction())) return;
                    String rid = intent.getStringExtra("rid");
                    if (rid == null || !rid.equals(pendingRid)) return;
                    pendingRid = null;
                    mainHandler.removeCallbacksAndMessages(null);
                    StringBuilder sb = new StringBuilder();
                    sb.append("当前状态：已激活 ✓\n");
                    sb.append("目标进程已响应探测。\n");
                    String pkg = intent.getStringExtra("pkg");
                    String ctrl = intent.getStringExtra("ctrl");
                    String sw = intent.getStringExtra("outswver");
                    String in = intent.getStringExtra("inswver");
                    if (pkg != null && !pkg.isEmpty()) sb.append("进程：").append(pkg).append("\n");
                    if (ctrl != null && !ctrl.isEmpty()) sb.append("控制器：").append(ctrl).append("\n");
                    if (sw != null && !sw.isEmpty()) sb.append("outswver：").append(sw).append("\n");
                    if (in != null && !in.isEmpty()) sb.append("inswver：").append(in).append("\n");
                    if (statusView != null) statusView.setText(sb.toString());
                }
            };
            IntentFilter filter = new IntentFilter(ACTION_PONG);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(pongReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(pongReceiver, filter);
            }
            pongRegistered = true;
        } catch (Throwable t) {
            pongRegistered = false;
        }
    }

    private void unregisterPongReceiver() {
        if (!pongRegistered || pongReceiver == null) return;
        try {
            unregisterReceiver(pongReceiver);
        } catch (Throwable ignore) {
        }
        pongRegistered = false;
        pongReceiver = null;
    }

    private void cancelPendingPing() {
        pendingRid = null;
        mainHandler.removeCallbacksAndMessages(null);
    }

    private void refreshStatus() {
        if (statusView == null) return;
        registerPongReceiver();
        cancelPendingPing();
        final String rid = String.valueOf(System.currentTimeMillis());
        pendingRid = rid;
        statusView.setText("当前状态：检测中…\n");
        try {
            Intent ping = new Intent(ACTION_PING);
            ping.setPackage(TARGET_PKG);
            ping.putExtra("rid", rid);
            sendBroadcast(ping);
        } catch (Throwable t) {
            pendingRid = null;
            statusView.setText("当前状态：检测失败 ✗\n" + t + "\n");
            return;
        }
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (rid.equals(pendingRid)) {
                    pendingRid = null;
                    if (statusView != null) {
                        statusView.setText("当前状态：未检测到激活 ✗\n"
                                + "目标进程没有响应探测。\n"
                                + "可能原因：模块未启用、作用域未勾选目标 App，或目标 App 未在运行。\n");
                    }
                }
            }
        }, PING_TIMEOUT);
    }

    private String buildText() {
        StringBuilder sb = new StringBuilder();
        sb.append("当前系统属性（模块外原始值）：\n");
        sb.append("outswver = ").append(getprop("apps.setting.product.outswver")).append("\n");
        sb.append("inswver  = ").append(getprop("apps.setting.product.inswver")).append("\n");
        sb.append("vehicle  = ").append(getprop("ro.vehicle.type")).append("\n\n");
        sb.append("使用步骤：\n");
        sb.append("1. 在 LSPosed 管理器中启用本模块；\n");
        sb.append("2. 在模块的「作用域」里确认已勾选目标 App；\n");
        sb.append("3. 强制停止目标 App 后重新打开（必要时重启）；\n");
        sb.append("4. 点「刷新状态」会向目标 App 进程发一次探测：收到回复显示已激活，1.5 秒内没回复显示未激活（模块未启用、作用域未勾选或目标 App 未运行）。\n\n");
        sb.append("说明：模块只拦截目标 App 进程内 Java 层对 SystemProperties 的读取，");
        sb.append("按控制器自动识别并返回下表中的 inswver / outswver；");
        sb.append("不会改动系统属性，也不影响其它 App。若目标 App 用 native/getprop 读取，则本模块不生效。\n\n");
        sb.append("即使系统原本没有这两个属性，只要组件在作用域内也会被拦截并返回伪装值：\n");
        sb.append("· 识别不到控制器时默认按 13 控制器（13.1.22.2605271.1 / SM336）；\n");
        sb.append("· 可用 persist.qlyprop.ctrl=15 等（13/15/18/21）手动指定控制器。\n\n");
        sb.append("自动识别映射：\n");
        for (String[] r : MAP) {
            sb.append("· ").append(r[0]).append("\n  outswver: ").append(r[1])
              .append("\n  inswver:  ").append(r[2]).append("\n");
        }
        return sb.toString();
    }

    private static String getprop(String key) {
        BufferedReader br = null;
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"getprop", key});
            br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = br.readLine();
            p.waitFor();
            if (line == null || line.trim().isEmpty()) return "(空)";
            return line.trim();
        } catch (Throwable t) {
            return "(读取失败: " + t.getMessage() + ")";
        } finally {
            try { if (br != null) br.close(); } catch (Exception ignore) {}
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
