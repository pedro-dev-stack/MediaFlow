export interface MediaSource {
  name: string;
  id: string;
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

export interface DownloadJob {
  id: string;
  mediaInfo: MediaInfo;
  format: MediaFormat;
  outputPath: string;
  status: 'pending' | 'processing' | 'downloading' | 'converting' | 'completed' | 'failed' | 'cancelled';
  progress: number;
  speed?: string;
  error?: string;
  createdAt: string;
  completedAt?: string;
}

export interface AppSettings {
  downloadDirectory: string;
  maxConcurrentDownloads: number;
  defaultFormat: string;
  theme: 'dark' | 'light';
  language: string;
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
