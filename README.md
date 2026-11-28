# MediaFlow Desktop

Uma aplicação desktop premium para gerenciamento, extração e download de mídias.

## Status do Projeto

✅ **Frontend:** Estrutura completa (React 19, TypeScript strict)
✅ **Backend:** Rust + Tauri 2 configurado
✅ **Extractor:** Implementado (yt-dlp integration)
✅ **Download Manager:** Estrutura criada
✅ **Documentação:** Arquitetura e roadmap

## Requisitos para Execução

### Mínimos (Funcionalidade Básica)
- **Node.js 18+** ou **Rust + Tauri CLI**
- **yt-dlp** (já baixado em `bin/yt-dlp.exe`)

### Completos (Conversão de Arquivos)
- **FFmpeg** (instalar em `bin/ffmpeg.exe` e `bin/ffprobe.exe`)

## Como Executar

### Desenvolvimento Frontend
```bash
pnpm install
pnpm dev
```

### Desenvolvimento Tauri (Desktop)
```bash
cd src-tauri
cargo tauri dev
```

### Build para Produção
```bash
# Frontend
pnpm typecheck
pnpm build

# Tauri Desktop
cargo tauri build
```

## Estrutura do Projeto

```
mediaflow/
├── src/              # Frontend React + TypeScript
│   ├── app/          # App component
│   ├── components/   # UI Components
│   ├── features/     # Feature modules
│   ├── stores/       # Zustand stores
│   ├── types/        # TypeScript types
│   └── lib/          # Utilities
├── src-tauri/        # Backend Rust
│   ├── src/          # Código Rust
│   └── Cargo.toml    # Config Rust
├── bin/              # Ferramentas externas
│   ├── yt-dlp.exe    # ✅ Baixado
│   └── ffmpeg.exe    # ⚠️ Instalar manualmente
├── docs/             # Documentação
└── README.md
```

## Instalação do FFmpeg

Para instalar o FFmpeg manualmente:

1. Baixe de: https://www.gyan.dev/ffmpeg/builds/
2. Extraia para: `bin/ffmpeg.exe` e `bin/ffprobe.exe`
3. Ou via Chocolatey (como administrador): `choco install ffmpeg -y`

## Problemas Conhecidos

- **Build Vite**: Pode ter problemas com Node.js 24 devido ao esbuild. Use Node.js 22 LTS se possível.
- **FFmpeg**: Necessário apenas para conversão de formatos. O download básico funciona com yt-dlp.

## License

MIT - Ver arquivo LICENSE
