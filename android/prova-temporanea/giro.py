P = 'app.euganeo.casa'
# Prova temporanea: fotografa le schermate della build di debug, senza rete e con dati finti.
import json, re, subprocess, time, os
def adb(*a, dati=None): return subprocess.run(['adb', *a], input=dati, capture_output=True, check=False).stdout
def scrivi(dove, testo): adb('shell', f"run-as {P} sh -c 'mkdir -p $(dirname {dove}) && cat > {dove}'", dati=testo.encode())
def nodi():
    adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
    return adb('shell', 'cat', '/sdcard/ui.xml').decode()
def tocca(nome):
    for n in re.findall(r'<node [^>]*>', nodi()):
        if f'text="{nome}"' in n or f'content-desc="{nome}"' in n:
            a, b, c, d = map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', n).group(1)))
            adb('shell', 'input', 'tap', str((a + c) // 2), str((b + d) // 2)); time.sleep(2); return True
    print('NON TROVATO', nome); return False
def su(): adb('shell', 'input', 'swipe', '160', '480', '160', '100', '300'); time.sleep(2)
def indietro(): adb('shell', 'input', 'keyevent', '4'); time.sleep(2)
def foto(nome):
    open(f'schermate/{nome}.png', 'wb').write(adb('exec-out', 'screencap', '-p'))
    print(nome, 'ok' if adb('shell', 'pidof', P).strip() else 'APP CHIUSA', flush=True)
def prepara(notte):
    os.makedirs('schermate', exist_ok=True)
    adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1'); time.sleep(20)
    adb('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', '1')
    adb('shell', 'cmd', 'uimode', 'night', 'yes' if notte else 'no')
    print(adb('install', 'app/build/outputs/apk/debug/app-debug.apk'))
    adb('shell', 'pm', 'grant', P, 'android.permission.POST_NOTIFICATIONS')
    adb('shell', 'svc', 'wifi', 'disable'); adb('shell', 'svc', 'data', 'disable'); adb('logcat', '-c')
def apri(attivita): adb('shell', 'am', 'start', '-W', '-n', f'{P}/{attivita}'); time.sleep(8)
import datetime as D
oggi = D.date.today()
def g(n): return (oggi + D.timedelta(days=n)).isoformat()
prepara(True); adb('shell', 'dumpsys', 'deviceidle', 'whitelist', '+' + P)
pag = [{'ref': f'p{i}', 'title': f'Rata {i} gestione ordinaria', 'statusLabel': 'In arrivo' if i < 3 else 'Pagato', 'amount': '€ 245,50', 'due': g(20 * i if i < 3 else -30 * i), 'section': 'arrivo' if i < 3 else 'storico', 'paid': i > 2, 'date': g(-5)} for i in range(1, 13)]
com = [{'ref': f'c{i}', 'title': f'Avviso numero {i}: pulizia scale e cortile', 'type': 'Comunicazione', 'date': g(-i * 3), 'unread': i < 7, 'summary': 'Testo di prova.'} for i in range(1, 16)]
ass = [{'ref': f'a{i}', 'title': f'Assemblea ordinaria {i}', 'when': g(15 if i == 1 else -90 * i) + 'T18:30:00', 'hasTime': True, 'whenKnown': True, 'past': i > 1, 'date': g(-9), 'location': 'Sala parrocchiale'} for i in range(1, 9)]
doc = [{'ref': f'd{i}', 'title': f'Documento {i} bilancio', 'type': 'Documento', 'date': g(-i * 10), 'year': 2026} for i in range(1, 13)]
scrivi('files/dashboard.json', json.dumps({'user': 'Prova', 'connected': True, 'iban': 'IT00X0000000000000000000000', 'lastRun': {'syncedAt': g(0) + 'T08:00:00Z', 'ok': True}, 'payments': pag, 'meetings': ass, 'communications': com, 'documents': doc}))
apri('app.euganeo.MainActivity'); foto('01-avvio'); tocca('Più tardi'); foto('02-home')
tocca('Pagamenti'); foto('03-pagamenti'); tocca('Vedi tutto  →'); foto('04-tutti'); su(); foto('05-tutti-sotto'); su(); su(); su(); su(); foto('06-fondo'); indietro()
tocca('Bacheca'); foto('07-avvisi'); tocca('Assemblee'); foto('08-assemblee'); tocca('Documenti'); foto('09-documenti')
tocca('Home'); adb('shell', 'cmd', 'uimode', 'night', 'no'); time.sleep(4); foto('10-home-giorno'); tocca('Bacheca'); foto('11-bacheca-giorno')
print(adb('logcat', '-d', '-b', 'crash').decode())
