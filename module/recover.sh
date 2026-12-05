#!/system/bin/sh
# Run in a booted Android root shell; works even with all modules disabled.
DIR=${0%/*}
STATE=/data/adb/igquota_state
[ "$(id -u)" = 0 ] || exit 1
[ -d "$STATE" ] || exit 0
umask 077
touch "$STATE/stop" || exit 1
export CLASSPATH="$DIR/engine.jar"
/system/bin/app_process /system/bin local.igquota.root.Main cleanup

