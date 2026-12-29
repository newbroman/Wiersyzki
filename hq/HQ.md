# Wierszyki HQ

The record of the app "Wierszyki" (Polish through rhymes, sayings, idioms and jokes). Started 29 Dec 2026 by its lead,
the project thread "Lead Wierszyki". The repository's name is spelled `Wiersyzki`.

## State, 29 Dec 2026
| Where | Version |
|---|---|
| Web page, https://newbroman.github.io/Wiersyzki/ | 1.14.0 |
| Android | 1.14.0 (code 2), on Internal testing since 29 Dec 2026, 23:45 UTC |

Play id, now permanent: `uk.newbroman.wierszyki`. Join link for the internal tester:
https://play.google.com/apps/internaltest/4700730593311969587 . Until Google has reviewed the app, Play shows it as
"uk.newbroman.wierszyki (unreviewed)".

The shared release account has three rights for this app, saved by Martin on 29 Dec 2026: edit and delete draft apps,
release to testing tracks, manage store presence. Going public needs "release to production" as well. Take away "edit and
delete draft apps" once the app is public.

## Martin's decisions
- 29 Dec 2026: add Wierszyki to Google Play, starting on Internal testing.
- 29 Dec 2026: leave out the four Tuwim poems in the Play version.
- 29 Dec 2026: the 14 rhymes marked Unverified "come from you" (Claude), from an earlier version of the app.
- 29 Dec 2026, 22:51 UTC: yes to merging PR 1, creating the app in Google Play and sending 1.13.0 to Internal testing.
- 29 Dec 2026, 23:43 UTC: yes to merging 1.14.0, sending it to Internal testing and creating the three supporter payments.
- 29 Dec 2026, 23:04 UTC: Wierszyki needs supporter pages, version numbers and, if possible, more languages. Working
  reading: in 1.14.0, after 1.13.0 is on Internal testing; levels and prices as in Polski, unlocking nothing.

## Which texts go into the Android app
Google Play reaches many countries, so the app takes only texts that are free everywhere, as far as we can tell. This is
our reading, not legal advice.

| Texts | In the app | Why |
|---|---|---|
| Wlazł kotek na płotek, Stary niedźwiedź mocno śpi, Idzie rak | yes | traditional |
| Stefek Burczymucha, Zła zima, Pranie | yes | Maria Konopnicka died in 1910 |
| Zosia Samosia, Słoń Trąbalski, Okulary, Rzeczka | no, Martin 29 Dec | Julian Tuwim died in 1953: free in Poland, the EU and the UK since 2024, but probably protected in the USA for 95 years from publication (1930s) |
| Pada deszcz, Gwiazdeczko mała, Pszczółka, Kurka wodna, Słoneczko, Zima, Grzybobranie | yes | written by Claude; web searches on 29 Dec found no published match, which is not proof. "Pszczółka" was titled "Pszczółka Maja", the name of a well-known cartoon bee |
| Jedzie pociąg z daleka | yes | the opening two lines are a song credited as traditional (churchofjesuschrist.org songbook, "Słowa i muzyka: tradycyjne"); the last two were written by Claude |
| Idzie niebo ciemną nocą | no, removed | its first line is the first line of a poem by Ewa Szelburg-Zarembina (died 1986, protected) |
| Siedzi żabka na liściu, Zajączek, Morze, Wróbelek, Karuzela | no, removed | no published match found, but the Polish has mistakes or reads oddly ("nogi zwisa", "piękło"); they are in the history at 7c13d05 |
| Two older Unverified versions of Wlazł kotek and Stary niedźwiedź | no | the checked versions are in |
| Proverbs and idioms | yes | traditional |
| Jokes | yes | folk jokes; their sources are humour websites, and the wording was not compared with them |

## How the Android app differs from the web page
- No OpenAI: no key, no Whisper, no "Generate with AI". From 1.14.0 Google's payment library adds the internet permission;
  the app itself still loads nothing from the internet.
- The supporter page (☰ menu) shows only in a copy from Google Play.
- The microphone opens the phone's own speech screen. "Hear your attempt" is not there, because the app gets words, not sound.
- Help has an About part with the privacy policy, a feedback button (Play copies only) and the version.

## Against the Hollingham Apps baseline
Done: feedback button, bars, Help and About, privacy page, target 36, release from GitHub, no tracking.
Since 1.14.0 also supporter payments and menus and help in 14 languages. Missing: a light theme, a label on every icon button.

## Releasing
1. Raise `versionCode` and `versionName`, `APP_VERSION` in `index.html`, and update `store/whatsnew/whatsnew-en-GB`.
2. With Martin's yes: Actions > Release > Run workflow, `track` internal. The first upload went as `status` draft with
   "Save and publish" in the Play Console; from now on `status` completed should work on Internal testing.

The supporter payments £1.99, £4.99 and £9.99 are active in Google Play since 29 Dec 2026 (174 countries). When the content
rating form is filled in, digital purchases are Yes. Store text and pictures: Actions > Store listing.

Three repository secrets, set by Martin: `UPLOAD_KEYSTORE_B64`, `UPLOAD_KEYSTORE_PASS`, `PLAY_SERVICE_ACCOUNT_JSON`.

## Not tested
A real phone. The page was walked through in a desktop browser at both phones' sizes, with the phone's speech imitated.

## Open
- PR 1 also changed the web page: the list after Pszczółka is mended, so Kurka wodna, Słoneczko, Zima and
  Grzybobranie show for the first time, and the six removed rhymes are gone. The Tuwim poems stay on the web page.
- The eight rhymes written by Claude have not been checked by a native speaker.
- 15 sayings are marked Unverified in the app. The Polish explanations have not been checked by a native speaker.
- The menus and help in the 12 new languages were translated by Claude and checked by nobody else. The rhymes, sayings,
  idioms, jokes and grammar notes are still explained in English only (some also in Polish).
