package com.xiaojw.qlyprop;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.util.Log;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.lang.reflect.Member;
import java.lang.reflect.Method;

/**
 * LSPosed 模块：在目标 App 进程内拦截 android.os.SystemProperties 的读取，
 * 按车机控制器型号返回伪装后的 apps.setting.product.inswver / outswver。
 * 自动识别逻辑与 Magisk 版 v1.3 保持一致，只改 Java 层读取结果，不修改系统属性本身。
 */
public class QlyPropHook implements IXposedHookLoadPackage {

    private static final String TAG = "QlyProp";
    private static final String KEY_OUT = "apps.setting.product.outswver";
    private static final String KEY_IN = "apps.setting.product.inswver";
    private static final String KEY_VEH = "ro.vehicle.type";
    private static final String KEY_FORCE_CTRL = "persist.qlyprop.ctrl";
    private static final String DEFAULT_CTRL = "13";

    private static final String[] T13 = {"13.1.22.2605271.1", "Di3.0_USER_SIGN_SM336_202605270121_Q2700"};
    private static final String[] T15 = {"15.1.22.2605271.1", "Di3.0_USER_SIGN_SM312_202605270811_Q2700"};
    private static final String[] T18 = {"18.1.2.2604230.1", "Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700"};
    private static final String[] T21 = {"21.1.2.2601220.1", "Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311"};

    private static final String ACTION_PING = "com.xiaojw.qlyprop.ACTION_PING";
    private static final String ACTION_PONG = "com.xiaojw.qlyprop.ACTION_PONG";
    private static volatile boolean sPingReceiverRegistered;
    private static volatile boolean sInit;
    private static volatile Method sGetMethod;
    private static volatile String sCtrl;
    private static volatile String sSw;
    private static volatile String sIn;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if ("com.xiaojw.qlyprop".equals(lpparam.packageName)) return;

        Class<?> sp = null;
        try {
            sp = XposedHelpers.findClass("android.os.SystemProperties", lpparam.classLoader);
        } catch (Throwable t) {
            // 某些 ROM 的类加载器里取不到，再从系统 ClassLoader / 引导类里找
            try {
                sp = Class.forName("android.os.SystemProperties", false, ClassLoader.getSystemClassLoader());
            } catch (Throwable t2) {
                XposedBridge.log(TAG + ": SystemProperties not found in " + lpparam.packageName + ": " + t2);
                return;
            }
        }
        if (sp == null) return;

        try {
            sGetMethod = XposedHelpers.findMethodExact(sp, "get", String.class);
        } catch (Throwable t) {
            try {
                sGetMethod = XposedHelpers.findMethodExact(sp, "get", String.class, String.class);
            } catch (Throwable ignore) {
                sGetMethod = null;
            }
        }

        try {
            XposedBridge.hookAllMethods(sp, "get", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!(param.method instanceof Method)) return;
                    Method m = (Method) param.method;
                    if (m.getReturnType() != String.class) return;
                    if (param.args == null || param.args.length < 1 || !(param.args[0] instanceof String)) return;
                    String key = (String) param.args[0];
                    if (!KEY_OUT.equals(key) && !KEY_IN.equals(key)) return;

                    ensureInit(param.method);
                    if (sSw == null || sIn == null) return;

                    if (KEY_OUT.equals(key)) {
                        param.setResult(sSw);
                    } else {
                        param.setResult(sIn);
                    }
                }
            });
            Log.i(TAG, "hooked SystemProperties.get in " + lpparam.packageName);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook failed in " + lpparam.packageName + ": " + t);
        }

        // 兼容通过 Settings.System / Settings.Global / Settings.Secure 读取同名键的应用
        hookSettings(lpparam, "android.provider.Settings$System");
        hookSettings(lpparam, "android.provider.Settings$Global");
        hookSettings(lpparam, "android.provider.Settings$Secure");

        registerPingReceiver(lpparam.packageName);
    }

    /** 在目标进程里挂一个动态接收器，仅响应模块界面按需发来的探测，不做周期心跳。 */
    private void registerPingReceiver(final String pkg) {
        if (sPingReceiverRegistered) return;
        try {
            XposedBridge.hookAllMethods(Application.class, "onCreate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (sPingReceiverRegistered) return;
                    Application app = (Application) param.thisObject;
                    if (app == null) return;
                    try {
                        BroadcastReceiver receiver = new BroadcastReceiver() {
                            @Override
                            public void onReceive(Context context, Intent intent) {
                                if (intent == null || !ACTION_PING.equals(intent.getAction())) return;
                                try {
                                    final Context appCtx = context.getApplicationContext() == null ? context : context.getApplicationContext();
                                    final String rid = intent.getStringExtra("rid");
                                    // 首次回复要查询原始属性，放到子线程避免阻塞主线程
                                    new Thread(new Runnable() {
                                        @Override
                                        public void run() {
                                            try {
                                                if (!sInit && sGetMethod != null) ensureInit(sGetMethod);
                                                Intent reply = new Intent(ACTION_PONG);
                                                reply.setPackage("com.xiaojw.qlyprop");
                                                reply.putExtra("rid", rid);
                                                reply.putExtra("pkg", pkg);
                                                reply.putExtra("ctrl", sCtrl == null ? "" : sCtrl);
                                                reply.putExtra("outswver", sSw == null ? "" : sSw);
                                                reply.putExtra("inswver", sIn == null ? "" : sIn);
                                                appCtx.sendBroadcast(reply);
                                            } catch (Throwable t) {
                                                XposedBridge.log(TAG + ": ping reply failed: " + t);
                                            }
                                        }
                                    }, "qlyprop-ping").start();
                                } catch (Throwable t) {
                                    XposedBridge.log(TAG + ": ping reply failed: " + t);
                                }
                            }
                        };
                        IntentFilter filter = new IntentFilter(ACTION_PING);
                        if (Build.VERSION.SDK_INT >= 33) {
                            app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
                        } else {
                            app.registerReceiver(receiver, filter);
                        }
                        sPingReceiverRegistered = true;
                        XposedBridge.log(TAG + ": ping receiver registered in " + pkg);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + ": register ping receiver failed in " + pkg + ": " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hook Application.onCreate failed: " + t);
        }
    }

    private void hookSettings(XC_LoadPackage.LoadPackageParam lpparam, String className) {
        try {
            Class<?> cls = XposedHelpers.findClass(className, lpparam.classLoader);
            XposedBridge.hookAllMethods(cls, "getString", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    if (!(param.method instanceof Method)) return;
                    Method m = (Method) param.method;
                    if (m.getReturnType() != String.class) return;
                    if (param.args == null || param.args.length < 2 || !(param.args[1] instanceof String)) return;
                    String key = (String) param.args[1];
                    if (!KEY_OUT.equals(key) && !KEY_IN.equals(key)) return;

                    Method gm = sGetMethod;
                    if (gm == null) return;
                    ensureInit(gm);
                    if (sSw == null || sIn == null) return;

                    param.setResult(KEY_OUT.equals(key) ? sSw : sIn);
                }
            });
        } catch (Throwable t) {
            // 某些 ROM 没有 Secure/Global 或隐藏 API 限制，忽略即可
        }
    }

    private static void ensureInit(Member method) {
        if (sInit) return;
        synchronized (QlyPropHook.class) {
            if (sInit) return;
            try {
                String out = origGet(method, KEY_OUT);
                String in = origGet(method, KEY_IN);
                String veh = origGet(method, KEY_VEH);
                String force = origGet(method, KEY_FORCE_CTRL);
                detect(out, in, veh, force);
                sInit = true;
                XposedBridge.log(TAG + ": ctrl=" + sCtrl + " outswver->" + sSw + " inswver->" + sIn);
            } catch (Throwable t) {
                XposedBridge.log(TAG + ": detect failed: " + t);
                sInit = true; // 避免每次读取都重试
            }
        }
    }

    private static String origGet(Member method, String key) {
        try {
            int n = ((Method) method).getParameterTypes().length;
            Object[] args = n <= 1 ? new Object[]{key} : new Object[]{key, ""};
            Object r = XposedBridge.invokeOriginalMethod(method, null, args);
            return r == null ? "" : r.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static void detect(String out, String in, String veh, String force) {
        String ctrl = null;
        // 1) 系统里可能根本没有这两个属性：优先支持用 persist.qlyprop.ctrl 手动指定控制器
        if (force != null) {
            String f = force.trim();
            if ("13".equals(f) || "15".equals(f) || "18".equals(f) || "21".equals(f)) ctrl = f;
        }
        // 2) 按原规则从真实属性识别
        if (ctrl == null && out != null) {
            if (out.startsWith("21.")) ctrl = "21";
            else if (out.startsWith("18.")) ctrl = "18";
            else if (out.startsWith("15.")) ctrl = "15";
            else if (out.startsWith("13.")) ctrl = "13";
        }
        if (ctrl == null && in != null) {
            if (in.startsWith("Di4.0")) ctrl = "21";
            else if (in.startsWith("Di3.0_1for2")) ctrl = "18";
        }
        if (ctrl == null && veh != null && veh.startsWith("Di4")) ctrl = "21";
        // 3) 都识别不到（例如系统原本没有这两个属性）时使用兜底默认控制器
        if (ctrl == null) ctrl = DEFAULT_CTRL;

        sCtrl = ctrl;
        if ("21".equals(ctrl)) {
            sSw = T21[0]; sIn = T21[1];
        } else if ("18".equals(ctrl)) {
            sSw = T18[0]; sIn = T18[1];
        } else if ("15".equals(ctrl)) {
            sSw = T15[0]; sIn = T15[1];
        } else if ("13".equals(ctrl)) {
            sSw = T13[0]; sIn = T13[1];
        } else {
            sSw = null; sIn = null;
        }
    }
}
