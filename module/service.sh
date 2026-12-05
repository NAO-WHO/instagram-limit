#!/system/bin/sh
MODDIR=${0%/*}
STATE=/data/adb/igquota_state
umask 077
mkdir -p "$STATE" || exit 1
chmod 700 "$STATE"
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done
[ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ] || exit 0
# A recovery request remains in force until a deliberate reinstall.
[ ! -f "$STATE/stop" ] || exit 0
export CLASSPATH="$MODDIR/engine.jar"
i=0
while [ "$i" -lt 3 ] && [ ! -f "$STATE/stop" ] && [ ! -f "$MODDIR/disable" ] && [ ! -f "$MODDIR/remove" ]; do
  /system/bin/app_process /system/bin --nice-name=igquota-engine local.igquota.root.Main run >> "$STATE/engine.log" 2>&1 && break
  i=$((i+1))
  sleep 3
done

