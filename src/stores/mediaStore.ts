import { invoke } from '@tauri-apps/api/core';
import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import type { AppSettings, DownloadJob, MediaFormat, MediaInfo } from '@/types';

interface MediaState {
  mediaInfo: MediaInfo | null;
  isExtracting: boolean;
  extractionError: string | null;
  downloadQueue: DownloadJob[];
  settings: AppSettings;
  resetPreview: () => void;
  extractMedia: (url: string) => Promise<void>;
  startDownload: (media: MediaInfo, format: MediaFormat, filename: string) => Promise<string>;
  retryDownload: (jobId: string) => Promise<void>;
  removeJob: (jobId: string) => void;
  clearFinished: () => void;
  loadSettings: () => Promise<void>;
  setDownloadDirectory: (dir: string) => void;
}

const DEFAULT_SETTINGS: AppSettings = {
  downloadDirectory: '',
  maxConcurrentDownloads: 2,
  defaultFormat: 'bestaudio',
  theme: 'dark',
  language: 'en',
};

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

      const runDownload = async (job: DownloadJob): Promise<string> => {
        try {
          const outputPath = await invoke<string>('start_download_handler', {
            url: job.mediaInfo.webpageUrl,
            formatId: job.format.formatId,
            outputPath: job.outputPath,
          });
          updateJob(job.id, { status: 'completed', progress: 100, outputPath, completedAt: new Date().toISOString() });
          return outputPath;
        } catch (error) {
          updateJob(job.id, { status: 'failed', error: error instanceof Error ? error.message : String(error) });
          throw error;
        }
      };

      return {
        mediaInfo: null,
        isExtracting: false,
        extractionError: null,
        downloadQueue: [],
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
          const id = crypto.randomUUID();
          const job: DownloadJob = {
            id, mediaInfo: media, format, outputPath: filename,
            status: 'downloading', progress: 0, createdAt: new Date().toISOString(),
          };
          set((state) => ({ downloadQueue: [job, ...state.downloadQueue] }));
          return runDownload(job);
        },

        retryDownload: async (jobId) => {
          const job = get().downloadQueue.find((j) => j.id === jobId);
          if (!job) return;
          updateJob(jobId, { status: 'downloading', progress: 0, error: undefined });
          await runDownload(job);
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
            const current = get().settings;
            set({ settings: { ...fetched, downloadDirectory: current.downloadDirectory || fetched.downloadDirectory } });
          } catch {
            // mantém settings atuais
          }
        },

        setDownloadDirectory: (dir) =>
          set((state) => ({ settings: { ...state.settings, downloadDirectory: dir } })),
      };
    },
    { name: 'mediaflow-settings', partialize: (s) => ({ settings: s.settings }) },
  ),
);
