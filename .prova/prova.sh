set -x
P=app.euganeo.casa
mkdir -p schermate
python3 -m http.server 8000 --directory .prova/www </dev/null > .prova/server.log 2>&1 &
SERVER=$!
trap 'kill $SERVER' EXIT
adb install android/app/build/outputs/apk/debug/app-debug.apk
adb reverse tcp:8000 tcp:8000
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1
read W H <<< "$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')"
scatta(){ sleep 4; adb exec-out screencap -p > schermate/$1.png; }
tocca(){ adb shell input tap $((W*$1/100)) $((H*$2/100)); }
premi(){ python3 .prova/tocca.py "$1"; }
sleep 20; scatta 1-home
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 300; scatta 2-home-sotto
premi Pagamenti; scatta 3-pagamenti
premi "Rata spese condominiali · 3° trimestre"; scatta 4-dettaglio
adb shell input swipe $((W/2)) $((H*85/100)) $((W/2)) $((H*20/100)) 300; scatta 4b-dettaglio-sotto
adb shell input keyevent 4; sleep 2
premi Assemblee; scatta 5-assemblee
premi Documenti; scatta 6-documenti
premi Avvisi; scatta 7-avvisi
premi Panoramica; adb shell input swipe $((W/2)) $((H*30/100)) $((W/2)) $((H*80/100)) 200; sleep 2
tocca 92 9; scatta 8-esci
premi Esci; scatta 9-accesso
# scorciatoia, dati salvati senza rete, aggiornamento automatico
adb shell am force-stop $P
adb shell am start -W -n $P/app.euganeo.MainActivity --es sezione Docs; premi "Accedi con Google" || true
kill $SERVER; adb shell am force-stop $P
adb shell am start -W -n $P/app.euganeo.MainActivity --es sezione Payments; sleep 8; scatta 10-senza-rete
mkdir -p .prova/www/app
cp android/app/build/outputs/apk/debug/app-debug.apk .prova/www/app/Euganeo-9999.apk
echo '{"apk":"Euganeo-9999.apk"}' > .prova/www/app/version.json
python3 -m http.server 8000 --directory .prova/www </dev/null >> .prova/server.log 2>&1 &
SERVER=$!
adb shell am force-stop $P
adb shell am start -W -n $P/app.euganeo.MainActivity; sleep 6; scatta 11-permesso
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
adb logcat -c
adb shell am force-stop $P
adb shell am start -W -n $P/app.euganeo.MainActivity; adb exec-out screencap -p > schermate/12-aggiorna.png; sleep 25; scatta 13-dopo
adb shell cmd statusbar expand-notifications; scatta 14-notifica
adb logcat -d | grep -iE "PackageInstaller|MY_PACKAGE|euganeo" | tail -40 > schermate/log.txt
grep -E "version|apk" .prova/server.log | tail -8 > schermate/server.txt
