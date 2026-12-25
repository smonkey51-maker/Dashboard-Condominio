@AGENTS.md

## Pubblicazione

- Quando le modifiche sono finite e le prove passano, si uniscono in `main` e si pubblica la release senza chiedere (scelta del proprietario).
- Un push su `main` aggiorna anche il sito su Vercel.
- Ogni app deve potersi aggiornare da sola: all'apertura cerca la build nuova nelle Release, la scarica e la installa (vale anche per le app future).
