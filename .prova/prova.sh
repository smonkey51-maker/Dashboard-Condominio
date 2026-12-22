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
sleep 20; scatta 1-home
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 300; scatta 2-home-sotto
tocca 30 91; scatta 3-pagamenti
tocca 50 33; scatta 4-dettaglio
adb shell input keyevent 4; sleep 2; tocca 50 91; scatta 5-assemblee
tocca 70 91; scatta 6-documenti
tocca 86 91; scatta 7-avvisi
cat .prova/server.log
