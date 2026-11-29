# MediaFlow Desktop

Aplicação desktop para download e extração de mídias de diversas plataformas.

**Stack:** React 19 + TypeScript · Rust + Tauri 2 · yt-dlp · FFmpeg

---

## Download

Baixe o instalador mais recente na página de [Releases](../../releases):

| Arquivo | Descrição |
|---|---|
| `mediaflow_x.x.x_x64-setup.exe` | Instalador Windows (recomendado) |
| `mediaflow_x.x.x_x64_en-US.msi` | Instalador MSI (ambientes corporativos) |

> **Nota:** O Windows pode exibir um aviso do SmartScreen. Clique em **"Mais informações" → "Executar assim mesmo"** para continuar. O yt-dlp e FFmpeg já estão incluídos — não é necessário instalar nada separado.

---

## Sites Suportados

### ✅ Funcionando

| Plataforma | Vídeo | Áudio |
|---|---|---|
| YouTube | ✅ | ✅ |
| YouTube Music | ✅ | ✅ |
| TikTok | ✅ | ✅ |
| Twitch (VODs e clips) | ✅ | ✅ |
| Dailymotion | ✅ | ✅ |
| Twitter / X | ✅ | ✅ |
| Reddit | ✅ | ✅ |
| Vimeo | ✅ | ✅ |
| Facebook | ✅ | ✅ |
| SoundCloud | — | ✅ |
| Bandcamp | — | ✅ |

### ⚠️ Com Limitações

| Plataforma | Status | Motivo |
|---|---|---|
| Instagram | ❌ Indisponível | O Instagram bloqueia ativamente requisições externas e exige sessão autenticada via cookies do browser. Não há solução estável no momento. |

> O yt-dlp suporta mais de 1000 sites no total. Consulte a [lista completa](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md).

---

## Para Desenvolvedores

### Requisitos

- Node.js 22 LTS + pnpm
- Rust + Cargo
- Tauri CLI (`cargo install tauri-cli`)

### Executar em desenvolvimento

```bash
pnpm install
pnpm tauri dev
```

### Build para produção

```bash
pnpm tauri build
```

Os instaladores são gerados em `src-tauri/target/release/bundle/`.

### Estrutura do projeto

```
mediaflow/
├── src/                  # Frontend React + TypeScript
│   ├── app/              # App component
│   ├── components/       # UI components
│   ├── features/         # Módulos por funcionalidade
│   ├── stores/           # Zustand stores
│   ├── types/            # Tipos TypeScript
│   └── lib/              # Utilitários
├── src-tauri/            # Backend Rust
│   ├── src/
│   │   ├── commands/     # Comandos Tauri (download, settings)
│   │   ├── extractor/    # Integração yt-dlp
│   │   ├── events/       # Eventos de progresso
│   │   └── types/        # Tipos Rust
│   └── Cargo.toml
├── bin/                  # Binários externos (embutidos no instalador)
│   ├── yt-dlp.exe        # ✅
│   ├── ffmpeg.exe        # ✅
│   └── ffprobe.exe       # ✅
└── docs/                 # Arquitetura e roadmap
```

---

## License

MIT — ver arquivo [LICENSE](LICENSE)
