# Wierszyki HQ

The record of the app "Wierszyki" (Polish through rhymes, sayings, idioms and jokes). Started 29 Dec 2026 by its lead,
the project thread "Lead Wierszyki". The repository's name is spelled `Wiersyzki`.

## State, 30 Dec 2026
| Where | Version |
|---|---|
| Web page, https://newbroman.github.io/Wiersyzki/ | 1.14.2 |
| Android, native Kotlin | 2.0.2 (code 6), PUBLIC since 30 Dec 2026 (submitted 22:36 UTC, seen public 22:55 UTC, 178 countries/regions), https://play.google.com/store/apps/details?id=uk.newbroman.wierszyki ; on Internal testing since that morning; 2.0.1 (code 5) before it |

Play id, now permanent: `uk.newbroman.wierszyki`. Join link for the internal tester:
https://play.google.com/apps/internaltest/4700730593311969587 .

The shared release account has two rights for this app: release to testing tracks, and manage store presence. Martin took
"edit and delete draft apps" away on 1 Jan 2027. It has no "release to production", so a public release is made by hand in
the Console, or Martin adds that right.

## Martin's decisions
- 29 Dec 2026: add Wierszyki to Google Play, starting on Internal testing.
- 29 Dec 2026: leave out the four Tuwim poems in the Play version.
- 29 Dec 2026: the 14 rhymes marked Unverified "come from you" (Claude), from an earlier version of the app.
- 29 Dec 2026, 22:51 UTC: yes to merging PR 1, creating the app in Google Play and sending 1.13.0 to Internal testing.
- 29 Dec 2026, 23:43 UTC: yes to merging 1.14.0, sending it to Internal testing and creating the three supporter payments.
- 29 Dec 2026, 23:04 UTC: Wierszyki needs supporter pages, version numbers and, if possible, more languages. Working
  reading: in 1.14.0, after 1.13.0 is on Internal testing; levels and prices as in Polski, unlocking nothing.
- 29 Dec 2026, 23:55 UTC: the app should become native Kotlin in time, but hold that until Martin says so.
- 29 and 30 Dec 2026: have the app reviewed by Impeccable, and again after the changes. Martin also got a review from Google Gemini.
- 30 Dec 2026, 00:10 UTC: the learner must be able to slow the speech down.
- 30 Dec 2026, 00:11 UTC: listening must not depend on Google's pop-up window, and asking for the microphone permission is fine.
- 30 Dec 2026, 00:20 UTC: yes to merging 1.14.1, updating the web page and sending it to Internal testing.
- 30 Dec 2026, 00:21 UTC: "Let's apply all your ideas ... When ready, convert to Kotlin and then push to play." Working
  reading: Internal testing, not public; the web page stays as it is.
- 30 Dec 2026, 00:24 UTC: leave the Polish speaker's recordings out for now. Offer a choice of Polish voices.
- 30 Dec 2026, 01:54 UTC: the flashcards in the five minutes should be word practice where the app checks what you say, not
  a question of honesty. Built in 2.0.1: a new card is heard and repeated first; after that the meaning is shown, the
  learner says the Polish, and the app marks it. Without a microphone the learner looks at the answer and marks it.
- 30 Dec 2026, 07:41 UTC: yes to sending 2.0.1 to Internal testing.
- 30 Dec 2026, 07:54 UTC: the speaking practice "works well", but the first two exercises were the same as earlier that
  morning. They changed once a day; from 2.0.2 every round goes on to the next line and saying.
- 30 Dec 2026, 08:12 UTC: yes to sending 2.0.2 to Internal testing.
- 30 Dec 2026, 21:59 UTC: "lets take them through to production"; 22:03 UTC: declared the answers in `hq/PLAY.md` and said yes
  to sending 2.0.2 to production, with the new store text. 22:36 UTC: declared also that jokes refer to violence, and said yes to sending.
- 1 Jan 2027, 01:52 UTC: yes to putting the new OpenAI models on the web page (1.14.2): `gpt-6-luna` for `gpt-4o-mini`, which
  ends 14 January 2027, and `gpt-transcribe` for `whisper-1`, which ends 26 February 2027. Not tried with a real key.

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

## The Android app from 2.0
Native Kotlin (Jetpack Compose), one activity, no web view. Its texts come out of the web page when it is built; see the
README for the files. What it has beyond the web page:
- the explanations of every rhyme, saying, idiom, joke and dictionary word in 12 more languages (Sonnet subagents
  translated them, 30 Dec 2026; no native speaker has checked them). With the app in Polish the translations are English;
- words that light up as they are said, where the phone's speech engine tells the app which word it is at;
- today's five minutes, fill the gap by ear, any tapped word on a flashcard, light and dark colours, tablets and landscape;
- a choice among the phone's Polish voices, numbered because the phone gives only codes. Those that need the internet say so.
  The choice shows only where the phone has more than one.

Not in the app: OpenAI, "Hear your attempt" (the app gets words, not sound), the rhymes that are not in the table above.
The microphone uses the phone's speech service while the words stay in view. Without the permission, or where the service will
not listen for apps or has no Polish, the phone's own speech window opens instead.

At its first start 2.0 reads what the web version of the app had saved (`Migrate.kt`) and leaves that storage as it is. Backup
files work both ways, except that the web page ignores the learner's own words.

## Against the Hollingham Apps baseline
Done: feedback button, bars, Help and About with the version last, privacy page, target 36, release from GitHub, no
tracking, supporter payments, 14 languages with Android's own language setting per app, light theme, labels on every button.

## Releasing
1. Raise `versionCode` and `versionName` (`APP_VERSION` in `index.html` is the web page's own), and update `store/whatsnew/whatsnew-en-GB`.
2. With Martin's yes: Actions > Release > Run workflow, `track` internal. `status` completed.

The supporter payments £1.99, £4.99 and £9.99 are active in Google Play since 29 Dec 2026 (174 countries). When the content
rating form is filled in, digital purchases are Yes. Store text and pictures: Actions > Store listing.

Three repository secrets, set by Martin: `UPLOAD_KEYSTORE_B64`, `UPLOAD_KEYSTORE_PASS`, `PLAY_SERVICE_ACCOUNT_JSON`.

## Not tested
A payment, and TalkBack on a real phone. Martin tried 2.0.1 and 2.0.2 on a phone, 30 Dec 2026: both work well.
2.0 was also looked at in pictures of every screen at both phones' sizes, and updated from
1.14.1 on a virtual phone (branches `claude/kotlin-shots` and `claude/kotlin-phone`).

## Impeccable's audit of 2.0, 30 Dec 2026: 18 of 20
Scored by Claude with Impeccable's audit, from pictures of every screen and the virtual phone; 1.14.1 had 13.
- Accessibility 4: every main colour pair passes 4.5 to 1 in both themes; buttons 48 dp; screens read at letters twice the size.
- Performance 4: native, no web view (one is opened once, to read the old saved items).
- Adapting to the device 3: turns, and holds together on a tablet, but in one column.
- Themes 4: light, dark or as the phone. Dynamic colour is left out on purpose, to keep the app's own look.
- Patterns to avoid 3: many screens are still lists of similar cards.

## The two reviews, 1.14.1
- Our score with Impeccable's audit: 9 of 20 before, 13 of 20 after. What holds it back is the missing light theme, with
  colours written into the code one by one. Left as they are: cards inside cards on three rhyme tabs, the soft glow behind the page.
- From Gemini, true and mended: the last quiz answer counted twice; answers always in the same order; the sayings quiz gave
  the right answer away by its length; 12 jokes that no menu showed; idioms missing from the flashcard filter and the
  saved count; quiz results not kept; two repeated rhymes on the web page, five repeated sayings, eight repeated dictionary
  words; a grammar mistake in "Mieć węża w kieszeni"; saying themes only in English.
- Removed: rhymes 1 and 4 (web page only), sayings 1, 4, 5, 9 and 10, jokes 1 to 12. Each was an unverified repeat, or a
  joke that no menu showed and that mostly did not work in Polish. They are in the history at 679cf8c.
- Not faults: the repository's spelling in the web address; Tuwim not named in the app, which has none of the poems.
- Data safety, before any track other than Internal testing: Google counts on-device transfer to another app as sharing,
  except when the learner starts it and expects it. The speech service's sound has to be considered in that form.

## Open
- PR 1 also changed the web page: the list after Pszczółka is mended, so Kurka wodna, Słoneczko, Zima and
  Grzybobranie show for the first time, and the six removed rhymes are gone. The Tuwim poems stay on the web page.
- The eight rhymes written by Claude have not been checked by a native speaker.
- 10 sayings are marked Unverified in the app. The Polish explanations have not been checked by a native speaker.
- The menus and help in the 12 new languages were translated by Claude and checked by nobody else.
