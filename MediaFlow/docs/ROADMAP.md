# MediaFlow — Roadmap

## Concluído

- Extração via yt-dlp com cascata de autenticação (navegador → cookies.txt → impersonate → anônimo)
- `--impersonate` e cookies do navegador para Instagram/Facebook
- Download de vídeo com áudio mesclado (video-only tratado) e de áudio (`keep`/`mp3`/`m4a`)
- Qualidade **Best available** sem precisar escolher formato
- Corte de trecho (`--download-sections`) direto no preview
- Retomada de download (`-c --part`), pausa e cancelamento
- Fila com limite de downloads simultâneos e persistência entre reinícios
- Progresso real (percentual, velocidade, ETA) via `--progress-template`
- Caminho final real vindo do yt-dlp (não mais o caminho teórico)
- Metadados: descrição, data, views, likes, tags, capítulos, legendas, miniatura em alta
- Embed de metadados/thumbnail/legendas e divisão por capítulos
- Proxy e limite de velocidade nas configurações
- Histórico com abrir arquivo, mostrar na pasta e baixar de novo
- Colar do clipboard, drag-and-drop de link, atalhos Ctrl+1..4
- Erros traduzidos para instruções acionáveis, com o stderr original como detalhe
- Notificações nativas e toast com "Open folder"
- Atualização do yt-dlp dentro do app (GitHub Releases)
- Aviso de nova versão do app via GitHub Releases API
- CSP restritiva + capabilities mínimas
- Nome de arquivo limitado a 120 caracteres (MAX_PATH no Windows)
- CI: typecheck + vitest no frontend, `cargo check`/`cargo test` no backend

## Próximos passos

- **Playlists**: hoje o app detecta e explica; falta escolher itens e enfileirar vários
- **Atualização automática instalada** (`tauri-plugin-updater`): exige par de chaves de assinatura e `latest.json` no release
- **Assinatura do instalador** (certificado de code signing para MSI/NSIS)
- **Testes de componente/E2E** (`@testing-library/react` e WebDriver já disponíveis, ainda sem uso)
- **Lint**: `eslint.config.js` está em formato flat inválido (usa `extends` e `globals` declarados depois do uso); precisa de `typescript-eslint`
- **Internacionalização**: interface só em inglês; o antigo campo `language` foi removido por não ter efeito

## Limitações conhecidas

- Um arquivo por link (sem fila de playlist e sem baixar perfil inteiro)
- O updater apenas avisa; a instalação é manual pelo release
- `src-tauri/bin/` guarda ~600 MB de sidecars: ficam fora do git (`.gitignore`), mas entram no bundle
- Testes Rust não rodam no ambiente de desenvolvimento atual (`STATUS_ENTRYPOINT_NOT_FOUND`); ficam a cargo do CI
