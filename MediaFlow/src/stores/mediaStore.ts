import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type { AppSettings, DownloadJob, MediaFormat, MediaInfo } from '@/types';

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

  resetPreview: () => void;
  extractMedia: (url: string) => Promise<void>;
  startDownload: (media: MediaInfo, format: MediaFormat, filename: string) => Promise<void>;
  cancelDownload: (jobId: string) => Promise<void>;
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
  defaultFormat: 'bestaudio',
  theme: 'dark',
  language: 'en',
};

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

        startDownload: async (media, format, filename) => {
          initListeners();
          const id = crypto.randomUUID();
          const job: DownloadJob = {
            id, mediaInfo: media, format, outputPath: filename,
            status: 'downloading', progress: 0, createdAt: new Date().toISOString(),
          };
          set((state) => ({ downloadQueue: [job, ...state.downloadQueue] }));

          // Usa o retorno do invoke como fonte de verdade; evento download-done é redundante
          invoke<string>('start_download_handler', {
            jobId: id,
            url: media.webpageUrl,
            formatId: format.formatId,
            outputPath: filename,
            title: media.title,
            sourceName: media.sourceName,
            ext: format.ext,
            quality: format.quality,
          }).then((outputPath) => {
            updateJob(id, { status: 'completed', progress: 100, outputPath });
            useMediaStore.getState().loadHistory();
          }).catch((error) => {
            if (error !== 'Cancelled') {
              updateJob(id, { status: 'failed', error: String(error) });
            }
          });
        },

        cancelDownload: async (jobId) => {
          updateJob(jobId, { status: 'cancelled' });
          await invoke('cancel_download_handler', { jobId }).catch(() => {});
        },

        retryDownload: async (jobId) => {
          initListeners();
          const job = get().downloadQueue.find((j) => j.id === jobId);
          if (!job) return;
          updateJob(jobId, { status: 'downloading', progress: 0, error: undefined });
          invoke<string>('start_download_handler', {
            jobId,
            url: job.mediaInfo.webpageUrl,
            formatId: job.format.formatId,
            outputPath: job.outputPath,
            title: job.mediaInfo.title,
            sourceName: job.mediaInfo.sourceName,
            ext: job.format.ext,
            quality: job.format.quality,
          }).then((outputPath) => {
            updateJob(jobId, { status: 'completed', progress: 100, outputPath });
            useMediaStore.getState().loadHistory();
          }).catch((error) => {
            if (error !== 'Cancelled') {
              updateJob(jobId, { status: 'failed', error: String(error) });
            }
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
            set({ settings: fetched });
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
    { name: 'mediaflow-store', partialize: (s) => ({ settings: s.settings }) },
  ),
);
