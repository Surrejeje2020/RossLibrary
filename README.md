# RossLibrary

App Android personale per catalogare i propri libri come in biblioteca, trovarne le versioni ebook e audiolibro e scegliere il prossimo da leggere.

Android 8 o successivo. I testi dell'app sono in inglese. Kotlin, Compose e Room, con il tema Yaru di RossWeather.

## Installare

1. Scaricare l'APK dall'[ultima release](https://github.com/Surrejeje2020/RossLibrary/releases/latest) e aprirlo sul telefono.
2. Da lì in poi le versioni nuove arrivano dall'app: un avviso in cima alla Library, oppure **About → Check for updates**.

## Cosa fa

- **Library**: i libri in ordine Dewey, letti e da leggere, con ricerca per titolo, autore o parola chiave.
- **Foto → catalogo**: si fotografa una copertina, uno scaffale di dorsi, una pila o il codice a barre sul retro. I titoli trovati nel catalogo OPAC SBN compaiono in un elenco da confermare. Si può anche cercare nel catalogo o aggiungere un libro a mano.
- **Scheda del libro**: copertina, scaffale, edizione, quarta di copertina e parole chiave, tutto modificabile.
- **Find**: audiolibri su LibriVox, ebook e audiolibri su Apple Books con il prezzo, e link alla ricerca di Project Gutenberg, MLOL, Kobo, Audible e Storytel.
- **Librarian**: si scrive che cosa si vorrebbe leggere e si ricevono proposte fra i propri libri e, con l'app Claude, fra quelli nuovi. Si può partire da libri scelti.
- **Wishlist**: i libri che si vorrebbero avere, controllati nel catalogo.
- **Reference**: dizionari, cataloghi e atlanti si segnano da consultare, né letti né da leggere.
- **Voto e note** personali per ogni libro.
- **Do I have it?**: in libreria si fotografa un codice a barre e l'app dice se il libro è già in casa.
- **Prestiti**: a chi è stato dato un libro e da quando.
- **Statistiche**: libri finiti ogni anno, scaffali più e meno letti, autori, voto medio.
- **Copia di sicurezza** della libreria in un file, anche automatica ogni settimana.

## Dati e privacy

La libreria sta sul telefono e non serve un account. Le foto vengono lette sul telefono e non inviate; le statistiche d'uso di ML Kit sono disattivate. Per completare le schede l'app manda titoli, autori e ISBN ai servizi che interroga: OPAC SBN, Open Library, Apple e LibriVox. **Search online** apre Google nel browser con titolo e autore. L'app passa il catalogo intero ad altri solo se lo decide l'utente, con **Ask Claude**, **Copy the question** o la copia di sicurezza. Il nome di chi ha un libro in prestito resta nella libreria e nelle copie: nella domanda per Claude c'è solo che il libro è prestato. Se sul telefono è attivo il backup di Android, può comprendere anche i dati dell'app.

## Scaffale ed edizione

Se il catalogo non ha il codice Dewey di un libro, **Find a shelf** nella sua scheda propone gli scaffali di altre edizioni, degli altri libri dell'autore e dei libri con un titolo simile, ognuno con il libro da cui viene. Si può anche cercare un argomento o scegliere fra le cento divisioni Dewey. **Choose publisher and edition** collega il libro alla scheda giusta del catalogo.

## Copertine

L'app cerca la copertina su Open Library e poi su Apple Books. Se non c'è, disegna una rilegatura in tela con titolo e autore. Toccando la copertina nella scheda si può scattare una foto, sceglierne una o cercarla online, e poi ritagliarla. Una copertina scelta così non viene più sostituita dalla ricerca automatica.

**Search online** apre nel browser le immagini di Google per titolo e autore. Si apre l'immagine giusta, si tiene premuta e si condivide con RossLibrary: entro mezz'ora va al libro da cui è partita la ricerca. Se era per altro, **Not for this book** la manda al riconoscimento dei libri.

## Quarta di copertina e parole chiave

La scheda **Back cover** di un libro mostra la quarta, da Apple Books in italiano oppure da Open Library, e le parole chiave. Queste vengono dallo scaffale Dewey, dai generi, dagli argomenti di Open Library tradotti con un piccolo elenco e dai nomi citati nella quarta. Testo e parole chiave si possono correggere, e da quel momento la ricerca automatica non li tocca. **Search again** rifà la ricerca: conserva un testo scritto a mano, ma può aggiungere parole chiave. La coda in sottofondo fa un libro ogni 3,5 secondi, perché Apple limita le richieste; se rifiuta, si riprova al prossimo avvio.

## Il libraio

Nella pagina **Librarian** si scrive che cosa si vorrebbe leggere. L'app mostra subito i propri libri non letti che c'entrano (ricerca sul telefono, per parole con la stessa radice). **Ask Claude** apre l'app Claude con una domanda già pronta, che contiene la richiesta e il catalogo: titoli, autori, parole chiave, voti, note, letto o no, e la lista dei desideri. Non serve una chiave API; l'invio lo decide l'utente nell'app Claude. Se l'app manca si apre il menu Condividi, e **Copy the question** copia il testo. **Start from books you own**, o **Find something like this** nella scheda di un libro, fanno partire la richiesta da libri scelti.

La domanda chiede a Claude di chiudere con i libri nuovi, uno per riga, nella forma `Titolo | Autore`. Copiata la risposta, **Paste Claude's answer** cerca quei libri in OPAC SBN e propone di metterli nella lista dei desideri; quelli che il catalogo non conosce sono segnalati, perché potrebbero non esistere. Lo stesso vale per un testo mandato all'app con Condividi; un titolo solo apre la ricerca nel catalogo.

## Lista dei desideri, voti e note

I desideri stanno nel filtro **Wishlist** della Library, separati dai libri posseduti. **I have it** li sposta in libreria con le note già scritte; lo stesso succede aggiungendo il libro in un altro modo, per esempio con una foto. I libri letti hanno un voto da 1 a 5; toccando di nuovo lo stesso voto si toglie. Le note si possono scrivere anche sui desideri.

## Libri da consultare

Dizionari, cataloghi e atlanti non si leggono dall'inizio alla fine: nella scheda si segnano come **Reference**, accanto a **To read** e **Read**, e si ritrovano nel filtro **Reference** della Library. Restano al loro posto sullo scaffale. Nelle statistiche contano a parte e il libraio non li propone da leggere; nella domanda per Claude hanno un elenco separato.

Se il titolo o il codice Dewey fanno pensare a un'opera di consultazione, in cima alla Library compare un avviso: si apre l'elenco, si tolgono i libri che invece si vogliono leggere e si conferma una volta sola. I romanzi con "atlante" o "dizionario" nel titolo non vengono proposti, se hanno già il codice Dewey.

## Ce l'ho già?

**+ → Do I have it? Check a book** apre la fotocamera. Se il codice a barre è quello di un libro salvato con lo stesso ISBN, la risposta è immediata e non serve la rete. Altrimenti si cerca il libro nel catalogo e si confrontano titolo e autore, quindi anche un'edizione diversa viene riconosciuta. Se il codice non è fra i libri salvati e manca la rete, l'app lo dice invece di rispondere di no. Un libro posseduto in un'altra lingua, o con un altro titolo, non si riconosce.

## Prestiti e statistiche

**Lend it**, nella scheda di un libro, registra a chi e da quando; i libri fuori casa compaiono in cima alla Library finché non si tocca **It's back**.

Segnando un libro come letto l'app salva la data di oggi. Fanno eccezione i libri aggiunti da meno di due giorni, che di solito sono stati letti tempo prima: lì la data resta vuota. Si corregge toccando **Finished**. Il grafico per anno conta solo i libri con una data e mostra al massimo dieci anni.

## Copia di sicurezza

Da **About** si salvano tutti i libri, con quarte, parole chiave, voti, note, prestiti, date e lista dei desideri, in un file JSON, dove si preferisce, e si ripristinano. Il ripristino aggiunge solo i libri mancanti e non cambia quelli presenti. Nella copia ci sono anche le copertine scelte dall'utente, rimpicciolite; le altre si riscaricano. Un file estraneo o rovinato viene rifiutato senza toccare la libreria.

**Turn on automatic backup** fa scegliere una volta un file, sul telefono o su Google Drive se il telefono lo propone. L'app lo sostituisce quando viene aperta, se è passata una settimana. Se la libreria è vuota o si è più che dimezzata il file non viene toccato e in cima alla Library compare un avviso, così un guasto non cancella una copia buona. **Back up now** la fa subito, anche con una libreria ridotta, ma mai vuota. Dopo aver reinstallato l'app il file va scelto di nuovo.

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

## Versioni

| Versione | Novità |
|---|---|
| [0.7.2](note-di-rilascio/0.7.2.md) | Etichetta Reference per i libri da consultare |
| [0.7.1](note-di-rilascio/0.7.1.md) | Copertine proprie, tasto fotocamera, elenchi che restano dov'erano |
| [0.7.0](note-di-rilascio/0.7.0.md) | Copia automatica, prestiti, "Ce l'ho già?", statistiche |
| [0.6.0](note-di-rilascio/0.6.0.md) | Lista dei desideri, consigli da libri scelti, voti e note |
| [0.5.0](note-di-rilascio/0.5.0.md) | Il libraio, anche con l'app Claude |
| [0.4.0](note-di-rilascio/0.4.0.md) | Quarta di copertina e parole chiave |
| [0.3.0](note-di-rilascio/0.3.0.md) | Proposte di scaffale, scelta dell'edizione |
| [0.2.0](note-di-rilascio/0.2.0.md) | Copia di sicurezza |
| [0.1.0](note-di-rilascio/0.1.0.md) | Foto, libreria, Find, aggiornamento dall'app |

## Documenti

- Requisiti, verifiche sulle fonti e prossime versioni: [`docs/BRIEF.md`](docs/BRIEF.md)
- Prototipo iniziale, con dati di esempio: [`docs/prototype/index.html`](docs/prototype/index.html)

## Licenze

Font Ubuntu Sans: Ubuntu Font Licence 1.0, testo in [`licenses/`](licenses/UBUNTU-FONT-LICENCE.txt).
