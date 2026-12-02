#!/bin/bash
# Снимки экранов отладочной сборки на эмуляторе (демо-данные, без настоящих данных).
set -x
PKG=app.sskey.dev
ACT=$PKG/app.sskey.ui.MainActivity
mkdir -p shots
adb install -r -g app.apk || { echo "install failed"; exit 0; }
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard || true
# эмулятор на CI медленный: прячем системные окна «не отвечает» и даём ему успокоиться
adb shell settings put global hide_error_dialogs 1 || true
sleep 25
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true

shot() { sleep "${2:-3}"; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1; adb exec-out screencap -p > "shots/$1.png"; }
alive() { adb shell pidof $PKG >/dev/null || echo "CRASH before $1" >> shots/crashes.txt; }
go() { adb shell am start -W -n $ACT --es demo 1 ${1:+--es route "$1"} >/dev/null; }
back() { adb shell input keyevent KEYCODE_BACK; sleep 1; }

adb logcat -c
# первый запуск (без демо)
adb shell am start -W -n $ACT >/dev/null; shot 00-welcome 5; alive welcome
adb shell am force-stop $PKG
adb shell am start -W -n $ACT --es setup master >/dev/null; shot 00-master 4
adb shell input text "Ab3"; sleep 1; shot 00-master-typing 2
adb shell am force-stop $PKG

go "" ; sleep 20; shot 01-main 2; alive main
go drawer; shot 02-drawer 4; alive drawer
go cat:auto; shot 03-auto 4; alive auto
adb shell input swipe 540 520 540 520 900; shot 03b-longpress 3; back
go item:demo_fiat; shot 04-fiat 4; alive fiat
adb shell input swipe 540 1800 540 500 300; shot 05-fiat-scroll 2
go cat:cards; shot 06-cards 6; alive cards
go item:demo_card1; shot 07-card 4; alive card
go edit:demo_card3; shot 08-card-edit 4; alive cardedit
go cat:docs; shot 09-docs 5; alive docs
go doc:demo_license; shot 10-doc-front 5; alive doc
adb shell input tap 540 1150; shot 11-doc-back 3
adb shell input tap 280 2232; shot 12-doc-rotated 3; alive rotate
go item:demo_note; shot 13-note 4; alive note
go edit:demo_note; shot 14-note-edit 4; alive noteedit
go cat:passwords; shot 15-passwords 4; alive passwords
go item:demo_gmail; shot 16-password 4; alive password
go cat:demo_inscat; shot 17-custom 4
go item:demo_ins; shot 18-insurance 4; alive ins
go settings; shot 19-settings 6; alive settings
adb shell input swipe 540 1900 540 700 400; shot 19b-settings-2 2
adb shell input swipe 540 1900 540 700 400; shot 19c-settings-3 2
go newcat; shot 20-newcat 4; alive newcat
back
go widget; shot 21-widget 4; alive widget
back
go search; sleep 3; adb shell input text "fiat"; shot 22-search 3; alive search
go lock; shot 23-lock 8; alive lock
# неверный PIN, потом верный 1234 (проверка входа по PIN через ключ в Keystore)
for xy in "810 1429" "810 1429" "810 1429" "810 1429"; do adb shell input tap $xy; sleep 0.4; done; shot 23a-wrong-pin 4
for xy in "270 943" "540 943" "810 943" "270 1188"; do adb shell input tap $xy; sleep 0.4; done; shot 23b-unlocked 8; alive pin
go light; shot 24-light-main 12; alive light
go cat:cards; shot 25-light-cards 6
go item:demo_fiat; shot 26-light-fiat 4
go dark; sleep 6
go style; shot 27-style 10; alive style
go cat:docs; shot 28-style-docs 5
go unstyle; sleep 6
adb logcat -d -v brief AndroidRuntime:E SSKey:E '*:S' > shots/logcat.txt 2>/dev/null || true
exit 0
