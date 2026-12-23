# RossLibrary: brief

## Richiesto
- Salvare i libri posseduti, letti e non letti.
- Catalogarli rispetto a un catalogo ufficiale da biblioteca.
- Aggiungerli a mano oppure con una foto a uno o più libri.
- Una seconda pagina che cerca ebook e audiolibri e dice dove trovarli.
- Stile Ubuntu 26.04.

## Proposto, da confermare
- Catalogo di riferimento: OPAC SBN; ordine per classificazione Dewey.
- Aggiunta anche dal codice a barre.
- Foto dei dorsi: il testo viene riconosciuto sul telefono, cercato nel catalogo e proposto in un elenco da confermare. Nulla entra in libreria senza conferma.
- Dati solo sul telefono, senza account.
- Testi dell'app in inglese, come RossWeather. Tema chiaro/scuro che segue il telefono.
- Base tecnica come RossWeather: Kotlin, Compose, Room.

## Prima versione (0.1.0)
- Il codice a barre non ha uno scanner a parte: basta fotografare il retro del libro.
- Provata in un emulatore Android 11 con foto generate al computer (scaffale, pila, copertina, codice a barre). Restano da provare foto vere, lo scatto dalla fotocamera, le copertine, Apple Books e i link di MLOL, Kobo, Audible, Storytel e Gutenberg.
- Firma di release e aggiornamento dall'app pronti, come RossWeather.
- Dalla 0.2.0: copia di sicurezza della libreria in un file.

## Fonti provate il 23/12/2026

| Fonte | Esito |
|---|---|
| OPAC SBN | Risponde in JSON senza chiave. Ricerca per testo e per ISBN. |
| Open Library | Risponde; dà copertine e, per alcuni libri, il Dewey. Riserva per SBN. |
| LibriVox | Risponde. Audiolibri gratuiti. |
| iTunes Search | Risponde, con prezzo e link, per ebook e audiolibri del negozio italiano. |
| Gutendex (Project Gutenberg) | Nessuna risposta: 2 tentativi scaduti. Da riprovare o sostituire. |
| Google Books | Quota zero senza chiave. Non serve per partire. |
| MLOL, Kobo, Audible, Storytel | Non provati. Previsto solo un link alla ricerca, senza promettere la disponibilità. |

### OPAC SBN
- Ricerca: `https://opac.sbn.it/opacmobilegw/search.json?isbn=<ISBN>&rows=5` oppure `?any=<testo>`. `any` non trova gli ISBN.
- Scheda: `https://opac.sbn.it/opacmobilegw/full.json?bid=<codiceIdentificativo>`.
- Il Dewey è in `classificazioneDewey`, per esempio `853.914 (19.) NARRATIVA ITALIANA. 1945-`. Può contenere più codici attaccati, di edizioni Dewey diverse.
- Molte schede non hanno il campo. Lo stesso ISBN ha però più schede: guardandone fino a 3, il codice c'era per 8 libri su 10. È un campione piccolo.
- Schede diverse possono dare codici diversi (1984: 823.912 e 823.914): serve una regola di scelta, e l'utente deve poter correggere.
- È il servizio dell'app ufficiale, senza documentazione pubblica trovata: può cambiare. I dati ricevuti vanno quindi salvati sul telefono.
