"""Apre la build di debug su un emulatore senza rete, con dati finti, e fotografa le schermate.
Si ferma con un errore se l'app si chiude o se manca un tasto."""
import json, os, re, subprocess, time

P = 'app.euganeo.casa'
mancati = []

def adb(*a, dati=None):
    return subprocess.run(['adb', *a], input=dati, capture_output=True, check=False).stdout

def scrivi(dove, testo):
    adb('shell', f"run-as {P} sh -c 'mkdir -p $(dirname {dove}) && cat > {dove}'", dati=testo.encode())

def tocca(nome, forse=False):
    """Tocca l'elemento con quel testo o quella descrizione. `forse`: può anche non esserci."""
    for _ in range(1 if forse else 3):
        adb('shell', 'uiautomator', 'dump', '/sdcard/ui.xml')
        for n in re.findall(r'<node [^>]*>', adb('shell', 'cat', '/sdcard/ui.xml').decode()):
            if f'text="{nome}"' in n or f'content-desc="{nome}"' in n:
                a, b, c, d = map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', n).group(1)))
                adb('shell', 'input', 'tap', str((a + c) // 2), str((b + d) // 2))
                time.sleep(2)
                return
        time.sleep(1)
    if not forse:
        print('NON TROVATO', nome, flush=True)
        mancati.append(nome)

def su():
    adb('shell', 'input', 'swipe', '160', '480', '160', '100', '300'); time.sleep(2)

def indietro():
    adb('shell', 'input', 'keyevent', '4'); time.sleep(2)

def notte(si):
    adb('shell', 'cmd', 'uimode', 'night', 'yes' if si else 'no'); time.sleep(4)

def foto(nome):
    open(f'schermate/{nome}.png', 'wb').write(adb('exec-out', 'screencap', '-p'))
    vivo = adb('shell', 'pidof', P).strip()
    print(nome, 'ok' if vivo else 'APP CHIUSA', flush=True)
    if not vivo:
        mancati.append(f'{nome}: app chiusa')

def installa():
    print(adb('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk').decode())
    adb('shell', 'pm', 'grant', P, 'android.permission.POST_NOTIFICATIONS')
    # La richiesta di girare in sottofondo coprirebbe le schermate.
    adb('shell', 'dumpsys', 'deviceidle', 'whitelist', '+' + P)

def prepara():
    os.makedirs('schermate', exist_ok=True)
    adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1'); time.sleep(20)
    adb('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', '1')
    adb('uninstall', P)
    installa()
    adb('shell', 'svc', 'wifi', 'disable'); adb('shell', 'svc', 'data', 'disable')
    adb('logcat', '-c')

def apri(attivita='.MainActivity'):
    adb('shell', 'am', 'start', '-W', '-n', f'{P}/{attivita}'); time.sleep(8)

def ferma():
    adb('shell', 'am', 'force-stop', P); time.sleep(1)

def finisci():
    chiusure = adb('logcat', '-d', '-b', 'crash').decode()
    print(chiusure)
    if P in chiusure:
        mancati.append('chiusura improvvisa')
    if mancati:
        raise SystemExit('Non va: ' + ', '.join(mancati))

import datetime

def g(n): return (datetime.date.today() + datetime.timedelta(days=n)).isoformat()

rate = [{'ref': f'p{i}', 'title': f'Rata {i} gestione ordinaria', 'statusLabel': 'In arrivo' if i < 3 else 'Pagato', 'amount': '€ 245,50',
         'due': g(20 * i if i < 3 else -30 * i), 'section': 'arrivo' if i < 3 else 'storico', 'paid': i > 2, 'date': g(-5)} for i in range(1, 13)]
avvisi = [{'ref': f'c{i}', 'title': f'Avviso numero {i}: pulizia scale e cortile', 'type': 'Comunicazione', 'date': g(-i * 3), 'unread': i < 7,
           'summary': 'Testo di prova.'} for i in range(1, 16)]
assemblee = [{'ref': f'a{i}', 'title': f'Assemblea ordinaria {i}', 'when': g(15 if i == 1 else -90 * i) + 'T18:30:00', 'hasTime': True, 'whenKnown': True,
              'past': i > 1, 'date': g(-9), 'location': 'Sala parrocchiale'} for i in range(1, 9)]
documenti = [{'ref': f'd{i}', 'title': f'Documento {i} bilancio', 'type': 'Documento', 'date': g(-i * 10), 'year': 2026} for i in range(1, 13)]

prepara(); notte(True)
scrivi('shared_prefs/euganeo.xml', "<?xml version='1.0' encoding='utf-8'?><map><string name='sessione_prova'>finta</string></map>")
def dati(rate, assemblee, avvisi, documenti): scrivi('files/dashboard.json', json.dumps({
    'user': 'Prova', 'connected': True, 'iban': 'IT00X0000000000000000000000', 'lastRun': {'syncedAt': g(0) + 'T08:00:00Z', 'ok': True},
    'payments': rate, 'meetings': assemblee, 'communications': avvisi, 'documents': documenti}))
dati(rate, assemblee, avvisi, documenti)
apri('app.euganeo.MainActivity'); tocca('Più tardi', forse=True); foto('01-home')
tocca('Pagamenti'); foto('02-pagamenti'); tocca('Vedi tutto  →'); foto('03-tutti'); su(); foto('04-tutti-sotto')
for _ in range(4): su()
foto('05-fondo'); indietro()
tocca('Bacheca'); foto('06-avvisi'); tocca('Assemblee'); foto('07-assemblee'); tocca('Documenti'); foto('08-documenti')
tocca('Home'); notte(False); foto('09-home-giorno'); tocca('Bacheca'); foto('10-bacheca-giorno')

# Testi e importi molto lunghi, poi nessun dato.
ferma()
lungo = 'Rifacimento integrale della copertura, delle grondaie e dell’impianto fotovoltaico condominiale'
dati([{**r, 'title': lungo, 'amount': '€ 123.456,78', 'section': 'arrivo' if i < 2 else 'superata', 'paid': False} for i, r in enumerate(rate[:4])],
     [{**a, 'title': lungo, 'location': 'Sala parrocchiale di San Giovanni Battista, via Euganea 1234, secondo piano'} for a in assemblee],
     [{**c, 'title': lungo} for c in avvisi], [{**d, 'title': lungo} for d in documenti])
apri('app.euganeo.MainActivity'); foto('11-lunghi-home'); tocca('Pagamenti'); foto('12-lunghi-pagamenti'); tocca('Bacheca'); foto('13-lunghi-avvisi'); tocca('Assemblee'); foto('14-lunghi-assemblee')
ferma()
dati([], [], [], [])
apri('app.euganeo.MainActivity'); foto('15-vuoto-home'); tocca('Pagamenti'); foto('16-vuoto-pagamenti'); tocca('Bacheca'); foto('17-vuoto-avvisi'); tocca('Assemblee'); foto('18-vuoto-assemblee'); tocca('Documenti'); foto('19-vuoto-documenti')
finisci()
