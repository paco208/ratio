# Ratio: navodila za Claude Code

Ratio je šolska Android aplikacija (Java), ki iz IBKR izpiskov gradi trajen arhiv borznih poslov.
Pri predmetu je poudarek na **delu z datotekami**: brez interneta, brez baze (ne Room, ne SQLite), brez strežnika.

Celoten plan po fazah je v `docs/PLAN.md`. Pred delom ga preberi in nadaljuj pri prvi nedokončani fazi.

## Kako delaš

- Delaj eno fazo naenkrat. Na koncu faze poženi teste, povzemi, kaj je narejeno, in se ustavi.
- **Odločitve vedno vprašaj Jakoba.** Če naletiš na izbiro, ki ni zapisana v tabeli "Odločitve" v `docs/PLAN.md`
  (format, knjižnica, ime paketa, obnašanje ob napaki, videz zaslona ...), ne izbiraj sam:
  predstavi 2–3 možnosti s prednostmi in slabostmi, priporoči eno in počakaj na odgovor.
  Ko se Jakob odloči, odločitev vpiši v tabelo.
- Ne commitaj in ne pushaj brez Jakobove potrditve.
- Z Jakobom se pogovarjaj slovensko.
- Ne dodajaj funkcij izven obsega (glej "Izven obsega" v planu).

## Pravila kode

- Paket `io.github.paco208.ratio`. Besedila na zaslonu slovensko v `strings.xml`, imena in komentarji v kodi angleško,
  sporočila commitov slovensko.
- Java 11, minSdk 29, `java.time` za datume, `BigDecimal` za zneske in količine (nikoli `double`).
- Jedro (`model`, `parser`, `archive`, `logic`, `report`) je čista Java brez Android razredov,
  da ga lahko testiraš z JUnit na JVM (`./gradlew test`). Android API-ji so samo v `ui`.
- Posli so vir resnice. Loti in poročila se vedno izračunajo znova iz arhiva in se nikoli ne shranjujejo ročno.
- Vsak zapis v arhiv: najprej varnostna kopija, nato pisanje v začasno datoteko in preimenovanje (atomarno).
- Napaka v eni vrstici izpiska ne ustavi uvoza: zapiši jo v `napake.log` (čas, datoteka, vrstica, razlog) in nadaljuj.
- Za vsako novo logiko napiši teste. FIFO logika mora imeti teste za delne prodaje, več nakupov istega dne
  in zaznano delitev delnic (dokler faza 9 ni narejena).
- Testni izpiski v `app/src/test/resources/` so izmišljeni ali anonimizirani. Pravih izpiskov, številk računov
  ali Flex tokenov nikoli ne dodaj v repozitorij.

## Ukazi

- Testi jedra: `./gradlew test`
- Build: `./gradlew assembleDebug`
