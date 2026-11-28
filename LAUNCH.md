# Guia de Lançamento - MediaFlow Desktop

## Passo 1: Preparar o ambiente

### Verifique o Node.js
```bash
node --version  # Deve mostrar 22.x.x (não 24)
```
Se estiver em 24, **instale Node.js 22 LTS** em: https://nodejs.org/

### Verifique o Rust
```bash
cargo --version
```

## Passo 2: Instalar o FFmpeg

### Opção A - Via Chocolatey (recomendado, como Admin):
```powershell
choco install ffmpeg -y
```

### Opção B - Download manual:
1. Acesse: https://www.gyan.dev/ffmpeg/builds/
2. Baixe: ffmpeg-git-full.7z
3. Extraia para: `C:\Users\Win10\Documents\Apps\MediaFlow\bin\ffmpeg.exe`
4. Baixe também: ffprobe.exe e coloque na mesma pasta

## Passo 3: Configurar ícones

Crie um ícone em: `icons/128x128.png`
- Tamanho: 128x128 pixels
- Formato: PNG
- Cores: Use a paleta #FF7849 (laranja) e #101114 (preto)

## Passo 4: Build

### Desenvolvimento:
```bash
pnpm install
npx tsc --noEmit  # ✅ Deve passar
pnpm dev
```

### Produção Desktop:
```bash
cd src-tauri
cargo build --release
```

### Instalador gerado:
O instalador será criado em: `src-tauri/target/release/`

## Passo 5: Teste

Execute o instalador gerado e teste:
1. Cole uma URL do YouTube
2. Clique "Extract"
3. Selecione formato
4. Clique "Download"

## Problemas Comuns

### "esbuild version 0.21.5 não suporta Node.js 24"
Solução: Use Node.js 22 LTS

### "ffmpeg not found"
Solução: Instalar FFmpeg conforme Passo 2

### "Cannot find module '@vitejs/plugin-react'"
Solução: `pnpm install` novamente

## Status Atual

✅ Frontend React - Compila OK
✅ TypeScript - Passa
✅ Backend Rust - Estrutura OK  
✅ yt-dlp - Funcional
❌ FFmpeg - Precisa instalar
❌ Build Vite - Node.js 22 necessário
❌ Ícones - Precisa criar
