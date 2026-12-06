# MediaFlow — Arquitetura

Aplicativo desktop Windows (Tauri 2) para extrair informações e baixar áudio/vídeo de links.
O trabalho pesado é do **yt-dlp** (sidecar) e do **FFmpeg** (mescla, conversão, metadados).

## Stack

| Camada | Tecnologia |
| --- | --- |
| Shell desktop | Tauri 2 (Rust) |
| Frontend | React 19 + TypeScript + Vite |
| Estado | Zustand (com `persist` em localStorage) |
| UI | Tailwind CSS 4 + componentes próprios (Radix) |
| Ícones | lucide-react |
| Download | yt-dlp (sidecar) + FFmpeg/FFprobe (sidecar) |

## Estrutura

```
src/
├── app/App.tsx                       # Shell, rotas por estado, Home/History/Settings
├── components/layout/Sidebar.tsx     # Navegação + ações rápidas
├── components/ui/                    # Button, Card, Input, Select, Badge, Progress, Toaster…
├── config/{navigation,social}.ts
├── features/
│   ├── media-preview/
│   │   ├── URLInput.tsx              # Entrada de link, validação, detecção de site
│   │   └── MediaPreview.tsx          # Miniatura, metadados, formatos, corte, download
│   └── download-queue/DownloadQueue.tsx
├── lib/utils.ts                      # normalizeUrl, detectSite, formatSize/Duration/Count
├── services/system.ts                # Wrappers dos comandos Tauri (open, pick, version)
├── stores/mediaStore.ts              # Estado global + eventos do backend
└── types/index.ts

src-tauri/
├── src/
│   ├── lib.rs                        # Builder, plugins, registro de comandos, estado
│   ├── commands/mod.rs               # Extração, download, fila, histórico, updater, shell
│   ├── extractor/mod.rs              # yt-dlp: perfis de auth, parse do JSON, erros amigáveis
│   ├── events/mod.rs                 # Payloads de progresso/conclusão/erro
│   └── types/mod.rs                  # MediaInfo, MediaFormat, AppSettings, HistoryEntry…
├── capabilities/default.json         # Permissões ACL (core, dialog, notification)
├── tauri.conf.json                   # CSP, bundle (msi + nsis), externalBin
└── bin/                              # yt-dlp.exe, ffmpeg.exe, ffprobe.exe (sidecars)
```

`bin/` na raiz é apenas um espelho local; o bundle usa `src-tauri/bin/` (caminho relativo do `externalBin`).

## Fluxo de extração

1. `URLInput` normaliza o link (trim + `https://`) e valida o protocolo.
2. `mediaStore.extractMedia` chama `extract_media_info_handler`; um contador interno descarta respostas antigas.
3. No Rust, `auth_profiles` gera uma cascata: cookies do navegador + impersonate → cookies do navegador → cookies.txt + impersonate → cookies.txt → só impersonate → sem nada.
4. Cada perfil roda `yt-dlp --ignore-config --no-playlist --playlist-items 1 -J`. Só continua para o próximo perfil se o erro for de autenticação (`is_auth_error`).
5. `parse_media_info` monta `MediaInfo`: formatos, miniatura de maior resolução, descrição, data, views, likes, tags, capítulos, idiomas de legenda. Links de playlist recebem um erro explicativo.
6. `friendly_error` traduz o stderr em uma instrução acionável, mantendo a linha `ERROR:` como detalhe.

## Fluxo de download

1. `MediaPreview` escolhe tipo (**Audio / Video / Best**), formato e, opcionalmente, um trecho (`Cut a section`).
2. `start_download_handler` resolve o caminho absoluto, cria a pasta e registra um canal de controle (`DownloadControl`) antes de entrar na fila.
3. A fila é um `tokio::Semaphore` cujo tamanho vem de `maxConcurrentDownloads`; salvar settings recria o semáforo.
4. `download_args` monta a linha de comando: `-f` conforme o tipo (`bv*+ba/b` para Best, `id+bestaudio` quando o formato é video-only), `-c --part` para retomar, `--trim-filenames 120` para não estourar o MAX_PATH do Windows, `--progress-template` para progresso, `--print after_move:filepath` para o caminho final, além de proxy, limite de velocidade, metadados, thumbnail, legendas e capítulos.
5. `run_download_attempt` lê stdout/stderr em tasks separadas e usa `tokio::select!` contra o canal de controle: **Pause** e **Cancel** matam o processo, preservando o `.part`.
6. Sucesso → entrada no histórico, notificação nativa e eventos `download-done`/`download-progress`. Falha → `friendly_error` + evento `download-error`.

### Pausa e retomada

Pausar encerra o processo e mantém o `.part`. Retomar chama `start_download_handler` de novo com `-c`, e o yt-dlp continua do byte onde parou. A fila também sobrevive ao fechamento do app: no rehydrate, jobs não concluídos voltam como `paused`.

## Estado (mediaStore)

- `settings`, `downloadQueue` → persistidos em localStorage.
- `mediaInfo`, `history`, `update`, `ytDlpVersion` → vivem na sessão e são recarregados por comando.
- Listeners globais (`download-progress`, `download-done`, `download-error`) são registrados uma única vez.

## Comandos Tauri

`extract_media_info_handler`, `start_download_handler`, `cancel_download_handler`, `pause_download_handler`,
`load_settings_handler`, `save_settings_handler`, `load_history_handler`, `clear_history_handler`,
`pick_download_folder`, `pick_file`, `fetch_image`, `app_version`, `check_for_updates`,
`yt_dlp_version`, `update_yt_dlp`, `open_external`, `open_folder`, `open_path`.

## Segurança

- **CSP** restritiva em `tauri.conf.json` (`csp` + `devCsp`), com `dangerousDisableAssetCspModification: false`.
- **ACL** mínima em `capabilities/default.json`: `core:default`, `dialog:default`, `notification:default`.
- `open_external` só aceita `http`/`https`; `fetch_image` só busca `http(s)` e tem limite de 8 MB.
- Nenhuma credencial é embutida: cookies vêm do navegador do usuário ou de um `cookies.txt` que ele escolhe.

## Autenticação em sites fechados

Instagram e Facebook normalmente exigem sessão. A recomendação no app é: escolher o navegador logado em
**Settings → Login** e ligar **Impersonate a browser** (`--impersonate chrome`, que usa `curl_cffi`).

## Build

```bash
pnpm install
pnpm tauri dev      # desenvolvimento
pnpm tauri build    # gera MSI (WiX) e NSIS em src-tauri/target/release/bundle/
```

O `pnpm build` roda `tsc && vite build` antes do bundle; qualquer erro de tipo quebra a release.
