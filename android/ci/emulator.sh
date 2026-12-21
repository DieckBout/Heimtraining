#!/usr/bin/env bash
# Automatischer Test im Android-Emulator: App starten, Gewicht eintragen, Widget in drei Größen zeigen,
# im Widget −/+ und Speichern drücken. Die Bildschirmfotos landen in shots/.
set -u
PKG=io.github.dieckbout.heimtraining
APK=android/app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; echo "Foto $1"; }

adb install -r "$APK" || exit 1
adb shell settings put system screen_off_timeout 600000
adb shell svc power stayon true
adb logcat -c

# 1. Start der App (erster Start, leer)
adb shell am start -W -n $PKG/.MainActivity
shot 01-start 8

# 2. Gewicht über den Aufruf aus dem Widget eintragen (Ziffernblock öffnet sich, Enter speichert)
adb shell am start -W -n $PKG/.MainActivity --es open gewicht-neu
shot 02-eingabe 4
adb shell input text "82.35"
sleep 1
adb shell input keyevent 66
shot 03-gewicht 3

# 3. Widget mit Beispieldaten in drei Größen; das erste als Vorschaubild sichern
adb shell am start -W -n $PKG/.PreviewActivity --ez sample true --ez export true
shot 04-widget 4
adb exec-out run-as $PKG cat files/widget_preview.png > shots/widget_preview.bin

# 4. Im Widget zweimal +, dann Speichern
adb shell am start -W -n $PKG/.PreviewActivity --es click plus --ei times 2
shot 05-widget-plus 4
adb shell am start -W -n $PKG/.PreviewActivity --es click ok
shot 06-widget-ok 4

# 5. Die App übernimmt das Gewicht aus dem Widget
adb shell am start -W -n $PKG/.MainActivity --es open gewicht
shot 07-app-uebernimmt 5

# 6. Danach zeigt das Widget die Daten der App
adb shell am start -W -n $PKG/.PreviewActivity
shot 08-widget-app 4

# 7. Training: Startseite und Übungen
adb shell am start -W -n $PKG/.MainActivity
adb shell input keyevent 4
sleep 1
adb shell am start -W -n $PKG/.MainActivity
shot 09-start 3

# 7b. Wischen zwischen den Bereichen und Tippen ganz unten am Rand (unter der Gestenleiste)
adb shell input swipe 900 1500 250 1510 200
shot 09b-gewischt 2
adb shell input swipe 900 1500 250 1510 200
shot 09c-gewischt 2
adb shell input tap 970 2392
shot 09d-unten-getippt 2

# 8. Dunkles Design des Handys
adb shell cmd uimode night yes
sleep 3
adb shell am start -W -n $PKG/.MainActivity --es open gewicht
shot 10-dunkel 6
adb shell cmd uimode night no

adb logcat -d -v brief AndroidRuntime:E chromium:W Console:V '*:S' > shots/logcat.txt 2>&1
adb logcat -d -v brief | grep -iE "heimtraining|FATAL|Exception|chromium" | tail -200 > shots/logcat-all.txt 2>&1
exit 0
