#!/system/bin/sh
# One-shot recovery installed by uninstall.sh only.
STATE=/data/adb/igquota_state
while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done
sh "$STATE/rescue/recover.sh" || exit 1
apk="$(pm path --user 0 local.igquota.observer | sed -n 's/^package://p' | head -n 1)"
if [ -n "$apk" ] && cmp -s "$apk" "$STATE/rescue/observer.apk"; then pm uninstall --user 0 local.igquota.observer | grep -q Success || exit 1; fi
rm -rf /data/adb/igquota_state
rm -f /data/adb/service.d/igquota_cleanup.sh

