set -x
P=app.euganeo.casa
mkdir -p schermate
python3 .prova/sito.py </dev/null > .prova/server.log 2>&1 &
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
premi Pagamenti; scatta 2-pagamenti
adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*30/100)) 300; scatta 3-pagamenti-giu
premi Avvisi; scatta 4-avvisi
premi Documenti; scatta 5-documenti
adb logcat -d -b crash > schermate/crash.txt
