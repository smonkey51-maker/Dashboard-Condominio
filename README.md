# Euganeo Casa

Dashboard privata e mobile per monitorare pagamenti, assemblee, comunicazioni e documenti del Condominio Euganeo.

## Come funziona

- È pubblicata su Vercel: non servono PC acceso, Docker o server domestici.
- Un cron job di Vercel richiama la sincronizzazione una volta al giorno.
- Dalla casella Gmail vengono lette le email con le etichette `CONDOMINIO EUGANEO` e `CONDOMINIO_ELABORATO`, e quelle degli ultimi 90 giorni di chi in quelle mail scrive almeno tre volte (l’amministratore).
- Gmail e Google Calendar sono usati solo in lettura.
- La dashboard salva soltanto oggetto, mittente, data, breve anteprima, numero di allegati e link originale.
- Stato e refresh token Google sono cifrati con AES-256-GCM prima di essere salvati in un Vercel Blob privato.
- L’accesso alla dashboard avviene con **Accedi con Google**: solo i due account Google autorizzati (Nicolò e Jessica) possono entrare, niente password da ricordare.

## Configurazione una tantum

### 1. Vercel

Importa questo repository in Vercel, crea un **Blob Store privato** collegato al progetto e aggiungi queste variabili in Production:

```text
APP_URL=https://IL-TUO-PROGETTO.vercel.app
CONDOMINIO_IBAN=IBAN-per-i-bonifici
GOOGLE_LOGIN_EMAIL_NICOLO=primo-account@example.com
GOOGLE_LOGIN_EMAIL_JESSICA=secondo-account@example.com
SESSION_SECRET=almeno-32-caratteri-casuali
CRON_SECRET=un-altro-segreto-lungo
TOKEN_ENCRYPTION_KEY=64-caratteri-esadecimali
GOOGLE_CLIENT_ID=...
GOOGLE_CLIENT_SECRET=...
```

Il collegamento del Blob Store crea automaticamente `BLOB_READ_WRITE_TOKEN`.

### 2. Google Cloud

Abilita **Gmail API** e **Google Calendar API**, configura la schermata consenso OAuth e crea un client di tipo **Web application**.

URI di reindirizzamento autorizzati (servono entrambi: uno per il login, uno per collegare Gmail/Calendar):

```text
https://IL-TUO-PROGETTO.vercel.app/api/auth/google/callback
https://IL-TUO-PROGETTO.vercel.app/api/google/callback
```

**Importante:** nella schermata consenso OAuth porta lo stato da **Testing** a **In produzione**. In modalità Testing Google fa scadere il refresh token dopo 7 giorni e la sincronizzazione si ferma in silenzio (è la causa più comune di una dashboard «ferma»). Se compare l'avviso "autorizzazione scaduta", premi **Ricollega Google**.

L'account da usare è uno solo (quello di `GOOGLE_LOGIN_EMAIL_NICOLO`): serve sia per entrare sia per leggere Gmail e Calendar.

### 3. Primo accesso

Apri l'indirizzo Vercel dal telefono, premi **Accedi con Google** e scegli il tuo account (deve corrispondere a una delle email autorizzate), poi premi **Collega Google** (un solo consenso per Gmail e Calendar) per attivare la sincronizzazione. Da quel momento la sincronizzazione è automatica una volta al giorno e a ogni apertura della dashboard se gli ultimi dati hanno più di 3 ore; resta disponibile anche il pulsante **Aggiorna ora**.

## App Android

`android/` contiene l'app nativa (Kotlin e Jetpack Compose) con le stesse schermate della dashboard: prossima scadenza, pagamenti, assemblee, comunicazioni e documenti. Legge i dati dallo stesso server (`/api/mobile/dashboard`), quindi non cambia nulla nella sicurezza: stesso account Google, stessi due utenti autorizzati.

- **Installazione:** da telefono scarica l'ultima build da `https://dashboard-condominio.vercel.app/app/Euganeo.apk`, un indirizzo che non cambia. `/app/version.json` dice il numero della build e il nome con numero (`/app/Euganeo-N.apk`), che resta solo per l'ultima. L'app parte già dall'indirizzo `https://dashboard-condominio.vercel.app`; "Cambia sito" nella schermata di accesso permette di indicarne un altro.
- **Accesso:** "Accedi con Google" apre Chrome (Google non permette il login dentro un'app), poi il sito riapre l'app con un codice valido 10 minuti. Il codice si scambia con la sessione solo insieme a un valore segreto generato dall'app (PKCE), quindi un'altra app che lo intercettasse non può usarlo. La sessione resta sul telefono, cifrata con il Keystore.
- **Aggiornamenti, senza token:** a ogni push su `main` che cambia `android/` la GitHub Action costruisce l'APK e lo pubblica in `public/app/` insieme a `version.json`. Vercel lo serve a un indirizzo pubblico. L'app controlla `version.json` a ogni apertura e, se la build è più nuova, la propone in una finestra; con «Aggiorna» la scarica e la installa. Alla prima volta Android chiede di consentire l'installazione da quest'app; l'aggiornamento è senza conferma solo dove Android lo permette, altrimenti serve un tocco. Ogni sei ore il controllo gira anche ad app chiusa: se l'app è ferma da mezz'ora e può installare app, la versione nuova si installa da sola.
- **Firma:** la chiave `android/app/euganeo.keystore` è volutamente fissa e non segreta, perché l'APK non va sugli store e deve poter aggiornare l'installazione precedente. L'APK è pubblico: l'app resta comunque dietro il login Google.
- **Costo:** ogni build aggiunge un APK (circa 9 MB) alla storia git; in `public/app/` resta solo l'ultimo.

## Sviluppo

```bash
npm install
npm run dev
npm run lint
npm run build
```

Usa `.env.example` come riferimento e non committare mai `.env`, token o esportazioni Gmail. Mantieni il repository privato.
