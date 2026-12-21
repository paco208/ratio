# Testni izpiski

Vsi izpiski so izmišljeni (račun U0000001, ID-ji, cene in tečaji so naključni).

- `flex_2024.xml`: Flex Query XML za leto 2024 (AAPL, MSFT, VWCE; dva nakupa istega dne, delna prodaja čez dva lota, dividende, tuji davek, obresti).
- `flex_2024.csv`: isti izpisek kot `flex_2024.xml` v obliki Flex Query CSV z oznakami sekcij.
- `flex_2024h2_2025h1.xml`: prekriva se s `flex_2024.xml` (posel 900000106 in obresti 920000105 sta dvojnika) in doda posle iz 2025.
- `activity_2024.csv`: Activity Statement CSV, ki ga Ratio ne uvaža; uporablja se za test sporočila o napačni obliki.
