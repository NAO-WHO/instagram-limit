#!/system/bin/sh
[ "$BOOTMODE" = true ] || abort "Установите ZIP из менеджера KernelSU Next после загрузки Android."
[ "$(id -u)" = 0 ] || abort "Требуется root."
[ "$(getprop ro.build.version.sdk)" = 35 ] || abort "Сборка предназначена для Android 15."
[ "$(am get-current-user)" = 0 ] || abort "Поддерживается основной профиль Android (0)."
getprop | grep -F 'CPH2653_15.0.0.860(EX01)' >/dev/null || abort "Не найдена подтверждённая сборка CPH2653_15.0.0.860(EX01)."
pm path --user 0 com.android.chrome | grep -q '^package:' || abort "Chrome не установлен для основного пользователя."
[ ! -f /data/adb/service.d/igquota_cleanup.sh ] || abort "Первым делом завершите удаление предыдущей версии."
[ ! -f /data/adb/igquota_state/stop ] || abort "Модуль в режиме восстановления. Завершите удаление перед повторной установкой."
for f in service.sh uninstall.sh recover.sh control.sh; do set_perm "$MODPATH/$f" 0 0 0755; done
set_perm "$MODPATH/engine.jar" 0 0 0444
ui_print "Установка локальной службы распознавания Chrome…"
size="$(wc -c < "$MODPATH/observer.apk")"
out="$(pm install -r --user 0 -S "$size" < "$MODPATH/observer.apk" 2>&1)"
case "$out" in *Success*) ;; *) abort "Не удалось установить помощник: $out";; esac
ui_print "После перезагрузки откройте WebUI модуля и включите его службу специальных возможностей."

