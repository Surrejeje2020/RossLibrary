# RossLibrary

App Android personale per catalogare i propri libri come in biblioteca e trovarne le versioni ebook e audiolibro.

- Requisiti e verifiche sulle fonti: [`docs/BRIEF.md`](docs/BRIEF.md)
- Prototipo cliccabile, con dati di esempio: [`docs/prototype/index.html`](docs/prototype/index.html)

## Cosa fa la prima versione

- **Foto → catalogo.** Si fotografa una copertina, uno scaffale di dorsi, una pila o il codice a barre sul retro. Il testo viene letto sul telefono (la foto non viene inviata, e le statistiche d'uso di ML Kit sono disattivate), cercato nel catalogo OPAC SBN e proposto in un elenco da confermare.
- **Libreria** in ordine Dewey, con ricerca, letti e da leggere. Codice Dewey e copertina si completano da soli dopo l'aggiunta; il codice si può correggere a mano.
- **Find**: audiolibri su LibriVox, ebook e audiolibri su Apple Books con il prezzo, e link alla ricerca di Project Gutenberg, MLOL, Kobo, Audible e Storytel.

Kotlin, Compose e Room, con il tema Yaru di RossWeather. Android 8 o successivo.

## Scaffale ed edizione

Se il catalogo non ha il codice Dewey di un libro, **Find a shelf** nella sua scheda propone gli scaffali di altre edizioni, degli altri libri dell'autore e dei libri con un titolo simile, ognuno con il libro da cui viene. Si può anche cercare un argomento o scegliere fra le cento divisioni Dewey. **Choose publisher and edition** collega il libro alla scheda giusta del catalogo.

## Quarta di copertina e parole chiave

La scheda **Back cover** di un libro mostra la quarta, da Apple Books in italiano oppure da Open Library, e le parole chiave. Queste vengono dallo scaffale Dewey, dai generi, dagli argomenti di Open Library tradotti con un piccolo elenco e dai nomi citati nella quarta. Testo e parole chiave si possono correggere, e da quel momento la ricerca automatica non li tocca. La coda in sottofondo fa un libro ogni 3,5 secondi, perché Apple limita le richieste; se rifiuta, si riprova al prossimo avvio.

## Il libraio

Nella pagina **Librarian** si scrive che cosa si vorrebbe leggere. L'app mostra subito i propri libri non letti che c'entrano (ricerca sul telefono, per parole con la stessa radice). **Ask Claude** apre l'app Claude con una domanda già pronta, che contiene la richiesta e il catalogo: titoli, autori, parole chiave, letto o no. Non serve una chiave API; l'invio lo decide l'utente nell'app Claude. Se l'app manca si apre il menu Condividi, e **Copy the question** copia il testo.

## Copia di sicurezza

Da **About** si salvano tutti i libri in un file JSON, dove si preferisce, e si ripristinano. Il ripristino aggiunge solo i libri mancanti e non cambia quelli presenti; le copertine si riscaricano. Un file estraneo o rovinato viene rifiutato senza toccare la libreria.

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

1. `PhotoReader` cerca i codici EAN e legge le scritte, anche di lato. ML Kit legge un solo verso per foto: coprendo le scritte già lette e rileggendo si trovano i dorsi nel verso opposto.
2. `Layout` divide le righe: un gruppo per dorso, uno per le scritte orizzontali.
3. `BookIdentifier` cerca prima l'ISBN, poi le scritte più grandi con sempre meno parole: SBN vuole che ogni parola coincida. Accetta una scheda solo se nella foto si leggono titolo e autore; altrimenti la segna come incerta e non selezionata.
4. `Classifier` cerca il Dewey anche nelle altre edizioni della stessa opera e sceglie il più usato, poi Open Library.

L'edizione è sicura solo con il codice a barre: da un dorso si riconosce l'opera e, se si legge, l'editore. Anno e ISBN restano vuoti invece di essere indovinati.

## Aggiornamenti e firma

Solo la versione firmata (`com.rosslibrary`) si aggiorna dall'app; l'APK di prova (`com.rosslibrary.debug`) no. L'app legge `latest.json` dall'ultima release all'avvio, se il controllo precedente ha più di 6 ore, oppure da **About → Check for updates**. Prima di installare verifica SHA-256, pacchetto, versionCode e chiave di firma.

### Segreti da inserire una volta sola

In GitHub, Settings → Secrets and variables → Actions:

- `ROSSLIBRARY_KEYSTORE_BASE64`: il file `.jks` in base64
- `ROSSLIBRARY_KEYSTORE_PASSWORD`: la sua password

Alias `rosslibrary`. Impronta SHA-256 del certificato: `0d7002ac489b9d09ee3b645be3e3f6061d25adda85b76470c77f497d0dce29a6`. Il keystore non va mai nel repository. Se si perde, le versioni future non potranno aggiornare quella installata.

### Pubblicare una versione

1. Aumentare `versionCode` e `versionName` in `app/build.gradle.kts`.
2. Scrivere le note in `note-di-rilascio/<versionName>.md`.
3. Dal sito di GitHub, Releases → Draft a new release, con un tag nuovo `v<versionName>` e come destinazione il ramo che contiene il codice. L'Action `release.yml` esegue i test e aggiunge APK, hash e `latest.json`. In alternativa basta il push del tag.

In locale: `scripts/release.sh` con un file `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`).

## Licenze

Font Ubuntu Sans: Ubuntu Font Licence 1.0, testo in [`licenses/`](licenses/UBUNTU-FONT-LICENCE.txt).
