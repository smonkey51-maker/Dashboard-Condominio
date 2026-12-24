set -x
P=app.euganeo.casa
mkdir -p schermate
python3 .prova/sito.py </dev/null > .prova/server.log 2>&1 &
SERVER=$!
trap 'kill $SERVER' EXIT
adb install android/app/build/outputs/apk/debug/app-debug.apk
adb reverse tcp:8000 tcp:8000
adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell settings put global hide_error_dialogs 1 </dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1
read W H <<< "$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')"
scatta(){ sleep 4; adb exec-out screencap -p > schermate/$1.png; }
tocca(){ adb shell input tap $((W*$1/100)) $((H*$2/100)); }
premi(){ python3 .prova/tocca.py "$1"; }
indietro(){ adb shell input keyevent 4; sleep 2; }
giu(){ adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*30/100)) 300; }
sleep 20; scatta 01-home
premi "Profilo e impostazioni"; scatta 02-profilo; indietro
premi "Sospensione acqua"; scatta 03-dettaglio-avviso; indietro
premi Pagamenti; scatta 04-pagamenti
premi "Rata spese"; scatta 05-dettaglio-rata; giu; scatta 06-dettaglio-rata-giu; indietro
indietro; scatta 06b-indietro-home
premi Pagamenti; premi "Rata spese"; adb shell input keyevent 3; sleep 3; adb shell am kill $P; sleep 2; adb shell pidof $P && echo "ANCORA VIVA"
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1; sleep 8; scatta 06c-riaperta; indietro; scatta 06d-elenco
premi Bacheca; scatta 07-avvisi
premi "Vedi tutto"; scatta 08-vedi-tutto; indietro
premi Assemblee; scatta 09-assemblee
premi "Assemblea ordinaria"; scatta 10-dettaglio-assemblea; indietro
premi Documenti; scatta 11-documenti
adb shell wm size 1080x1920; adb shell wm density 480; adb shell settings put system font_scale 1.3; W=1080; H=1920; sleep 8
scatta 12-piccolo-documenti
premi Home; scatta 13-piccolo-home
premi Pagamenti; scatta 14-piccolo-pagamenti
premi Bacheca; premi Assemblee; scatta 15-piccolo-assemblee
adb logcat -d -b crash > schermate/crash.txt
