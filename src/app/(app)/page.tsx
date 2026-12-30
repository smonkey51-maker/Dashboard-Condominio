import Link from "next/link";
import { IconBell, IconChevron, IconCoin, IconFile, IconUser, IconUsers } from "../icons";
import SyncButton from "../SyncButton";
import { CommunicationRow, DocumentRow, MeetingRow } from "../Rows";
import { communicationsOf, documentsOf, elapsedPct, itemRef, loadDashboard, longDate, meetingsOf, nextActionOf, syncLabel, timeOf, upcomingMeetings } from "@/lib/view";

export default async function Home() {
  const { items, lastRun, connected } = await loadDashboard();
  const action = nextActionOf(items);
  const documents = documentsOf(items);
  const comms = communicationsOf(items);
  const upcoming = upcomingMeetings(meetingsOf(items));
  const progress = action?.kind === "payment" ? elapsedPct(action.payment) : null;

  return (
    <div className="home">
      <header className="home-band">
        <div className="band-text">
          <h1>Euganeo Casa</h1>
          <p className="band-sub">Condominio Euganeo</p>
          {connected && <SyncButton className="band-update" prefix="Ultimo aggiornamento: " label={lastRun ? syncLabel(lastRun.synced_at) : "mai"} problem={lastRun?.status === "error"} />}
        </div>
        <form action="/api/logout" method="post" className="band-user">
          <button aria-label="Esci"><IconUser /></button>
        </form>
      </header>

      <div className="home-sheet">
        {action ? (
          <Link href={`/dettaglio/${itemRef(action.kind === "payment" ? action.payment.item : action.meeting.item)}`} className="priority">
            <span className="row-icon attention">{action.kind === "payment" ? <IconCoin /> : <IconUsers />}</span>
            <span className="priority-main">
              <span className="priority-label">{action.kind === "payment" ? "Prossima scadenza" : "Prossima assemblea"}</span>
              {action.kind === "payment" ? (
                <>
                  <span className="priority-title">{action.payment.title}</span>
                  <span className="priority-meta">Pagamento{action.payment.amount ? <> · Importo: <b className="priority-amount">{action.payment.amount}</b></> : null}</span>
                  <span className="priority-date">{action.payment.due ? `Scade il ${longDate(action.payment.due)}` : "Scadenza da verificare"}</span>
                </>
              ) : (
                <>
                  <span className="priority-title">{action.meeting.title}</span>
                  <span className="priority-meta">Assemblea{action.meeting.item.location ? ` · ${action.meeting.item.location}` : ""}</span>
                  <span className="priority-date">{longDate(action.meeting.when)}{action.meeting.hasTime ? ` · ore ${timeOf(action.meeting.when)}` : ""}</span>
                </>
              )}
            </span>
            <span className="priority-side">
              <span className={`chip ${action.kind === "payment" ? action.payment.status : "futura"}`}>
                {action.kind === "payment" ? (action.payment.status === "da-verificare" ? "Da verificare" : "In arrivo") : "In programma"}
              </span>
              <IconChevron className="chev" />
            </span>
            {progress !== null && (
              <span className="priority-bar" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={progress} aria-label="Tempo trascorso dall’email alla scadenza">
                <span style={{ width: `${progress}%` }} />
              </span>
            )}
          </Link>
        ) : (
          <div className="priority calm">
            <span className="priority-main">
              <span className="priority-label">Prossima azione</span>
              <span className="priority-title">Nessuna azione in sospeso</span>
              <span className="priority-meta">Quando arriva una scadenza o una convocazione la trovi qui.</span>
            </span>
          </div>
        )}

        <nav className="tiles" aria-label="Riepilogo">
          <Link href="/documenti" className="tile"><IconFile /><strong>{documents.length}</strong><span>Documenti</span></Link>
          <Link href="/comunicazioni" className="tile"><IconBell /><strong>{comms.length}</strong><span>Comunicazioni</span></Link>
          <Link href="/assemblee" className="tile"><IconUsers /><strong>{upcoming.length}</strong><span>Assemblee in programma</span></Link>
        </nav>

        <section className="block">
          <div className="block-head"><h2>Ultime comunicazioni</h2><Link href="/comunicazioni">Tutte →</Link></div>
          {comms.length ? <div className="rows card">{comms.slice(0, 3).map((c) => <CommunicationRow key={`${c.item.source}-${c.item.external_id}`} c={c} />)}</div> : <p className="empty">Nessuna comunicazione ricevuta.</p>}
        </section>

        {upcoming.length > 0 && (
          <section className="block">
            <div className="block-head"><h2>Prossime assemblee</h2><Link href="/assemblee">Tutte →</Link></div>
            <div className="rows card">{upcoming.slice(0, 2).map((m) => <MeetingRow key={`${m.item.source}-${m.item.external_id}`} m={m} />)}</div>
          </section>
        )}

        {documents.length > 0 && (
          <section className="block">
            <div className="block-head"><h2>Ultimi documenti</h2><Link href="/documenti">Tutti →</Link></div>
            <div className="rows card">{documents.slice(0, 3).map((d) => <DocumentRow key={`${d.item.source}-${d.item.external_id}`} d={d} />)}</div>
          </section>
        )}
      </div>
    </div>
  );
}
