"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useEffect, useRef } from "react";
import { IconBell, IconCoin, IconFile, IconHome, IconHomeFilled, IconUsers } from "./icons";

const items = [
  { href: "/", label: "Panoramica", Icon: IconHome, Active: IconHomeFilled },
  { href: "/pagamenti", label: "Pagamenti", Icon: IconCoin },
  { href: "/assemblee", label: "Assemblee", Icon: IconUsers },
  { href: "/documenti", label: "Documenti", Icon: IconFile },
  { href: "/comunicazioni", label: "Comunicazioni", Icon: IconBell },
];

export default function NavLinks({ variant }: { variant: "top" | "pill" }) {
  const pathname = usePathname();
  const barra = useRef<HTMLElement>(null);
  const goccia = useRef<HTMLSpanElement>(null);
  const prima = useRef(0);

  // La goccia segue la voce scelta: il bordo davanti corre, quello dietro lo segue (i tempi sono nel CSS).
  useEffect(() => {
    const nav = barra.current;
    const segno = goccia.current;
    const scelta = nav?.querySelector<HTMLAnchorElement>("a.active");
    if (!nav || !segno || !scelta) return;
    segno.dataset.verso = scelta.offsetLeft >= prima.current ? "destra" : "sinistra";
    const sistema = () => {
      if (!scelta.offsetWidth) return;
      prima.current = scelta.offsetLeft;
      segno.style.left = `${scelta.offsetLeft}px`;
      segno.style.right = `${nav.clientWidth - scelta.offsetLeft - scelta.offsetWidth}px`;
      nav.dataset.goccia = "";
    };
    sistema();
    // La voce si allarga mentre compare il nome: la goccia la insegue.
    const osserva = new ResizeObserver(sistema);
    for (const figlio of nav.querySelectorAll("a")) osserva.observe(figlio);
    osserva.observe(nav);
    return () => osserva.disconnect();
  }, [pathname]);
  return (
    <nav ref={barra} className={variant === "top" ? "top-nav" : "pill-nav"} aria-label="Navigazione principale">
      {variant === "pill" && <span ref={goccia} className="goccia" aria-hidden="true" />}
      {items.map(({ href, label, Icon, Active }) => {
        const active = href === "/" ? pathname === "/" : pathname.startsWith(href);
        return (
          <Link key={href} href={href} className={active ? "active" : undefined} aria-current={active ? "page" : undefined} aria-label={label}>
            {active && Active ? <Active className="nav-icon" /> : <Icon className="nav-icon" />}
            <span className="nav-label">{label}</span>
          </Link>
        );
      })}
    </nav>
  );
}
