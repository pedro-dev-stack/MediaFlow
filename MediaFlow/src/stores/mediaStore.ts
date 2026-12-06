import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type {
  AppSettings,
  DownloadJob,
  DownloadKind,
  MediaFormat,
  MediaInfo,
  UpdateInfo,
} from '@/types';

export interface DownloadRange {
  start: string;
  end: string;
}

export interface HistoryEntry {
  id: string;
  title: string;
  sourceName: string;
  url: string;
  formatId: string;
  ext: string;
  quality: string;
  outputPath: string;
  completedAt: string;
}

interface MediaState {
  mediaInfo: MediaInfo | null;
  isExtracting: boolean;
  extractionError: string | null;
  downloadQueue: DownloadJob[];
  history: HistoryEntry[];
  settings: AppSettings;
  update: UpdateInfo | null;
  isCheckingUpdate: boolean;
  updateError: string | null;
  ytDlpVersion: string | null;
  isUpdatingExtractor: boolean;
  extractorError: string | null;

  checkForUpdates: () => Promise<void>;
  dismissUpdate: () => void;
  loadExtractorVersion: () => Promise<void>;
  updateExtractor: () => Promise<void>;
  resetPreview: () => void;
  extractMedia: (url: string) => Promise<void>;
  startDownload: (
    media: MediaInfo,
    format: MediaFormat,
    filename: string,
    kind?: DownloadKind,
    trim?: DownloadRange,
  ) => Promise<void>;
  cancelDownload: (jobId: string) => Promise<void>;
  pauseDownload: (jobId: string) => Promise<void>;
  resumeDownload: (jobId: string) => Promise<void>;
  retryDownload: (jobId: string) => Promise<void>;
  removeJob: (jobId: string) => void;
  clearFinished: () => void;
  loadSettings: () => Promise<void>;
  saveSettings: (settings: AppSettings) => Promise<void>;
  setDownloadDirectory: (dir: string) => void;
  loadHistory: () => Promise<void>;
  clearHistory: () => Promise<void>;
}

const DEFAULT_SETTINGS: AppSettings = {
  downloadDirectory: '',
  maxConcurrentDownloads: 2,
  theme: 'dark',
  proxy: '',
  rateLimit: '',
  checkUpdates: true,
  cookiesBrowser: 'none',
  cookiesFile: '',
  impersonate: false,
  audioFormat: 'keep',
  embedMetadata: true,
  embedThumbnail: false,
  subtitles: false,
  subtitleLangs: 'pt,en',
  splitChapters: false,
};

const TERMINAL_STATUSES = new Set<DownloadJob['status']>(['completed', 'failed', 'cancelled']);

// Listeners globais (inicializados uma vez)
let listenersReady = false;

function initListeners() {
  if (listenersReady) return;
  listenersReady = true;

  listen<{ jobId: string; progress: number; speed?: string; eta?: string }>('download-progress', ({ payload }) => {
    useMediaStore.setState((state) => ({
      downloadQueue: state.downloadQueue.map((job) =>
        job.id === payload.jobId
          ? { ...job, progress: payload.progress, speed: payload.speed, status: 'downloading' }
          : job,
      ),
    }));
  });

  listen<{ jobId: string; outputPath: string }>('download-done', ({ payload }) => {
    useMediaStore.setState((state) => ({
      downloadQueue: state.downloadQueue.map((job) =>
        job.id === payload.jobId
          ? { ...job, status: 'completed', progress: 100, outputPath: payload.outputPath, completedAt: new Date().toISOString() }
          : job,
      ),
    }));
    // Recarrega histórico após conclusão
    useMediaStore.getState().loadHistory();
  });

  listen<{ jobId: string; error: string }>('download-error', ({ payload }) => {
    const isCancelled = payload.error === 'Cancelled';
    useMediaStore.setState((state) => ({
      downloadQueue: state.downloadQueue.map((job) =>
        job.id === payload.jobId
          ? { ...job, status: isCancelled ? 'cancelled' : 'failed', error: isCancelled ? undefined : payload.error }
          : job,
      ),
    }));
  });
}

export const useMediaStore = create<MediaState>()(
  persist(
    (set, get) => {
      let request = 0;

      const updateJob = (id: string, changes: Partial<DownloadJob>) =>
        set((state) => ({
          downloadQueue: state.downloadQueue.map((job) =>
            job.id === id ? { ...job, ...changes } : job,
          ),
        }));

      return {
        mediaInfo: null,
        isExtracting: false,
        extractionError: null,
        downloadQueue: [],
        history: [],
        settings: DEFAULT_SETTINGS,
        update: null,
        isCheckingUpdate: false,
        updateError: null,
        ytDlpVersion: null,
        isUpdatingExtractor: false,
        extractorError: null,

        checkForUpdates: async () => {
          set({ isCheckingUpdate: true, updateError: null });
          try {
            const info = await invoke<UpdateInfo>('check_for_updates');
            set({ update: info, isCheckingUpdate: false });
          } catch (error) {
            set({
              isCheckingUpdate: false,
              updateError: error instanceof Error ? error.message : String(error),
            });
          }
        },

        dismissUpdate: () => set({ update: null }),

        loadExtractorVersion: async () => {
          try {
            const version = await invoke<string>('yt_dlp_version');
            set({ ytDlpVersion: version, extractorError: null });
          } catch (error) {
            set({
              ytDlpVersion: null,
              extractorError: error instanceof Error ? error.message : String(error),
            });
          }
        },

        updateExtractor: async () => {
          set({ isUpdatingExtractor: true, extractorError: null });
          try {
            const version = await invoke<string>('update_yt_dlp');
            set({ ytDlpVersion: version, isUpdatingExtractor: false });
          } catch (error) {
            set({
              isUpdatingExtractor: false,
              extractorError: error instanceof Error ? error.message : String(error),
            });
          }
        },

        resetPreview: () => {
          ++request;
          set({ mediaInfo: null, extractionError: null, isExtracting: false });
        },

        extractMedia: async (url) => {
          const current = ++request;
          set({ mediaInfo: null, extractionError: null, isExtracting: true });
          try {
            const media = await invoke<MediaInfo>('extract_media_info_handler', { url });
            if (current === request)
              set({ mediaInfo: { ...media, webpageUrl: media.webpageUrl || url }, isExtracting: false });
          } catch (error) {
            if (current === request)
              set({ extractionError: error instanceof Error ? error.message : String(error), isExtracting: false });
          }
        },

        startDownload: async (media, format, filename, kind = 'video', trim) => {
          initListeners();
          const id = crypto.randomUUID();
          const job: DownloadJob = {
            id,
            mediaInfo: media,
            format,
            kind,
            outputPath: filename,
            trimStart: trim?.start,
            trimEnd: trim?.end,
            status: 'queued',
            progress: 0,
            createdAt: new Date().toISOString(),
          };
          set((state) => ({ downloadQueue: [job, ...state.downloadQueue] }));

          // O retorno do invoke é a fonte de verdade do caminho final
          invoke<string>('start_download_handler', {
            jobId: id,
            url: media.webpageUrl,
            formatId: format.formatId,
            outputPath: filename,
            title: media.title,
            sourceName: media.sourceName,
            ext: format.ext,
            quality: format.quality,
            kind,
            videoOnly: format.acodec === 'none',
            trimStart: trim?.start ?? null,
            trimEnd: trim?.end ?? null,
          })
            .then((outputPath) => {
              updateJob(id, { status: 'completed', progress: 100, outputPath });
              useMediaStore.getState().loadHistory();
            })
            .catch((error) => {
              const message = String(error);
              if (message === 'Cancelled' || message === 'Paused') return;
              updateJob(id, { status: 'failed', error: message });
            });
        },

        cancelDownload: async (jobId) => {
          updateJob(jobId, { status: 'cancelled' });
          await invoke('cancel_download_handler', { jobId }).catch(() => {});
        },

        pauseDownload: async (jobId) => {
          updateJob(jobId, { status: 'paused' });
          await invoke('pause_download_handler', { jobId }).catch(() => {});
        },

        resumeDownload: async (jobId) => {
          await get().retryDownload(jobId);
        },

        retryDownload: async (jobId) => {
          initListeners();
          const job = get().downloadQueue.find((j) => j.id === jobId);
          if (!job) return;
          updateJob(jobId, { status: 'queued', progress: 0, error: undefined });
          invoke<string>('start_download_handler', {
            jobId,
            url: job.mediaInfo.webpageUrl,
            formatId: job.format.formatId,
            outputPath: job.outputPath,
            title: job.mediaInfo.title,
            sourceName: job.mediaInfo.sourceName,
            ext: job.format.ext,
            quality: job.format.quality,
            kind: job.kind ?? 'video',
            videoOnly: job.format.acodec === 'none',
            trimStart: job.trimStart ?? null,
            trimEnd: job.trimEnd ?? null,
          })
            .then((outputPath) => {
              updateJob(jobId, { status: 'completed', progress: 100, outputPath });
              useMediaStore.getState().loadHistory();
            })
            .catch((error) => {
              const message = String(error);
              if (message === 'Cancelled' || message === 'Paused') return;
              updateJob(jobId, { status: 'failed', error: message });
            });
        },

        removeJob: (jobId) =>
          set((state) => ({ downloadQueue: state.downloadQueue.filter((j) => j.id !== jobId) })),

        clearFinished: () =>
          set((state) => ({
            downloadQueue: state.downloadQueue.filter(
              (j) => !['completed', 'failed', 'cancelled'].includes(j.status),
            ),
          })),

        loadSettings: async () => {
          try {
            const fetched = await invoke<AppSettings>('load_settings_handler');
            // Mescla com os defaults: settings antigas não têm os campos novos
            set({ settings: { ...DEFAULT_SETTINGS, ...fetched } });
          } catch {
            // mantém defaults
          }
        },

        saveSettings: async (settings) => {
          try {
            await invoke('save_settings_handler', { settings });
            set({ settings });
          } catch {
            // silencioso
          }
        },

        setDownloadDirectory: (dir) =>
          set((state) => ({ settings: { ...state.settings, downloadDirectory: dir } })),

        loadHistory: async () => {
          try {
            const history = await invoke<HistoryEntry[]>('load_history_handler');
            set({ history });
          } catch {
            // silencioso
          }
        },

        clearHistory: async () => {
          await invoke('clear_history_handler').catch(() => {});
          set({ history: [] });
        },
      };
    },
    {
      name: 'mediaflow-store',
      partialize: (s) => ({ settings: s.settings, downloadQueue: s.downloadQueue }),
      // A fila sobrevive ao fechamento: o que estava rodando volta como "paused",
      // e Resume reaproveita o .part (yt-dlp -c).
      onRehydrateStorage: () => (state) => {
        if (!state) return;
        state.downloadQueue = state.downloadQueue.map((job) =>
          TERMINAL_STATUSES.has(job.status)
            ? job
            : {
                ...job,
                status: 'paused',
                progress: 0,
                speed: undefined,
                error: 'Stopped when the app closed. Press Resume to continue.',
              },
        );
      },
    },
  ),
);
