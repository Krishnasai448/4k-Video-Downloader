# LinkLoad

**Paste. Choose Quality. Download.**

LinkLoad is a fast, privacy-first native Android media-link assistant and authorized direct media downloader built with **Kotlin** and **Jetpack Compose**.

---

## Key Features

- **Dark-first Material 3 UI** with custom **Plus Jakarta Sans** and **JetBrains Mono** typography and responsive bottom bar / navigation rail layouts.
- **Smart Link Analysis & Platform Routing** for:
  - **Direct Media URLs** (`.mp4`, `.webm`, `.mov`, `.mkv`, `.jpg`, `.png`, `.webp`, `.gif`, `.mp3`, `.m4a`, `.wav`) — genuine streaming HTTP download with MIME verification.
  - **Instagram** (`reel`, `p`, `tv`, `stories`), **Facebook** (`watch`, `reel`, `videos`, `fb.watch`), **X (Twitter)** (`x.com`, `twitter.com`), and **YouTube** (`watch`, `shorts`, `youtu.be`) — safe platform recognition, open original post, official creator-export guides, and zero-permission owned media import.
- **Honest Quality Selection** — only displays genuinely verified source options and explicitly notifies when 4K is unavailable. Never upscales or invents quality tiers.
- **Real Download Engine & Manager** — OkHttp buffered streaming, validated redirect hops (SSRF protection), HTTP `206` byte-range resume with `If-Range`/`ETag`, real measured speed & ETA, pause/resume/cancel/retry, duplicate detection, SHA-256 integrity verification, foreground service (`dataSync`), and notifications.
- **Offline Media Library** — Room database history + Android `MediaStore` integration with `All`, `Videos`, `Images`, `Audio`, and `Failed` tabs, Coil thumbnails, open/play, share, rename, delete, and details view.
- **Share-to-LinkLoad** — Supports Android Sharesheet (`ACTION_SEND` text/plain, including multiple URLs) and `ACTION_VIEW` HTTP/HTTPS links.
- **Privacy First** — No accounts, no paid APIs, no tracking, no ads, no background clipboard reading, and no social-media password/cookie collection.

---

## Supported vs. Restricted Sources

| Source | Status | What LinkLoad Provides |
| --- | --- | --- |
| Direct HTTP/HTTPS media URLs | **Downloadable** | Header check, honest quality, resume-capable download, MediaStore save |
| Instagram | **Restricted** | Link identification, open post, owned media import, official Accounts Center export steps |
| Facebook | **Restricted** | Link identification, open post, owned media import, official Download Your Information steps |
| X (Twitter) | **Restricted** | Link identification (incl. `twitter.com`), open post, archive media import steps |
| YouTube | **Restricted** | Video vs. Shorts detection, open official app/web, YouTube Studio & Google Takeout export steps |

---

## Architecture

```text
app/src/main/java/com/linkload/downloader/
├── data/
│   ├── database/        # Room entities, DAO, LinkLoadDatabase
│   ├── preferences/     # DataStore Preferences
│   └── repository/      # DownloadRepository
├── domain/
│   ├── model/           # Platform, Status, Quality, Download, Settings models
│   └── usecase/         # AnalyzeLinkUseCase
├── downloader/
│   ├── engine/          # DirectMediaDownloader (OkHttp streaming, HTTP 206 resume)
│   ├── network/         # HttpClientFactory, NetworkStatusHelper
│   ├── queue/           # DownloadQueueManager
│   └── storage/         # MediaStorageManager (MediaStore, SHA-256, dimension probe)
├── platform/
│   ├── instagram/
│   ├── facebook/
│   ├── xplatform/
│   └── youtube/
├── receiver/            # DownloadActionReceiver, BootCompletedReceiver
├── service/             # LinkLoadDownloadService, NotificationHelper
├── navigation/          # NavRoutes
├── ui/                  # home, analysis, quality, queue, downloads, settings, components, theme
└── util/                # UrlSecurityValidator, MediaTypeResolver, FormatUtils
```

---

## Building Locally & via GitHub Actions

See [`BUILD_INSTRUCTIONS.md`](BUILD_INSTRUCTIONS.md) for step-by-step beginner instructions to download `app-debug.apk` and `LinkLoad-Android-Source.zip` directly from GitHub Actions without installing Android Studio.

### Local Gradle commands

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

---

## Documentation

- [`BUILD_INSTRUCTIONS.md`](BUILD_INSTRUCTIONS.md)
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)
- [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)

## Security & Compliance Note

LinkLoad intentionally does **not** perform unauthorized scraping, DRM removal, login bypassing, or extraction of protected streams from social platforms. URL validation blocks unsupported schemes, embedded credentials, and private/loopback/metadata IP ranges to reduce SSRF risk.
