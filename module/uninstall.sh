#!/system/bin/sh
MODDIR=${0%/*}
STATE=/data/adb/igquota_state
umask 077
mkdir -p "$STATE/rescue" /data/adb/service.d || exit 1
touch "$STATE/stop"
cp "$MODDIR/engine.jar" "$MODDIR/recover.sh" "$MODDIR/observer.apk" "$STATE/rescue/" || exit 1
chmod 0444 "$STATE/rescue/engine.jar"
# KernelSU may prune modules before Package Manager is available.
dst=/data/adb/service.d/igquota_cleanup.sh
cp "$MODDIR/cleanup-after-boot.sh" "$dst.new" && chmod 0700 "$dst.new" && mv -f "$dst.new" "$dst" || exit 1
if [ "$(getprop sys.boot_completed)" = 1 ]; then sh "$dst"; fi


