#!/system/bin/sh
umask 077
STATE=/data/adb/igquota_state
case "$1" in
 status)
   [ -r "$STATE/status" ] && cat "$STATE/status"
   [ -r "$STATE/pending" ] && echo "pending=$(cut -d' ' -f2 "$STATE/pending")"
   [ -r "$STATE/appearance" ] && cat "$STATE/appearance"
   echo "now=$(date +%s)"
   echo "currentBoot=$(cat /proc/sys/kernel/random/boot_id)"
   ;;
 settings) am start --user 0 -a android.settings.ACCESSIBILITY_SETTINGS >/dev/null ;;
 save)
   case "$2" in 0|[1-9]|[1-5][0-9]|60) ;; *) exit 2;; esac
   [ -d "$STATE" ] || exit 3
   printf '%s %s\n' "$(cat /proc/sys/kernel/random/boot_id)" "$2" > "$STATE/pending.$$" && mv -f "$STATE/pending.$$" "$STATE/pending"
   ;;
 appearance)
   case "$2" in en|ru) ;; *) exit 2;; esac
   [ "$#" -eq 3 ] || exit 2
   case "$3" in -) name='' ;; *[!0-9a-f]*) exit 2 ;; *) name="$3";; esac
   [ "${#name}" -le 320 ] && [ "$((${#name} % 2))" -eq 0 ] || exit 2
   [ -d "$STATE" ] || exit 3
   printf 'lang=%s\nname=%s\n' "$2" "$name" > "$STATE/appearance.$$" &&
     mv -f "$STATE/appearance.$$" "$STATE/appearance"
   ;;
 log)
   for f in "$STATE/events.old" "$STATE/events.log"; do
     if [ -r "$f" ]; then cat "$f"; fi
   done
   ;;
 *) exit 2;;
esac

