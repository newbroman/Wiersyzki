# Wierszyki on Google Play: the first public release

Prepared 30 Dec 2026 for 2.0.2 (code 6). Martin declared the answers below on a card at 22:03 UTC that day, with the yes to
production. Martin accepts any terms in person. In the Console that day: all 11 forms empty, no category, no production countries.

## Order
1. The answers below are entered in App content, and Martin ticks the content rating's terms.
2. Store settings: app, Education. Production countries: all.
3. Merge the store text, then Actions > Store listing.
4. Production > Create new release > Add from library, code 6 (by hand: the release account has no production right).
5. Publishing overview: send for review.
6. Once public: take "Edit and delete draft apps" away from the release account.

## App content: answers, declared by Martin
| Form | Answer | Why |
|---|---|---|
| Privacy policy | https://newbroman.github.io/Wiersyzki/privacy.html | |
| Ads | No | There are none |
| Sign in details | Everything is available without special access | No accounts |
| Content rating | hollingham.apps@gmail.com, "All other app types". Yes to educational product and to buying digital goods; No to chance-based purchases. Yes to alcohol references if asked | Supporter payments. Two jokes and a saying mention drinking |
| Target audience | 13 to 15, 16 to 17, 18 and over; not aimed at children | Under 13 brings in the Families policy |
| Data safety | Voice or sound recordings: collected, not shared, not ephemeral, optional, app functionality, encrypted in transit. No accounts | The phone's own speech service may send the sound to its maker. As declared for Polski |
| Advertising ID | No | Not used |
| Government, financial, health | No, none, none | |
| Trader status and terms | Yes, https://newbroman.github.io/Wiersyzki/terms.html | The account is a trader |

## Store text
`store/listing.json`: English and 11 more languages (Claude's translations, no native check). Play offers no Welsh and no
Nynorsk. It says "traditional rhymes" and "teenagers and adults", so that the app is not taken for a children's app.

## For the next version (code 7)
In the pull request from `claude/saying-sources`, not merged: sources for the sayings marked "Unverified", found by search (the WSJP pages themselves could not be opened that day):
- 2 https://wsjp.pl/haslo/podglad/1641/co-nagle-to-po-diable
- 3 https://wsjp.pl/haslo/podglad/7170/nie-ma-tego-zlego-co-by-na-dobre-nie-wyszlo
- 6 https://sjp.pwn.pl/ciekawostki/haslo/nie-wszystko-zloto-co-sie-swieci;5542121.html
- 7 https://wsjp.pl/index.php/haslo/podglad/3898/jak-sobie-poscielesz-tak-sie-wyspisz
- 8 https://wsjp.pl/index.php?id_hasla=6318
- 11 https://sjp.pwn.pl/ciekawostki/haslo/Lepiej-pozno-niz-wcale;5542054.html
- 12 https://wsjp.pl/haslo/podglad/1521/cicha-woda-brzegi-rwie
- 14 https://wsjp.pl/index.php/haslo/podglad/12560/apetyt-rosnie-w-miare-jedzenia
- 15 https://wsjp.pl/haslo/podglad/6126/kto-rano-wstaje-temu-pan-bog-daje
- 13 "Nie chwali się rzemieślnik, lecz jego dzieło": no source found; proposal to Martin: remove it.
