#!/system/bin/sh
umask 077
STATE=/data/adb/igquota_state
read_log() {
  for f in "$STATE/events.old" "$STATE/events.log"; do
    if [ -r "$f" ]; then cat "$f"; fi
  done
}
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
   read_log | tail -n 40
   ;;
 telegram-switch)
   case "$2" in 0|1) ;; *) exit 2;; esac
   [ -d "$STATE" ] || exit 3
   printf 'enabled=%s\n' "$2" > "$STATE/telegram-switch.$$" &&
     mv -f "$STATE/telegram-switch.$$" "$STATE/telegram-switch"
   ;;
 telegram-limit)
   case "$2" in [1-9]|10) ;; *) exit 2;; esac
   [ -d "$STATE" ] || exit 3
   printf 'limit=%s\n' "$2" > "$STATE/telegram-limit.$$" &&
     mv -f "$STATE/telegram-limit.$$" "$STATE/telegram-limit"
   ;;
 telegram-reset)
   [ -d "$STATE" ] || exit 3
   request="$(date +%s)-$$"
   printf 'id=%s\n' "$request" > "$STATE/telegram-reset.$$" &&
     mv -f "$STATE/telegram-reset.$$" "$STATE/telegram-reset" &&
     printf '%s\n' "$request"
   ;;
 export-log)
   file="InstagramLimit-$(date '+%Y%m%d-%H%M%S')-$$.txt"
   encoded="$(read_log | base64 | tr -d '\r\n')"
   [ -n "$encoded" ] && [ "${#encoded}" -le 95576 ] || exit 3
   result="$(am broadcast --user 0 --receiver-foreground -a local.igquota.observer.EXPORT_LOG \
     -n local.igquota.observer/.LogExport --es file "$file" --es log "$encoded" 2>&1)" || exit 4
   printf '%s\n' "$result" | grep -Eq '^Broadcast completed: result=-1([,[:space:]]|$)' || exit 4
   printf '%s\n' "$file"
   ;;
 *) exit 2;;
esac

