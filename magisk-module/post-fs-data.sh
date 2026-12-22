#!/system/bin/sh
# 千里眼版本伪装 · post-fs-data 阶段（zygote 启动前，最早时机）
# 自动识别控制器，把车机上报给云端的系统版本号改掉：
#   13 控制器（Di3.0 / 13.1.22）       -> 13.1.22.2605271.1 / Di3.0_USER_SIGN_SM336_202605270121_Q2700
#   15 控制器（Di3.0 / 15.1.22）       -> 15.1.22.2605271.1 / Di3.0_USER_SIGN_SM312_202605270811_Q2700
#   18 控制器（Di3.0_1for2 / 18.1.2）  -> 18.1.2.2604230.1  / Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700
#   21 控制器（Di4.0_1for2 / 21.1.2）  -> 21.1.2.2601220.1  / Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311
# 注意：本文件必须 LF 换行（CRLF 会让 sh 把 \r 当参数，脚本直接跑不起来）
MODDIR=${0%/*}
LOG="$MODDIR/qlyver.log"

# 13 控制器（Di3.0 / 13.1.22）目标版本
T13_SW="13.1.22.2605271.1"
T13_IN="Di3.0_USER_SIGN_SM336_202605270121_Q2700"
# 15 控制器（Di3.0 / 15.1.22）目标版本
T15_SW="15.1.22.2605271.1"
T15_IN="Di3.0_USER_SIGN_SM312_202605270811_Q2700"
# 18 控制器（Di3.0_1for2 / 18.1.2）目标版本
T18_SW="18.1.2.2604230.1"
T18_IN="Di3.0_1for2_USER_SIGN_S2423_202604230013_Q2700"
# 21 控制器（Di4.0_1for2 / 21.1.2）目标版本
T21_SW="21.1.2.2601220.1"
T21_IN="Di4.0_1for2_USER_SIGN_SD426_202601221624_Q0311"

log() {
    echo "[$(date '+%m-%d %H:%M:%S')] $*" >> "$LOG"
    if [ "$(wc -c < "$LOG" 2>/dev/null)" -gt 65536 ]; then
        tail -c 32768 "$LOG" > "$LOG.tmp" && mv "$LOG.tmp" "$LOG"
    fi
}

# 识别控制器：优先 outswver 前缀（13./15./18./21.），其次 inswver，最后 ro.vehicle.type
detect() {
    SWVER=""
    INVER=""
    CTRL=""
    cur=$(getprop apps.setting.product.outswver 2>/dev/null)
    curin=$(getprop apps.setting.product.inswver 2>/dev/null)
    vt=$(getprop ro.vehicle.type 2>/dev/null)
    # 兜底：属性还没加载出来时，直接读系统 /system/etc/system.prop 文件
    if [ -z "$cur" ] && [ -f /system/etc/system.prop ]; then
        cur=$(grep -m1 outswver /system/etc/system.prop 2>/dev/null | cut -d= -f2 | tr -d ' \r')
    fi
    case "$cur" in
        21.*) CTRL=21 ;;
        18.*) CTRL=18 ;;
        15.*) CTRL=15 ;;
        13.*) CTRL=13 ;;
    esac
    if [ -z "$CTRL" ]; then
        case "$curin" in
            Di4.0*) CTRL=21 ;;
            Di3.0_1for2*) CTRL=18 ;;
        esac
    fi
    if [ -z "$CTRL" ]; then
        case "$vt" in
            Di4*) CTRL=21 ;;
        esac
    fi
    case "$CTRL" in
        21) SWVER="$T21_SW"; INVER="$T21_IN" ;;
        18) SWVER="$T18_SW"; INVER="$T18_IN" ;;
        15) SWVER="$T15_SW"; INVER="$T15_IN" ;;
        13) SWVER="$T13_SW"; INVER="$T13_IN" ;;
    esac
}

RP=$(command -v resetprop 2>/dev/null)
[ -z "$RP" ] && [ -x /data/adb/magisk/resetprop ] && RP=/data/adb/magisk/resetprop

apply() {
    if [ -n "$RP" ]; then
        "$RP" -n apps.setting.product.outswver "$SWVER" 2>/dev/null
        "$RP" -n apps.setting.product.inswver "$INVER" 2>/dev/null
    else
        setprop apps.setting.product.outswver "$SWVER" 2>/dev/null
        setprop apps.setting.product.inswver "$INVER" 2>/dev/null
    fi
}

detect
if [ -z "$SWVER" ]; then
    log "post-fs-data: unsupported ctrl, skip (outswver=[$(getprop apps.setting.product.outswver 2>/dev/null)] inswver=[$(getprop apps.setting.product.inswver 2>/dev/null)] type=[$(getprop ro.vehicle.type 2>/dev/null)])"
    exit 0
fi
apply
log "post-fs-data: ctrl=$CTRL resetprop=$RP outswver=$(getprop apps.setting.product.outswver 2>/dev/null) inswver=$(getprop apps.setting.product.inswver 2>/dev/null)"
