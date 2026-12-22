# Cleanify

<p align="center">
  <img src="docs/images/store/feature-graphic.png" width="720" alt="Cleanify: room for what matters" />
</p>

<p align="center">
  <a href="../../releases/latest"><img alt="Releases" src="https://img.shields.io/badge/download-latest%20release-D9982A" /></a>
  <a href="../../actions/workflows/ci.yml"><img alt="CI" src="https://github.com/ShayorForYou/cleanify/actions/workflows/ci.yml/badge.svg" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-5B8BCB" />
  <img alt="No internet permission" src="https://img.shields.io/badge/internet-none-5B8BCB" />
</p>

Find what fills your Android phone, and decide what goes. Cleanify scans your storage, ticks only what is safe to remove, and keeps a bin for second thoughts. No ads, no internet permission: everything happens on your phone.

## Screenshots

<p align="center">
  <img src="docs/images/store/01-home.png" width="190" alt="Home: space ready to clean, new files this week, large files, duplicates and similar photos" />
  <img src="docs/images/store/02-clean.png" width="190" alt="Clean: junk in groups, with the safe ones already ticked" />
  <img src="docs/images/store/03-done.png" width="190" alt="Done: 205 MB freed" />
  <img src="docs/images/store/04-duplicates.png" width="190" alt="Duplicates: sets of identical files with the extra copies chosen" />
</p>
<p align="center">
  <img src="docs/images/store/05-similar.png" width="190" alt="Similar photos: shots taken moments apart, with the best one marked" />
  <img src="docs/images/store/06-storage.png" width="190" alt="Storage: a ring showing what takes up space" />
  <img src="docs/images/store/07-apps.png" width="190" alt="Apps: sizes, with app, data and cache split out" />
  <img src="docs/images/store/08-dark.png" width="190" alt="The home screen in the dark theme" />
</p>

## Features

**Clean**
- Finds temporary files, unfinished downloads, thumbnail caches, empty folders, logs, APK installers and leftovers of removed apps.
- Only what is certainly safe is ticked in advance. Open any group to see and choose every item.
- Clears the caches apps keep on shared storage, through Android's own dialog (Android 12 and newer).

**Files**
- Large files, old downloads, screenshots and chat media, plus images, videos, audio, documents and archives.
- Search every file by name, filter by type, and sort by size, date or name.
- Tap to choose, open a file to check it, or select everything at once.

**Duplicates and similar photos**
- Duplicates are matched by the SHA-256 of their whole content, wherever they are.
- Similar photos are shots taken moments apart that look alike, with the most detailed one marked.
- One of each set always stays, whatever you tap.

**Apps**
- App, data and cache size, and when each app was last opened.
- See what you haven't opened for 30 days, and uninstall several in a row.

**Your storage over time**
- A ring of what takes up space, from apps to documents.
- What arrived and what you freed, by day, week or month. Drag across the chart to read it.

**Design**
- Every control is custom, from the search bar to the charts. No Material components.
- Icons fly between screens, digits roll, and dust drifts into a ring while it cleans.
- Light, dark and automatic themes, and two columns on wide screens.

## Safe by design

- **You confirm everything.** Nothing is removed without a last question.
- **The bin.** Files you choose can wait there for 30 days and be put back where they were. Junk such as temporary files and thumbnails is deleted right away.
- **Checked again.** A file that changed since the scan is skipped.
- **Folders** are removed only when they are empty; Android itself refuses anything else.

## Fast

- The file index is a set of flat arrays instead of an object per file. In the unit tests, analysing 297,600 files took about 60 ms of CPU time on a laptop.
- Folders are read in parallel, with one system call per entry.
- Duplicates pass three sieves (size, a 12 KB sample, then SHA-256), so most files are never read in full.
- Lists, thumbnails and searches do their work off the main thread. The APK is about 1.4 MB.

## Permissions

| Permission | Why |
|---|---|
| All files access | To find and remove the files you choose |
| Usage access (optional) | App sizes, and which apps you no longer open |
| List of installed apps | To tell leftovers from the folders of apps you still have |

More in [PRIVACY.md](PRIVACY.md).

## What it does not do

- **Clear private app caches for you.** Android allows no app to do that. Cleanify shows their size and opens the right settings page.
- **"Boost" memory.** Closing apps makes a phone slower, not faster.

## Download

Get the latest APK from [Releases](../../releases/latest). Requires Android 8.0 or newer.

## Building

Open the project in Android Studio, or run:

```sh
./gradlew installRelease       # build and install, signed with your debug key
./gradlew testDebugUnitTest    # unit tests
```

| Where in `app/src/main/java/com/shayor/cleanify` | What |
|---|---|
| `data/` | The scanner, file index, analysis, duplicates, bin and cleaner |
| `ui/kit/` | The custom design system: surfaces, controls, charts and icons |
| `ui/screens/` | The screens |

## Releases

GitHub Actions builds a release when a version tag is pushed:

1. Set `versionName` (and bump `versionCode`) in [`app/build.gradle.kts`](app/build.gradle.kts).
2. Write the release notes in `.github/release-notes/<version>.md`.
3. Commit and push to `main`, then tag and push the tag: `git tag 1.1.0 && git push origin 1.1.0`.

The [workflow](.github/workflows/ci.yml) checks that the tag matches `versionName`, runs the tests and lint, builds a signed APK, checks that it isn't debug-signed, and publishes it with its SHA-256. Signing uses four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`.

[`tools/store_images.sh`](tools/store_images.sh) rebuilds the images above from the plain screenshots in [`docs/images/store/screens`](docs/images/store/screens).

## Credits

[Outfit](https://github.com/Outfitio/Outfit-Fonts) typeface, under the SIL Open Font License ([`licenses/Outfit-OFL.txt`](licenses/Outfit-OFL.txt)).
