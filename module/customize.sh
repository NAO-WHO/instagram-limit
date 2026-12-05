#!/system/bin/sh
[ "$BOOTMODE" = true ] || abort "Установите ZIP из менеджера KernelSU Next после загрузки Android."
[ "$(id -u)" = 0 ] || abort "Требуется root."
sdk="$(getprop ro.build.version.sdk)"
case "$sdk" in
  35)
    getprop | grep -F 'CPH2653_15.0.0.860(EX01)' >/dev/null ||
      abort "На Android 15 поддерживается проверенная сборка CPH2653_15.0.0.860(EX01)."
    ;;
  36|37) ui_print "Android API $sdk: экспериментальная поддержка." ;;
  *) abort "Поддерживаются Android 15 (проверенная сборка OnePlus), 16 и 17 (экспериментально)." ;;
esac
[ "$(am get-current-user)" = 0 ] || abort "Поддерживается основной профиль Android (0)."
pm path --user 0 com.android.chrome | grep -q '^package:' || abort "Chrome не установлен для основного пользователя."
[ ! -f /data/adb/service.d/igquota_cleanup.sh ] || abort "Первым делом завершите удаление предыдущей версии."
[ ! -f /data/adb/igquota_state/stop ] || abort "Модуль в режиме восстановления. Завершите удаление перед повторной установкой."
for f in service.sh uninstall.sh recover.sh control.sh; do set_perm "$MODPATH/$f" 0 0 0755; done
set_perm "$MODPATH/engine.jar" 0 0 0444
if [ "$sdk" != 35 ]; then
  ui_print "Проверка системных служб Android…"
  package_help="$(cmd package help 2>/dev/null)"
  for command in suspend unsuspend; do
    printf '%s\n' "$package_help" | grep -Eq "^[[:space:]]*${command}([[:space:]]|$)" ||
      abort "Менеджер пакетов не сообщает о поддержке команды $command."
  done
  probe="$(CLASSPATH="$MODPATH/engine.jar" /system/bin/app_process /system/bin local.igquota.root.Main check 2>&1)" ||
    abort "Проверка совместимости прошивки не прошла: $probe"
fi
ui_print "Установка локальной службы распознавания Chrome…"
size="$(wc -c < "$MODPATH/observer.apk")"
out="$(pm install -r --user 0 -S "$size" < "$MODPATH/observer.apk" 2>&1)"
case "$out" in *Success*) ;; *) abort "Не удалось установить помощник: $out";; esac
ui_print "После перезагрузки откройте WebUI модуля и включите его службу специальных возможностей."

