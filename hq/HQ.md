# Wierszyki HQ

The record of the app "Wierszyki" (Polish through rhymes, sayings, idioms and jokes). Started 29 Dec 2026 by its lead,
the project thread "Lead Wierszyki". The repository's name is spelled `Wiersyzki`.

## State, 29 Dec 2026
| Where | Version |
|---|---|
| Web page, https://newbroman.github.io/Wiersyzki/ | 1.12.0 |
| Android, branch `claude/android-app` | 1.13.0 (code 1), not on Google Play yet |

Planned Play id: `uk.newbroman.wierszyki`. It becomes permanent with the first upload.

## Martin's decisions
- 29 Dec 2026: add Wierszyki to Google Play, starting on Internal testing.

## Which texts go into the Android app
Google Play reaches many countries, so the app takes only texts that are free everywhere, as far as we can tell. This is
our reading, not legal advice.

| Texts | In the app | Why |
|---|---|---|
| Wlazł kotek na płotek, Stary niedźwiedź mocno śpi, Idzie rak | yes | traditional |
| Stefek Burczymucha, Zła zima, Pranie | yes | Maria Konopnicka died in 1910 |
| Zosia Samosia, Słoń Trąbalski, Okulary, Rzeczka | no, asked Martin 29 Dec | Julian Tuwim died in 1953: free in Poland, the EU and the UK since 2024, but probably protected in the USA for 95 years from publication (1930s) |
| The 14 rhymes marked Unverified | no, asked Martin 29 Dec | no source is given; "Idzie niebo ciemną nocą" shares its title with a poem by Ewa Szelburg-Zarembina (died 1986, protected) |
| Two older Unverified versions of Wlazł kotek and Stary niedźwiedź | no | the checked versions are in |
| Proverbs and idioms | yes | traditional |
| Jokes | yes | folk jokes; their sources are humour websites, and the wording was not compared with them |

## How the Android app differs from the web page
- No OpenAI: no key, no Whisper, no "Generate with AI". No internet permission at all.
- The microphone opens the phone's own speech screen. "Hear your attempt" is not there, because the app gets words, not sound.
- Help has an About part with the privacy policy, a feedback button (Play copies only) and the version.

## Against the Hollingham Apps baseline
Done: feedback button, bars, Help and About, privacy page, target 36, release from GitHub, no tracking.
Missing: supporter payments, 14 languages (it has English and Polish), a light theme, a label on every icon button.

## Releasing
1. Raise `versionCode` and `versionName`, `APP_VERSION` in `index.html`, and update `store/whatsnew/whatsnew-en-GB`.
2. With Martin's yes: Actions > Release > Run workflow, `track` internal. The first upload goes as `status` draft, then
   "Save and publish" in the Play Console.

Three repository secrets, set by Martin: `UPLOAD_KEYSTORE_B64`, `UPLOAD_KEYSTORE_PASS`, `PLAY_SERVICE_ACCOUNT_JSON`.

## Not tested
A real phone. The page was walked through in a desktop browser at both phones' sizes, with the phone's speech imitated.

## Open
- Web page, since June: the list entry for Pszczółka Maja is missing its closing brackets, so the eight rhymes after it
  (Kurka wodna to Karuzela) sit inside its quiz questions and never show. Not mended yet, because mending it would publish
  eight more rhymes without a source. It waits for Martin's answer on the 14. The Android app is not affected.
- Martin's answers on the Tuwim poems and the 14 rhymes.
- 15 sayings are marked Unverified in the app. The Polish explanations have not been checked by a native speaker.
