![MediaFlow Banner](Banner_MediaFlow.png)

# MediaFlow

**Multi-platform video and audio downloader** — Desktop (Windows/macOS/Linux) & Android

---

## Overview

MediaFlow is a powerful, open-source application for downloading and extracting media from multiple platforms. It comes in two flavors:

| Platform | Technology Stack | Status |
|----------|------------------|--------|
| **Desktop** | React 19 + TypeScript · Rust + Tauri 2 · yt-dlp · FFmpeg | Active Development |
| **Android** | Kotlin + Jetpack Compose · NewPipeExtractor · OkHttp · Room · WorkManager | Active Development |

Both versions share the same core philosophy: **on-device extraction, no server dependency, privacy-first**.

---

## 📱 MediaFlow Android

### Technology Stack

- **UI**: Jetpack Compose (Material3) with custom design system
- **Architecture**: Clean Architecture (Domain/Data/Presentation layers)
- **DI**: Koin (lightweight, no kapt/Hilt)
- **Database**: Room (SQLite) with KSP
- **Networking**: OkHttp 4.12 (sem Retrofit/Moshi — o extrator devolve objetos prontos)
- **Extraction**: NewPipeExtractor v0.27.1 (on-device, no external binaries)
- **Muxing**: `MediaMuxer` / `MediaExtractor` da plataforma (sem Media3, sem FFmpeg)
- **Downloads**: WorkManager + Foreground Service (persistent, survives app kill)
- **Background**: Kotlin Coroutines + Flow
- **Image Loading**: Coil
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 35 (Android 15)

### Core Features

#### 🎬 Media Extraction (On-Device)
Uses **NewPipeExtractor v0.27.1** for on-device media info extraction — no external binaries, no server required.

Supported sources (what the extractor actually serves on-device):
- **YouTube / YouTube Music** — Videos, shorts, live streams
- **SoundCloud** — Tracks
- **Bandcamp** — Audio
- **MediaCCC** — Talks
- **PeerTube** — Videos

> Instagram, Facebook, TikTok, Twitter/X, Twitch, Reddit and Dailymotion are **not** supported:
the extractor has no service for them and they are blocked upstream. The app says so instead of failing silently.

#### ⬇️ Download Engine
- **OkHttp-based** downloader with progress reporting
- **Referer/Origin headers** auto-configured per platform
- **Resumable downloads** — `.part` + `Range` (206/416), continua de onde parou após falha
- **Free-space check** antes de começar
- **Stream validation** — rejects HTML/JSON responses, validates media containers
- **Merge plan B** — se o mux falhar, o vídeo é salvo sem áudio com aviso

#### 📥 Download Queue & Management
- **WorkManager** for persistent background downloads (survives reboots)
- **Fila real** (`DownloadScheduler`) — respeita o limite de downloads simultâneos, o resto fica `Queued`
- **Network constraint** — não começa sem conexão
- **Cancel / Retry / Remove** por item (cancelar para o Worker de verdade)
- **Progress tracking** com velocidade e notificação por download
- **Clear finished** bulk action

#### 🗂 History
- **Room database** with entities: Downloads, History, Media, Settings
- **History** — downloads concluídos, agrupados por dia, com busca e “clear all”
- **Tocar no item abre o arquivo** no player/galeria do sistema (URI do MediaStore)
- **Media Detail screen** — formatos e metadados antes de baixar

#### ⚙️ Settings
- Download folder picker (Storage Access Framework), ciente do volume (interno ou SD)
- Concurrent downloads limit (1–5) — aplicado pela fila
- Theme: System / Light / Dark
- Notifications toggle

### Architecture

```
com.mediaflow
├── core/
│   ├── designsystem/      # Theme, components, gradients
│   ├── permissions/       # Storage, notification permissions
│   └── utils/             # Intent helpers
├── data/
│   ├── engine/
│   │   ├── NewPipeExtractorEngine   # On-device extraction
│   │   ├── DownloadScheduler        # Fila + limite de simultâneos
│   │   ├── DownloadEngine           # OkHttp downloader (retomável)
│   │   ├── DownloadWorker           # WorkManager worker
│   │   ├── OkHttpDownloader         # Shared HTTP client
│   │   ├── MediaMerger              # Mux audio+video (MediaMuxer)
│   │   ├── MediaFileProbe           # Container validation
│   │   └── MediaStorePublisher      # MediaStore insertion
│   ├── local/
│   │   ├── AppDatabase              # Room database
│   │   ├── dao/                     # DAOs
│   │   ├── entity/                  # Room entities
│   │   └── converter/               # Type converters
│   └── repository/
│       ├── MediaRepositoryImpl
│       ├── DownloadRepositoryImpl
│       ├── HistoryRepositoryImpl
│       └── SettingsRepositoryImpl
├── domain/
│   ├── model/
│   │   ├── MediaInfo, MediaFormat
│   │   ├── DownloadJob, DownloadStatus
│   │   └── AppSettings
│   ├── repository/                  # Repository interfaces
│   └── usecase/                     # Business logic
│       ├── ExtractMediaUseCase
│       ├── StartDownloadUseCase
│       ├── ObserveDownloadsUseCase
│       └── ...
├── features/
│   ├── home/
│   │   ├── HomeScreen, HomeViewModel, MediaDetailScreen
│   ├── queue/
│   │   ├── QueueScreen, QueueViewModel
│   ├── history/
│   │   ├── HistoryScreen, HistoryViewModel
│   └── settings/
│       ├── SettingsScreen, SettingsViewModel
├── navigation/
│   ├── MediaFlowScreen      # Sealed routes + serialization
│   └── MediaFlowBottomBar   # Barra flat (Home · Queue · Settings) com indicador de 2dp
├── di/                      # Koin modules
├── MediaFlowApplication     # App init, Koin, WorkManager
└── MainActivity             # Compose navigation host
```

### Permissions

| Permission | Purpose |
|------------|---------|
| `INTERNET` | Network access for extraction & downloads |
| `ACCESS_NETWORK_STATE` | Connectivity checks / network constraint |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC` | Persistent downloads |
| `POST_NOTIFICATIONS` | Download progress & completion notifications |
| `WRITE_EXTERNAL_STORAGE` (maxSdkVersion=28) | Publicar arquivos no Android 7–9 |

No Android 10+ os arquivos vão para o **MediaStore**: nenhuma permissão de armazenamento
é solicitada (nada de `MANAGE_EXTERNAL_STORAGE` ou `READ_MEDIA_*`).

### Build & Run

```bash
# Requirements: JDK 21, Android SDK 35
cd MediaFlow_android
./gradlew assembleDebug        # Debug APK
./gradlew assembleRelease      # Release APK assinado
./gradlew installDebug         # Install to connected device
```

> **Assinatura**: o release lê `MediaFlow_android/keystore.properties`
> (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) ou as variáveis
> `MEDIAFLOW_STORE_FILE`, `MEDIAFLOW_STORE_PASSWORD`, `MEDIAFLOW_KEY_ALIAS`,
> `MEDIAFLOW_KEY_PASSWORD`. O arquivo é ignorado pelo git — nenhuma senha no build script.

---

## 🖥 MediaFlow Desktop

### Technology Stack

| Layer | Technology |
|-------|------------|
| **Frontend** | React 19 + TypeScript (strict) · Vite 6 · Tailwind CSS 4 · shadcn/ui · Zustand · Zod |
| **Backend** | Rust 1.77+ · Tauri 2 · SQLx (SQLite) · Tokio · Rayon |
| **Media** | yt-dlp (sidecar binary) · FFmpeg (sidecar binary) |

### Core Features

#### 🎬 Media Extraction (yt-dlp)
Leverages **yt-dlp** as a sidecar binary — supports 1000+ sites.

| Platform | Video | Audio |
|----------|-------|-------|
| YouTube / YouTube Music | ✅ | ✅ |
| TikTok | ✅ | ✅ |
| Twitch (VODs/Clips) | ✅ | ✅ |
| Dailymotion | ✅ | ✅ |
| Twitter / X | ✅ | ✅ |
| Reddit | ✅ | ✅ |
| Vimeo | ✅ | ✅ |
| Facebook | ✅ | ✅ |
| SoundCloud | — | ✅ |
| Bandcamp | — | ✅ |

> **Instagram**: Blocked by platform since 2023. Requires authenticated browser cookies — no stable solution. See [yt-dlp#6172](https://github.com/yt-dlp/yt-dlp/issues/6172).

#### ⬇️ Download Manager
- **Tauri commands** for `extract_media_info`, `start_download`, `cancel_download`
- **Real-time progress** via Tauri events (`download-progress`, `download-done`, `download-error`)
- **Cancellation** via oneshot channels per job
- **History** persisted to JSON (max 500 entries)
- **Native notifications** on completion (tauri-plugin-notification)

#### 🔄 FFmpeg Integration
- Sidecar binaries: `ffmpeg.exe`, `ffprobe.exe` bundled in installer
- Post-download conversion/merging (planned in roadmap)

#### 🗂 Library & History
- **SQLite database** (SQLx) with tables: `MediaItems`, `Downloads`, `Settings`
- **Media preview** with thumbnail, duration, format selection
- **Download queue** with per-item controls

#### ⚙️ Settings
- Download directory picker (native dialog)
- Max concurrent downloads
- Default format/quality
- Theme (system/light/dark)
- Language

### Architecture

```
mediaflow/
├── src/                          # React Frontend
│   ├── app/                      # App.tsx, providers
│   ├── components/
│   │   ├── ui/                   # shadcn/ui components (Button, Card, Input, etc.)
│   │   └── layout/               # Sidebar, Header
│   ├── features/
│   │   ├── media-preview/        # URLInput, MediaPreview
│   │   └── download-queue/       # DownloadQueue
│   ├── stores/                   # Zustand stores (mediaStore, queueStore, settingsStore)
│   ├── types/                    # TypeScript types (MediaInfo, MediaFormat, etc.)
│   ├── lib/                      # Utilities (cn, formatters)
│   └── styles/                   # globals.css (Tailwind v4)
├── src-tauri/                    # Rust Backend
│   ├── src/
│   │   ├── commands/             # Tauri commands (mod.rs)
│   │   ├── extractor/            # yt-dlp wrapper (mod.rs)
│   │   ├── events/               # Tauri event types
│   │   ├── services/
│   │   │   ├── media_extract.rs  # (stub)
│   │   │   └── converter.rs      # FFmpeg wrapper (stub)
│   │   ├── types/                # Shared Rust↔TS types
│   │   ├── storage/              # SQLite/SQLx (planned)
│   │   ├── queue/                # Download queue manager (planned)
│   │   ├── downloader/           # Download orchestration (planned)
│   │   ├── settings/             # App settings (planned)
│   │   ├── platform/             # Platform detection
│   │   └── error/                # Error handling
│   ├── migrations/               # SQLx migrations
│   ├── Cargo.toml
│   └── tauri.conf.json
├── bin/                          # Sidecar binaries (yt-dlp, ffmpeg, ffprobe)
├── public/                       # Static assets (Banner_MediaFlow.png, logo)
├── docs/
│   ├── ARCHITECTURE.md
│   └── ROADMAP.md
└── package.json
```

### Data Flow

1. User pastes URL in frontend
2. Frontend invokes Tauri command `extract_media_info`
3. Rust backend runs yt-dlp (`-J` JSON output) to extract metadata
4. `MediaInfo` returned to frontend
5. User selects format and starts download
6. Tauri command `start_download` invoked with format ID + output path
7. Rust spawns yt-dlp process, tracks progress via stderr parsing
8. Events emitted for progress updates (`download-progress`)
9. On completion: saved to history, native notification shown, `download-done` event

### Database Schema (Planned/Implemented)

**MediaItems**
- id, source_url, title, thumbnail, duration, source_name, created_at

**Downloads**
- id, media_id (FK), format, quality, status, progress, speed, output_path, error_message, created_at, completed_at

**Settings**
- id, download_directory, max_concurrent_downloads, default_format, theme, language

### Build & Run

```bash
# Requirements: Node.js 22 LTS + pnpm, Rust + Cargo, Tauri CLI
cd MediaFlow

# Development
pnpm install
pnpm tauri dev

# Production build
pnpm tauri build

# Output: src-tauri/target/release/bundle/
#   - mediaflow_x.x.x_x64-setup.exe (NSIS installer)
#   - mediaflow_x.x.x_x64_en-US.msi (MSI for enterprise)
```

> **Note**: yt-dlp and FFmpeg are bundled as sidecars — no separate installation needed.

### Windows SmartScreen

The installer is unsigned. Windows SmartScreen will show a warning. Click **"More info" → "Run anyway"**.

---

## 📦 Distribution

| Platform | Artifact | Notes |
|----------|----------|-------|
| **Windows Desktop** | `mediaflow_x.x.x_x64-setup.exe` | NSIS installer (recommended) |
| **Windows Desktop** | `mediaflow_x.x.x_x64_en-US.msi` | MSI for managed environments |
| **Android** | `app-release.apk` | ~17 MB, assinado via `keystore.properties` / env |

---

## 🗺 Roadmap

### Desktop (from `docs/ROADMAP.md`)

| Phase | Status | Items |
|-------|--------|-------|
| **1: Foundation** | ✅ Partial | Project setup, Tauri config, TypeScript strict, basic UI, sidebar, URL input |
| **2: Core Features** | 🚧 In Progress | yt-dlp integration, media extraction, download manager, real-time progress, queue, FFmpeg conversion, history, settings, themes |
| **3: Polish** | ⏳ Planned | Performance, error handling, notifications, file explorer integration, multi-platform testing |
| **4: Production** | ⏳ Planned | Code signing, app store packaging, auto-updates, documentation, release builds |

### Android

- [x] NewPipeExtractor integration (YouTube, SoundCloud, Bandcamp, MediaCCC, PeerTube)
- [x] Download engine com WorkManager, retomada e fila com limite
- [x] Telas: Home, Queue, History, Settings
- [x] Histórico abre o arquivo baixado no app do sistema
- [x] Settings (pasta, tema, downloads simultâneos, notificações)
- [ ] Pausar / retomar download
- [ ] Playlist support
- [ ] Subtitle download
- [ ] SponsorBlock integration
- [ ] Auto-update check
- [ ] Backup/restore settings
- [ ] Testes automatizados

---

## 📄 License

**MIT License** — see [LICENSE](LICENSE)

> This project uses third-party dependencies with their own licenses:
> - **Desktop**: [yt-dlp](https://github.com/yt-dlp/yt-dlp) (Unlicense), [FFmpeg](https://ffmpeg.org/) (LGPL/GPL)
> - **Android**: [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0), [OkHttp](https://square.github.io/okhttp/) (Apache-2.0), [Room](https://developer.android.com/training/data-storage/room) (Apache-2.0)

---

## 🙏 Acknowledgments

- **yt-dlp** — The gold standard for media extraction
- **NewPipeExtractor** — On-device extraction for Android
- **Tauri** — Secure, lightweight desktop framework
- **Jetpack Compose** — Modern Android UI toolkit
- **FFmpeg** — Multimedia processing
- **shadcn/ui** — Beautiful, accessible React components
- **Material3** — Android design system

---

## 🔗 Links

- **GitHub**: https://github.com/pedro-dev-stack/MediaFlow
- **Releases**: https://github.com/pedro-dev-stack/MediaFlow/releases
- **Issues**: https://github.com/pedro-dev-stack/MediaFlow/issues