# Ratio

Android aplikacija za arhiviranje borznih poslov iz izpiskov Interactive Brokers (IBKR). Aplikacija deluje samo z datotekami na napravi, brez spleta in brez baze.

## Opis

IBKR hrani izpiske omejeno časa, zato Ratio iz njih zgradi lasten trajni arhiv poslov. Uporabnik uvozi izpisek (CSV ali XML), aplikacija ga prebere in posle shrani v svojo datoteko.

## Funkcije

- Uvoz IBKR izpiskov v formatu CSV ali XML
- Združevanje več izpiskov v en arhiv brez podvojenih poslov
- Pregled odprtih pozicij po FIFO lotih in časa imetništva
- Izvoz letnega poročila v CSV
- Varnostne kopije arhiva z datumom v imenu datoteke
- Beleženje napak pri branju v dnevniško datoteko

## Tehnologije

- Java
- Android

## Status

V razvoju.
