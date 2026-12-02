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

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; }
alive() { adb shell pidof $PKG >/dev/null || echo "CRASH before $1" >> shots/crashes.txt; }
go() { adb shell am start -W -n $ACT --es demo 1 ${1:+--es route "$1"} >/dev/null; }

adb logcat -c
go "" ; sleep 15; shot 01-main 1; alive main
go drawer; shot 02-drawer 3; alive drawer
go cat:auto; shot 03-auto 3; alive auto
go item:demo_fiat; shot 04-fiat 3; alive fiat
adb shell input swipe 540 1800 540 500 300; shot 05-fiat-scroll 2
go cat:cards; shot 06-cards 3; alive cards
go item:demo_card1; shot 07-card 3; alive card
go edit:demo_card3; shot 08-card-edit 3; alive cardedit
go cat:docs; shot 09-docs 3; alive docs
go doc:demo_license; shot 10-doc-front 4; alive doc
adb shell input tap 540 1150; shot 11-doc-back 2
adb shell input tap 540 2200; shot 12-doc-rotated 2; alive rotate
go item:demo_note; shot 13-note 3; alive note
go edit:demo_note; shot 14-note-edit 3; alive noteedit
go cat:passwords; shot 15-passwords 3; alive passwords
go item:demo_gmail; shot 16-password 3; alive password
go cat:demo_inscat; shot 17-custom 3
go item:demo_ins; shot 18-insurance 3; alive ins
go settings; shot 19-settings 3; alive settings
go newcat; shot 20-newcat 3; alive newcat
go widget; shot 21-widget 3; alive widget
go search; adb shell input text "fiat"; shot 22-search 3; alive search
go lock; shot 23-lock 4; alive lock
go light; shot 24-light-main 6; alive light
go cat:auto; shot 25-light-auto 3
go item:demo_card2; shot 26-light-card 3
go dark; sleep 3
adb logcat -d -v brief AndroidRuntime:E SSKey:E '*:S' > shots/logcat.txt 2>/dev/null || true
adb logcat -d -v brief | grep -E "FATAL|AndroidRuntime|sskey" | tail -n 200 > shots/logcat-all.txt || true
exit 0
