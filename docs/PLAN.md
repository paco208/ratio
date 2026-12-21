# Ratio: tehnični plan

## Cilj

Android aplikacija, ki ročno prenesene IBKR izpiske (XML/CSV) uvozi v lasten arhiv na telefonu,
iz njega izračuna FIFO lote in čas imetništva ter izvozi letna poročila. Vse dela samo z lokalnimi datotekami.

## Odločitve

Status: ✅ odločeno · ❓ odprto (vprašaj Jakoba, preden začneš fazo, ki jo potrebuje).

| # | Vprašanje | Odločitev | Potrebna v fazi |
|---|-----------|-----------|-----------------|
| 1 | Format glavnega arhiva | ✅ JSON (Gson) kot glavni arhiv, CSV samo za izvoz poročil | 1 |
| 2 | Kateri IBKR format najprej: Flex Query XML ali Activity Statement CSV | ✅ najprej Flex Query XML, CSV v fazi 3. CSV je **Flex Query v obliki CSV** (z oznakami sekcij), ne Activity Statement CSV, ker ta nima `tradeID` in `fxRateToBase` | 2, 3 |
| 3 | Kje so datoteke: zasebna mapa aplikacije + uvoz/izvoz prek sistemskega izbirnika (SAF) ali mapa, ki jo izbere uporabnik | ✅ zasebna mapa aplikacije (java.io/java.nio); uvoz izpiskov prek SAF; gumb za izvoz celotne mape v ZIP | 1 |
| 4 | Vir tečaja v EUR na dan posla (brez interneta) | ✅ najprej `fxRateToBase` iz izpiska (osnovna valuta računa mora biti EUR, sicer napaka v dnevnik); uvoz ECB tečajev kot nadgradnja v fazi 8 | 2 |
| 5 | Ime paketa (zdaj `com.example.ratio`) | ✅ `io.github.paco208.ratio` (namespace in applicationId; preimenuj v fazi 0) | 0 |
| 6 | Delitve delnic in korporacijski dogodki v prvi verziji ali kasneje | ✅ kasneje (faza 9); do takrat Ratio delitev zazna, jo zapiše v dnevnik in za ta instrument ne računa lotov | 4 |
| 7 | Videz: klasični XML layouti z Material komponentami ali kaj drugega | ✅ XML layouti + Material Components, vse v Javi (brez Kotlina in Compose) | 6 |
| 8 | Jezik vmesnika in commitov | ✅ vmesnik (strings.xml) in sporočila commitov slovensko; imena in komentarji v kodi angleško | 0 |
| 9 | Kaj naredi aplikacija, če je `arhiv.json` prazen ali pokvarjen | ✅ manjkajoča datoteka = prazen arhiv; prazna, pokvarjena ali novejša verzija formata = napaka, datoteke ne spreminja, dokler je uporabnik ne obnovi iz kopije | 1 |
| 10 | Koliko varnostnih kopij hrani | ✅ zadnjih 30, starejše izbriše | 1 |
| 11 | Zapis v `napake.log` | ✅ ena vrstica na napako, polja ločena s tabulatorjem: čas (`yyyy-MM-ddTHH:mm:ss`), datoteka, vrstica (prazno, če ni znana), razlog | 1 |
| 12 | Posli, ki niso delnice ali ETF | ✅ uvozi samo `STK`; menjave valut (`CASH`) tiho preskoči, ostale vrste (opcije, terminske, obveznice) preskoči in zapiše v dnevnik kot nepodprte | 2 |
| 13 | Vrste denarnih transakcij | ✅ Dividends → dividenda, Payment In Lieu Of Dividends → ločena vrsta (davčna obravnava se odloči pri poročilih), Withholding Tax → tuji davek, Broker/Bond Interest Received → obresti; ostalo (pologi, provizije, plačane obresti) tiho preskoči | 2 |
| 14 | Isti `tradeID` z drugačnimi podatki v novem izpisku | ✅ obdrži obstoječi zapis v arhivu, razliko zapiše v dnevnik | 2 |
| 15 | Zahteve za Flex poizvedbo | ✅ datumi `yyyyMMdd` (privzeto) ali `yyyy-MM-dd`, obvezna sekcija Account Information (osnovna valuta); provizija v EUR pri poslu v tuji valuti se preračuna s `fxRateToBase` | 2 |
| 16 | Meja davčnega razreda („po dopolnjenih 5 letih“) | ✅ nižja stopnja velja od dneva **po** obletnici nakupa (nakup 10. 3. 2020, prodaja 10. 3. 2025 = še 25 %, 11. 3. 2025 = 20 %); nakup 29. 2. ima obletnico 28. 2. Previdnejša razlaga; preveri pri FURS | 4 |
| 17 | Zaznavanje delitev | ✅ Flex sekcija CorporateActions, vrsti `FS` in `RS`; delitev se shrani v arhiv, ob prvem uvozu zapiše v dnevnik, FIFO za ta instrument ne računa lotov | 4 |
| 18 | Prodaja brez kritja (več, kot je v lotih) | ✅ instrument je blokiran s sporočilom o težavi, loti zanj se ne prikažejo; drugi instrumenti se računajo normalno | 4 |
| 19 | Flex CSV: imena stolpcev in sekcije | ✅ stolpci se ujemajo z imeni XML atributov ne glede na velike črke in ločila (CurrencyPrimary = currency, AssetClass = assetCategory); sekcije po kodi (ACCT, SECU, TRNT, CTRN, CORP) ali po imenu v vrstici BOS; Activity Statement CSV se zavrne s pojasnilom. Kode preveri na pravem izvozu | 3 |
| 20 | Oblika poročil | ✅ letno poročilo je ena CSV datoteka `porocila/porocilo_{leto}.csv` za Excel v slovenskih nastavitvah (UTF-8 z BOM, ločilo `;`, decimalna vejica, datumi ISO), s sekcijami Opozorila, Posli, Zaprti loti, Dividende/obresti/tuji davek; zneski v EUR zaokroženi na cent (HALF_UP), vsote so vsote zaokroženih vrstic. HTML `porocila/odprti_loti_{datum}.html` razvrsti lote po dnevih do nižje stopnje | 5 |
| 21 | Videz glavnega zaslona | ✅ štirje veliki gumbi (Uvozi izpisek, Pozicije, Poročila, Varnostne kopije) in opozorilo z gumbom za izvoz ZIP; vsak gumb odpre svoj zaslon; Material 3, svetli/temni način po sistemu | 6 |

## Stanje (21. 12. 2026)

- Faze 0–5 so narejene in na `main` (108 testov jedra je zelenih).
- Faza 6 (vmesnik) je začeta na veji `claude/project-thread-scrnj1` (WIP commit): `RatioApp`, delo v ozadju (`Background`),
  branje in pisanje prek SAF (`Documents`), `MainActivity` premaknjen v paket `ui`, nizi v `strings.xml` in postavitve
  zaslonov. Manjkajo še aktivnosti (glavni zaslon z uvozom, Pozicije, Poročila, Varnostne kopije), RecyclerView odvisnost,
  preizkus v emulatorju. Nadaljuj tam: najprej `git switch claude/project-thread-scrnj1`, nato preveri `./gradlew assembleDebug`.

## Arhitektura

```
ui (Activity, SAF izbirnik)            ← edini del z Android API-ji
 │
 ├── parser   IbkrXmlParser, IbkrCsvParser  → List<Trade>, List<CashTransaction>
 ├── archive  ArchiveStore (branje/pisanje), Merger (brez dvojnikov), BackupManager
 ├── logic    FifoCalculator → Lot, LotClosure; HoldingPeriod (davčni razredi)
 ├── report   CsvReportWriter, HtmlReportWriter
 └── log      ErrorLog → napake.log
model: Instrument, Trade, CashTransaction, Lot, LotClosure, Archive
```

Datoteke v zasebni mapi aplikacije:

```
files/
  arhiv.json                  glavni arhiv
  izpiski/                    kopije uvoženih izpiskov (nespremenjene), ime = SHA-256
  varnostne_kopije/arhiv_2026-12-14_103000.json
  porocila/
  napake.log
```

## Podatkovni model

- `Instrument`: conid, ISIN, simbol, opis, valuta
- `Trade`: ibTradeId (unikaten ključ), datum in čas, conid, količina (+ nakup, − prodaja), cena, provizija, valuta, tečaj v EUR
- `CashTransaction`: ibTransactionId, datum, conid, vrsta (dividenda, tuji davek, obresti), znesek, valuta, tečaj v EUR
- `Lot` (izračunan): nakupni posel, prvotna in preostala količina, nabavna vrednost v EUR, datum nakupa
- `LotClosure` (izračunan): lot, prodajni posel, količina, dobiček/izguba v EUR, dni imetništva
- `Archive`: verzija formata, seznam instrumentov, poslov, denarnih transakcij, seznam uvoženih izpiskov (hash, ime, obdobje, čas uvoza)

## Faze

Vsaka faza se konča z zelenimi testi in Jakobovim pregledom. Commit šele po potrditvi.

### Faza 0: Priprava
- Preimenuj paket in `applicationId` v `io.github.paco208.ratio` (odločitev 5).
- Dodaj odvisnost Gson (odločitev 1), odstrani `ExampleUnitTest` in `ExampleInstrumentedTest`.
- Pripravi 2–3 izmišljene testne izpiske v `app/src/test/resources/` (Jakob lahko da anonimiziran pravi izpisek kot predlogo za strukturo).

### Faza 1: Model, arhiv, varnostne kopije, dnevnik napak
- Razredi modela.
- `ArchiveStore`: branje in atomarno pisanje arhiva, verzija formata.
- `BackupManager`: kopija z datumom pred vsakim pisanjem, seznam kopij, obnovitev.
- `ErrorLog`: dodajanje vrstic v `napake.log`.
- `ZipExporter`: zapakira celotno mapo `files/` (arhiv, izpiski, kopije, poročila, dnevnik) v en ZIP.
- Testi: zapiši in preberi isti arhiv, obnovitev iz kopije, prazna ali pokvarjena datoteka arhiva.

### Faza 2: Uvoz XML in združevanje
- `IbkrXmlParser` (Flex Query: `Trades`, `CashTransactions`, `SecuritiesInfo`).
- `Merger`: doda samo nove posle po `ibTradeId`, vrne povzetek (dodano, preskočeno, napake).
- Isti izpisek uvožen dvakrat ne doda ničesar (preveri tudi po hashu datoteke).
- Testi: veljaven izpisek, dvojni uvoz, prekrivajoča se izpiska, manjkajoče polje, napačen datum, prazna datoteka.

### Faza 3: Uvoz CSV
- `IbkrCsvParser` za Flex Query CSV (odločitev 2: več sekcij v eni datoteki z oznakami BOS/HEADER/DATA/EOS, narekovaji in vejice v poljih).
- Isti testi kot pri XML. Rezultat mora biti enak kot pri XML za iste posle.

### Faza 4: FIFO in čas imetništva
- `FifoCalculator`: zapira najstarejše lote najprej, podpira delne prodaje.
- `HoldingPeriod`: dni do naslednjega davčnega razreda (25 %, po 5 letih 20 %, po 10 letih 15 %, po 15 letih 0 %).
- Testi: delna prodaja, več nakupov istega dne, prodaja več kot je v enem lotu, prodaja brez kritja (napaka), meja natanko 5 let, zaznana delitev delnic blokira izračun za ta instrument.

### Faza 5: Poročila
- Letno CSV poročilo (posli, zaprti loti z dobičkom v EUR, dividende in tuji davek).
- HTML poročilo z odprtimi loti in odštevalnikom do nižjega razreda.
- Testi: primerjava z vnaprej pripravljeno pričakovano datoteko.

### Faza 6: Uporabniški vmesnik
- Glavni zaslon: gumbi Uvozi izpisek, Pozicije, Poročila, Varnostne kopije.
- Uvoz prek `ACTION_OPEN_DOCUMENT`, izvoz poročil in ZIP kopije prek `ACTION_CREATE_DOCUMENT`.
- Opozorilo v vmesniku: ob odstranitvi aplikacije se arhiv izbriše, zato redno izvozi ZIP.
- Seznam odprtih lotov (RecyclerView) z dnevi do nižjega razreda.
- Dolga opravila (uvoz, izračun) izven glavne niti.
- Pred tem fazo vprašaj Jakoba o videzu zaslonov.

### Faza 7: Zaključek
- Posodobi README (kaj deluje, posnetki zaslona), počisti kodo, pripravi kratek opis za zagovor
  (kje aplikacija bere, piše, dodaja, razčlenjuje, obravnava izjeme in dela z mapami).

### Faza 8 (nadgradnja): Uradni tečaji ECB
- Uvoz CSV datoteke referenčnih tečajev ECB v `files/tecaji/`.
- Če obstaja tečaj ECB za dan posla, ima prednost pred `fxRateToBase`; v poročilu označi, kateri vir je bil uporabljen.
- Testi: manjkajoč tečaj za dan (vikend, praznik: vzemi zadnji prejšnji dan), pokvarjena vrstica.

### Faza 9 (nadgradnja): Delitve delnic
- Razčleni sekcijo Corporate Actions v Flex XML.
- Ob delitvi prilagodi količino in nabavno ceno odprtih lotov (skupna nabavna vrednost ostane enaka).
- Testi: delitev 1:4, obratna delitev 10:1, delitev med dvema delnima prodajama.

## Izven obsega

Samodejni uvoz prek Flex Web Service, internet, baza, simulacija prodaje, izvoz za eDavki.
To je del ločenega spletnega projekta (Arca).

## Opomba

Davčni izračuni so pripomoček in jih je treba preveriti glede na FURS.
