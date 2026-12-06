import { invoke } from '@tauri-apps/api/core';

/** Abre um link http(s) no navegador padrão do sistema. */
export function openExternal(url?: string | null): Promise<void> {
  if (!url) return Promise.resolve();
  return invoke('open_external', { url });
}

/** Abre (criando se necessário) a pasta de downloads no explorador do sistema. */
export function openFolder(path?: string | null): Promise<void> {
  const trimmed = path?.trim();
  return invoke('open_folder', { path: trimmed ? trimmed : null });
}

/** Abre um arquivo com o aplicativo padrão do sistema. */
export function openPath(path?: string | null): Promise<void> {
  const trimmed = path?.trim();
  if (!trimmed) return Promise.resolve();
  return invoke('open_path', { path: trimmed });
}

/** Seletor de arquivo (usado para importar cookies.txt). */
export function pickFile(): Promise<string | null> {
  return invoke<string | null>('pick_file');
}

/** Versão do app (vem do Cargo.toml). */
export function getAppVersion(): Promise<string> {
  return invoke<string>('app_version');
}
