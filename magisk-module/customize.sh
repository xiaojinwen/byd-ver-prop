SKIPUNZIP=0

ui_print "**************************************"
ui_print " 千里眼版本伪装（13 / 15 / 18 / 21 控制器）"
ui_print "**************************************"

# 识别控制器
# 顺序：outswver 前缀（13./15./18./21.）-> inswver -> ro.vehicle.type
# 升级安装时 outswver 可能是上次伪装后的值（前缀不变），照样能识别
SWVER=""
INVER=""
CTRL=""
cur=$(getprop apps.setting.product.outswver 2>/dev/null)
curin=$(getprop apps.setting.product.inswver 2>/dev/null)
vt=$(getprop ro.vehicle.type 2>/dev/null)
# 兜底：属性读不到时直接读系统 /system/etc/system.prop 文件
if [ -z "$cur" ] && [ -f /system/etc/system.prop ]; then
    cur=$(grep -m1 outswver /system/etc/system.prop 2>/dev/null | cut -d= -f2 | tr -d ' \r')
fi
case "$cur" in
    21.*) CTRL="21" ;;
    18.*) CTRL="18" ;;
    15.*) CTRL="15" ;;
    13.*) CTRL="13" ;;
esac
if [ -z "$CTRL" ]; then
    case "$curin" in
        Di4.0*) CTRL="21" ;;
        Di3.0_1for2*) CTRL="18" ;;
    esac
fi
if [ -z "$CTRL" ]; then
    case "$vt" in
        Di4*) CTRL="21" ;;
    esac
fi

case "$CTRL" in
    21)
        SWVER="21.1.2.2601220.1"
        INVER="Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311"
        ;;
    18)
        SWVER="18.1.2.2604230.1"
        INVER="Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700"
        ;;
    15)
        SWVER="15.1.22.2605271.1"
        INVER="Di3.0_USER_SIGN_SM312_202605270811_Q2700"
        ;;
    13)
        SWVER="13.1.22.2605271.1"
        INVER="Di3.0_USER_SIGN_SM336_202605270121_Q2700"
        ;;
esac

# 按控制器写入 system.prop（Magisk 原生属性加载）
if [ -n "$CTRL" ]; then
    cat > "$MODPATH/system.prop" <<EOF
# 安装时按控制器生成：ctrl=$CTRL（$(date '+%Y-%m-%d %H:%M:%S')）
apps.setting.product.outswver=$SWVER
apps.setting.product.inswver=$INVER
EOF
    ui_print "- 识别到 $CTRL 控制器，写入 system.prop："
    ui_print "    outswver=$SWVER"
    ui_print "    inswver=$INVER"
else
    ui_print "! 未识别到控制器（13 / 15 / 18 / 21），system.prop 保持为空模板"
    ui_print "  post-fs-data.sh 开机时会再动态尝试"
fi

# 清掉上次安装留下的旧日志
rm -f "$MODPATH/qlyver.log" 2>/dev/null

set_perm_recursive $MODPATH 0 0 0755 0644
for f in post-fs-data.sh service.sh; do
    [ -f "$MODPATH/$f" ] && set_perm "$MODPATH/$f" 0 0 0755
done

ui_print "- 安装完成，重启后生效"
