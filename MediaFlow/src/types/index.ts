export interface MediaSource {
  name: string;
  id: string;
}

export interface MediaChapter {
  title: string;
  startTime: number;
  endTime?: number | null;
}

export interface MediaInfo {
  webpageUrl: string;
  id: string;
  title: string;
  thumbnail?: string;
  duration?: number;
  sourceName: string;
  formats: MediaFormat[];
  extractDate: string;
  description?: string | null;
  /** Data de publicação em ISO (YYYY-MM-DD). */
  uploadDate?: string | null;
  viewCount?: number | null;
  likeCount?: number | null;
  tags?: string[];
  chapters?: MediaChapter[];
  /** Miniatura de maior resolução. */
  thumbnailHigh?: string | null;
  /** Idiomas de legenda disponíveis. */
  subtitles?: string[];
  isLive?: boolean;
}

export interface MediaFormat {
  vcodec?: string | null;
  acodec?: string | null;
  formatId: string;
  quality: string;
  size?: number;
  ext: string;
  filesize?: number;
  formatNote?: string;
}

export type DownloadKind = 'audio' | 'video' | 'best';

export interface DownloadJob {
  id: string;
  mediaInfo: MediaInfo;
  format: MediaFormat;
  kind?: DownloadKind;
  outputPath: string;
  /** Trecho a cortar (opcional), no formato mm:ss ou hh:mm:ss. */
  trimStart?: string;
  trimEnd?: string;
  status:
    | 'queued'
    | 'pending'
    | 'processing'
    | 'downloading'
    | 'converting'
    | 'paused'
    | 'completed'
    | 'failed'
    | 'cancelled';
  progress: number;
  speed?: string;
  error?: string;
  createdAt: string;
  completedAt?: string;
}

export type CookiesBrowser =
  | 'none'
  | 'chrome'
  | 'edge'
  | 'firefox'
  | 'brave'
  | 'opera'
  | 'vivaldi';

export type AudioFormat = 'keep' | 'mp3' | 'm4a';

export interface AppSettings {
  downloadDirectory: string;
  maxConcurrentDownloads: number;
  theme: 'dark' | 'light';
  /** Proxy opcional repassado ao yt-dlp. */
  proxy: string;
  /** Limite de velocidade (ex.: 5M). Vazio = sem limite. */
  rateLimit: string;
  /** Verifica novas versões no GitHub Releases ao abrir o app. */
  checkUpdates: boolean;
  /** Navegador de onde o yt-dlp lê os cookies da sessão. */
  cookiesBrowser: CookiesBrowser;
  /** Caminho de um cookies.txt (formato Netscape). */
  cookiesFile: string;
  /** Usa --impersonate (necessário em Instagram/Facebook). */
  impersonate: boolean;
  audioFormat: AudioFormat;
  embedMetadata: boolean;
  embedThumbnail: boolean;
  subtitles: boolean;
  subtitleLangs: string;
  splitChapters: boolean;
}

export interface UpdateInfo {
  currentVersion: string;
  latestVersion: string;
  updateAvailable: boolean;
  releaseName?: string | null;
  releaseUrl?: string | null;
  publishedAt?: string | null;
}

export interface ExtractorResponse {
  success: boolean;
  data?: MediaInfo;
  error?: string;
}

export interface DownloadStatus {
  jobId: string;
  status: DownloadJob['status'];
  progress: number;
  speed?: string;
  downloadedBytes?: number;
  totalBytes?: number;
  elapsedTime?: number;
  eta?: number;
}

export type { MediaInfo as MediaItem };
