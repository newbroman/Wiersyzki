# Wierszyki: notes for a coding session

Read `hq/HQ.md` first: it is the app's record (state, Martin's decisions, open items). Keep it current.

- The web page is `index.html`. The Android app is native Kotlin from 2.0; `tools/app-page/build.mjs` takes its texts out of the page.
- GitHub Pages serves `main`, so merging to `main` changes the live web page. Ask Martin before merging, except for changes
  to the records only (`hq/`, this file). This repository is public: nothing private goes in it.
- A rhyme goes into the Android app only when its rights are clear: add its id to `KEEP` in `build.mjs` and say why in `hq/HQ.md`.
- After changing the page: raise `CACHE_VERSION` in `sw.js`, and check it at 360x800 and 424x944 with text 15% larger.
- `IN_APP` in `index.html` marked what differed while the Android app was that page; its texts are still used by the app.
- The app's own texts are in `android/texts/`, in 14 languages; look at the pictures of the screens (branch `claude/kotlin-shots`)
  after changing one. The names and JSON in `Store.kt` are those of the web page's storage: keep them, or saved items are lost.
- Nothing goes to Google Play without Martin's yes for that release. Internal testers: the shared list, hollingham.apps only.
- No passwords, keys or signing details in the repository, a pull request or a chat.
- Interface texts: English and Polish in `index.html`, the other 12 languages in `languages/*.json`. After changing any text run
  `node tools/languages.mjs`, which checks every language and writes `languages.js`; the build fails if one is missing.
