# Wierszyki: notes for a coding session

Read `hq/HQ.md` first: it is the app's record (state, Martin's decisions, open items). Keep it current.

- The web page is `index.html`. The Android app shows the same page, built by `tools/app-page/build.mjs`.
- GitHub Pages serves `main`, so merging to `main` changes the live web page. Ask Martin before merging, except for changes
  to the records only (`hq/`, this file). This repository is public: nothing private goes in it.
- A rhyme goes into the Android app only when its rights are clear: add its id to `KEEP` in `build.mjs` and say why in `hq/HQ.md`.
- After changing the page: raise `CACHE_VERSION` in `sw.js`, and check it at 360x800 and 424x944 with text 15% larger.
- `IN_APP` in `index.html` marks what differs in the Android app.
- Nothing goes to Google Play without Martin's yes for that release. Internal testers: the shared list, hollingham.apps only.
- No passwords, keys or signing details in the repository, a pull request or a chat.
- Interface texts: English and Polish in `index.html`, the other 12 languages in `languages/*.json`. After changing any text run
  `node tools/languages.mjs`, which checks every language and writes `languages.js`; the build fails if one is missing.
