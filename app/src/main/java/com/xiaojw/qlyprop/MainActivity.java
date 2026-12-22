package com.xiaojw.qlyprop;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private TextView statusView;

    private static final String[][] MAP = {
            {"13（Di3.0）", "13.1.22.2605271.1", "Di3.0_USER_SIGN_SM336_202605270121_Q2700"},
            {"15（Di3.0）", "15.1.22.2605271.1", "Di3.0_USER_SIGN_SM312_202605270811_Q2700"},
            {"18（Di3.0_1for2）", "18.1.2.2604230.1", "Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700"},
            {"21（Di4.0_1for2）", "21.1.2.2601220.1", "Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311"},
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (statusView != null) statusView.setText(buildStatus());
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
        statusView.setText(buildStatus());
        root.addView(statusView);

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

    private String buildStatus() {
        SharedPreferences sp = getSharedPreferences("qlyprop_state", MODE_PRIVATE);
        long ts = sp.getLong("last_active_ts", 0L);
        String pkg = sp.getString("last_active_pkg", "");
        int cnt = sp.getInt("active_count", 0);
        StringBuilder sb = new StringBuilder();
        if (ts <= 0) {
            sb.append("当前状态：未检测到激活\n");
            sb.append("还没有任何目标 App 进程加载过本模块。\n");
            sb.append("请确认已在 LSPosed 中启用本模块，并在作用域中勾选目标 App，然后强行停止并重新打开目标 App。");
        } else {
            sb.append("当前状态：已激活 ✓\n");
            sb.append("最后激活时间：").append(android.text.format.DateFormat.format("yyyy-MM-dd HH:mm:ss", ts)).append("\n");
            if (pkg != null && !pkg.isEmpty()) {
                sb.append("最后激活进程：").append(pkg).append("\n");
            }
            sb.append("累计激活次数：").append(cnt);
        }
        return sb.toString();
    }

    private String buildText() {
        StringBuilder sb = new StringBuilder();
        sb.append("当前系统属性（模块外原始值）：\n");
        sb.append("outswver = ").append(getprop("apps.setting.product.outswver")).append("\n");
        sb.append("inswver  = ").append(getprop("apps.setting.product.inswver")).append("\n");
        sb.append("vehicle  = ").append(getprop("ro.vehicle.type")).append("\n\n");
        sb.append("使用步骤：\n");
        sb.append("1. 在 LSPosed 管理器中启用本模块；\n");
        sb.append("2. 在模块的「作用域」里勾选需要读取伪装版本的目标 App；\n");
        sb.append("3. 强制停止目标 App 后重新打开（必要时重启）。\n\n");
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
