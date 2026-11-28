# MediaFlow Desktop - Architecture

## Overview

MediaFlow Desktop is a cross-platform desktop application for managing, extracting, and downloading media content from supported URLs.

## Architecture

### Frontend (React + Tauri API)

- **Framework**: React 19 with TypeScript strict mode
- **Build Tool**: Vite 5.x
- **Styling**: Tailwind CSS 4 with shadcn/ui components
- **State Management**: Zustand
- **Form Validation**: Zod

### Backend (Rust + Tauri)

- **Core**: Tauri 2 with Rust 1.77+
- **Database**: SQLite via SQLx
- **Media Processing**: yt-dlp (via external binary)
- **Conversion**: FFmpeg (via external binary)

### Directory Structure

```
mediaflow/
├── src/                    # React frontend
│   ├── app/                 # Main App component
│   ├── components/          # UI components
│   ├── features/            # Feature modules
│   ├── hooks/               # Custom hooks
│   ├── services/            # API services
│   ├── stores/              # Zustand stores
│   ├── types/               # TypeScript types
│   ├── lib/                 # Utility functions
│   └── styles/              # Global styles
├── src-tauri/               # Rust backend
│   ├── src/
│   │   ├── commands/        # Tauri commands
│   │   ├── services/        # Rust services
│   │   ├── extractor/     # yt-dlp wrapper
│   │   ├── downloader/    # Download manager
│   │   ├── converter/     # FFmpeg wrapper
│   │   ├── queue/         # Download queue
│   │   ├── storage/       # SQLite database
│   │   ├── settings/      # App settings
│   │   ├── events/        # Tauri events
│   │   ├── platform/      # Platform detection
│   │   └── error/         # Error handling
│   ├── migrations/          # Database migrations
│   └── Cargo.toml
├── bin/                     # External binaries (yt-dlp, ffmpeg)
├── public/                  # Static assets
└── docs/                    # Documentation
```

## Data Flow

1. User pastes URL in frontend
2. Frontend invokes Tauri command `extract_media_info`
3. Rust backend runs yt-dlp to extract metadata
4. MediaInfo is returned to frontend
5. User selects format and starts download
6. Tauri command `start_download` is invoked
7. Rust spawns download process and tracks progress
8. Events are emitted for progress updates
9. Downloads are saved to configured directory

## Database Schema

### MediaItems
- id (INTEGER PRIMARY KEY)
- source_url (TEXT)
- title (TEXT)
- thumbnail (TEXT)
- duration (INTEGER)
- source_name (TEXT)
- created_at (TEXT)

### Downloads
- id (INTEGER PRIMARY KEY)
- media_id (INTEGER REFERENCES MediaItems)
- format (TEXT)
- quality (TEXT)
- status (TEXT)
- progress (REAL)
- speed (TEXT)
- output_path (TEXT)
- error_message (TEXT)
- created_at (TEXT)
- completed_at (TEXT)

### Settings
- id (INTEGER PRIMARY KEY)
- download_directory (TEXT)
- max_concurrent_downloads (INTEGER)
- default_format (TEXT)
- theme (TEXT)
- language (TEXT)
