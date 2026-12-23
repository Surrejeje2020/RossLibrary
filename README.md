# RossLibrary

App Android personale per catalogare i propri libri come in biblioteca e trovarne le versioni ebook e audiolibro.

- Requisiti e verifiche sulle fonti: [`docs/BRIEF.md`](docs/BRIEF.md)
- Prototipo cliccabile, con dati di esempio: [`docs/prototype/index.html`](docs/prototype/index.html)

## Cosa fa la prima versione

- **Foto → catalogo.** Si fotografa una copertina, uno scaffale di dorsi, una pila o il codice a barre sul retro. Il testo viene letto sul telefono (la foto non viene inviata), cercato nel catalogo OPAC SBN e proposto in un elenco da confermare.
- **Libreria** in ordine Dewey, con ricerca, letti e da leggere. Codice Dewey e copertina si completano da soli dopo l'aggiunta; il codice si può correggere a mano.
- **Find**: audiolibri su LibriVox, ebook e audiolibri su Apple Books con il prezzo, e link alla ricerca di Project Gutenberg, MLOL, Kobo, Audible e Storytel.

Kotlin, Compose e Room, con il tema Yaru di RossWeather. Android 8 o successivo.

## Compilare

Serve l'SDK Android 37.2.

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

Con `LIVE=1` i test provano anche il riconoscimento sul catalogo SBN vero. Per un emulatore serve `-PemulatorAbi=x86_64`.

## Come riconosce i libri

1. `PhotoReader` legge la foto dritta e ruotata nei due versi, perché i titoli sui dorsi sono girati, e cerca i codici EAN.
2. `Layout` divide le righe: un gruppo per dorso, uno per le scritte orizzontali.
3. `BookIdentifier` cerca prima l'ISBN, poi le scritte più grandi con sempre meno parole: SBN vuole che ogni parola coincida. Accetta una scheda solo se nella foto si leggono titolo e autore; altrimenti la segna come incerta e non selezionata.
4. `Classifier` cerca il Dewey anche nelle altre edizioni della stessa opera e sceglie il più usato, poi Open Library.

L'edizione è sicura solo con il codice a barre: da un dorso si riconosce l'opera e, se si legge, l'editore.

## Licenze

Font Ubuntu Sans: Ubuntu Font Licence 1.0, testo in [`licenses/`](licenses/UBUNTU-FONT-LICENCE.txt).
