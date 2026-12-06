import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import {
  AlertCircle,
  FileDown,
  FolderOpen,
  History as HistoryIcon,
  Monitor,
  Moon,
  RotateCcw,
  Sun,
  type LucideIcon,
} from 'lucide-react';
import { ThemeProvider, useTheme, type Theme } from '@/components/ui/theme-provider';
import { Toaster, toast } from '@/components/ui/toaster';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Sidebar } from '@/components/layout/Sidebar';
import { URLInput } from '@/features/media-preview/URLInput';
import { MediaPreview } from '@/features/media-preview/MediaPreview';
import { DownloadQueue } from '@/features/download-queue/DownloadQueue';
import { navItems } from '@/config/navigation';
import { socialLinks } from '@/config/social';
import { useMediaStore } from '@/stores/mediaStore';
import { cn, normalizeUrl } from '@/lib/utils';
import {
  getAppVersion,
  openExternal,
  openFolder,
  openPath,
  pickFile,
} from '@/services/system';
import type { AppSettings, AudioFormat, CookiesBrowser, MediaInfo } from '@/types';

const FINISHED_STATUSES = ['completed', 'failed', 'cancelled'];

/* ------------------------------------------------------------------ */
/* App                                                                 */
/* ------------------------------------------------------------------ */

export function App() {
  return (
    <ThemeProvider>
      <AppShell />
      <Toaster />
    </ThemeProvider>
  );
}

function AppShell() {
  const [currentPath, setCurrentPath] = useState('/');
  const [url, setUrl] = useState('');

  const {
    mediaInfo,
    isExtracting,
    extractionError,
    extractMedia,
    downloadQueue,
    resetPreview,
    loadSettings,
    retryDownload,
    removeJob,
    clearFinished,
    cancelDownload,
    pauseDownload,
    resumeDownload,
    loadHistory,
    settings,
    update,
    checkForUpdates,
  } = useMediaStore();

  useEffect(() => { loadSettings(); loadHistory(); }, [loadSettings, loadHistory]);

  // Checa o GitHub Releases ao abrir (uma vez por sessão)
  useEffect(() => {
    if (!settings.checkUpdates) return;
    let cancelled = false;
    void checkForUpdates().then(() => {
      const info = useMediaStore.getState().update;
      if (cancelled || !info?.updateAvailable) return;
      toast({
        variant: 'success',
        title: `Update available — v${info.latestVersion}`,
        description: info.releaseName ?? 'A new version was published on GitHub.',
        action: info.releaseUrl ? (
          <Button size="sm" variant="outline" onClick={() => void openExternal(info.releaseUrl)}>
            Release notes
          </Button>
        ) : undefined,
      });
    });
    return () => { cancelled = true; };
  }, [settings.checkUpdates, checkForUpdates]);

  // Toast ao concluir, com atalho para abrir a pasta do arquivo
  useEffect(() => {
    let unlisten: (() => void) | undefined;
    let disposed = false;

    void listen<{ jobId: string; outputPath: string }>('download-done', ({ payload }) => {
      const dir = payload.outputPath.replace(/[\\/][^\\/]+$/, '');
      toast({
        variant: 'success',
        title: 'Download completed',
        description: payload.outputPath.split(/[\\/]/).pop() ?? '',
        action: (
          <Button size="sm" variant="outline" onClick={() => void openFolder(dir)}>
            Open folder
          </Button>
        ),
      });
    })
      .then((fn) => {
        if (disposed) fn();
        else unlisten = fn;
      })
      .catch(() => {});

    return () => {
      disposed = true;
      unlisten?.();
    };
  }, []);

  const activeDownloads = useMemo(
    () => downloadQueue.filter((job) => !FINISHED_STATUSES.includes(job.status)).length,
    [downloadQueue],
  );

  const handleExtract = useCallback(
    async (value: string) => {
      const trimmed = value.trim();
      if (!trimmed) return;
      await extractMedia(trimmed);
    },
    [extractMedia],
  );

  const goToQueue = useCallback(() => setCurrentPath('/downloads'), []);

  const handleReuse = useCallback(
    async (value: string) => {
      setCurrentPath('/');
      setUrl(value);
      await extractMedia(value);
    },
    [extractMedia],
  );

  const handleQuickPaste = useCallback(async () => {
    try {
      const text = (await navigator.clipboard.readText()).trim();
      if (!text) {
        toast({ variant: 'destructive', title: 'Clipboard is empty', description: 'Copy a link first.' });
        return;
      }
      const normalized = normalizeUrl(text);
      if (!/^https?:\/\//i.test(normalized)) {
        toast({ variant: 'destructive', title: 'No link found', description: 'The clipboard does not contain a URL.' });
        return;
      }
      setCurrentPath('/');
      setUrl(normalized);
      await extractMedia(normalized);
    } catch {
      toast({
        variant: 'destructive',
        title: 'Clipboard unavailable',
        description: 'Paste with Ctrl+V in the URL field instead.',
      });
    }
  }, [extractMedia]);

  const handleOpenFolder = useCallback(async () => {
    try {
      await openFolder(useMediaStore.getState().settings.downloadDirectory);
    } catch (error) {
      toast({
        variant: 'destructive',
        title: 'Could not open the folder',
        description: error instanceof Error ? error.message : String(error),
      });
    }
  }, []);

  // Atalhos: Ctrl/⌘ + 1..N navegam entre as telas
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return;
      const target = navItems[Number(event.key) - 1];
      if (target) {
        event.preventDefault();
        setCurrentPath(target.href);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  let view: ReactNode;
  switch (currentPath) {
    case '/downloads':
      view = (
        <DownloadQueue
          jobs={downloadQueue}
          onCancel={cancelDownload}
          onPause={pauseDownload}
          onResume={resumeDownload}
          onRetry={retryDownload}
          onRemove={removeJob}
          onClearFinished={clearFinished}
        />
      );
      break;
    case '/history':
      view = <HistoryView onReuse={handleReuse} />;
      break;
    case '/settings':
      view = <SettingsView />;
      break;
    default:
      view = (
        <HomeView
          url={url}
          onUrlChange={(value) => { resetPreview(); setUrl(value); }}
          onExtract={handleExtract}
          isExtracting={isExtracting}
          extractionError={extractionError}
          mediaInfo={mediaInfo}
          onViewQueue={goToQueue}
          onDropUrl={handleExtract}
        />
      );
  }

  return (
    <div className="flex h-screen w-full bg-background text-foreground">
      <Sidebar
        navigation={navItems}
        currentPath={currentPath}
        onNavigate={setCurrentPath}
        badges={{ '/downloads': activeDownloads, '/settings': update?.updateAvailable ? 1 : 0 }}
        onQuickPaste={handleQuickPaste}
        onOpenFolder={handleOpenFolder}
      />

      <main className="flex-1 overflow-y-auto">
        <div className="flex items-center justify-end gap-1 px-6 pt-3">
          {socialLinks.map(({ href, label, icon: Icon }) => (
            <a
              key={href}
              href={href}
              target="_blank"
              rel="noopener noreferrer"
              aria-label={label}
              title={label}
              className="flex h-8 w-8 items-center justify-center rounded-md text-muted-foreground transition-colors hover:bg-accent hover:text-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
            >
              <Icon className="h-4 w-4" aria-hidden />
            </a>
          ))}
        </div>
        <div key={currentPath} className="animate-fade-in p-6 md:p-8">
          {view}
        </div>
      </main>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Shared bits                                                         */
/* ------------------------------------------------------------------ */

function PageHeader({ title, description }: { title: string; description?: string }) {
  return (
    <header className="mb-6 space-y-1">
      <h1 className="text-3xl font-bold tracking-tight">{title}</h1>
      {description && <p className="text-muted-foreground">{description}</p>}
    </header>
  );
}

function EmptyState({
  icon: Icon,
  title,
  description,
}: {
  icon: LucideIcon;
  title: string;
  description: string;
}) {
  return (
    <div className="flex flex-col items-center gap-3 py-12 text-center">
      <div className="rounded-full bg-muted p-3 text-muted-foreground">
        <Icon className="h-6 w-6" aria-hidden />
      </div>
      <p className="font-medium">{title}</p>
      <p className="max-w-xs text-sm text-muted-foreground">{description}</p>
    </div>
  );
}

function CheckRow({
  label,
  description,
  checked,
  onChange,
  disabled = false,
}: {
  label: string;
  description?: string;
  checked: boolean;
  onChange: (checked: boolean) => void;
  disabled?: boolean;
}) {
  return (
    <label
      className={cn(
        'flex items-start justify-between gap-4 rounded-lg border p-3',
        disabled && 'opacity-60',
      )}
    >
      <span className="min-w-0">
        <span className="block text-sm">{label}</span>
        {description && (
          <span className="block text-xs text-muted-foreground">{description}</span>
        )}
      </span>
      <input
        type="checkbox"
        checked={checked}
        disabled={disabled}
        onChange={(event) => onChange(event.target.checked)}
        className="mt-1 h-4 w-4 shrink-0 accent-primary"
      />
    </label>
  );
}

/* ------------------------------------------------------------------ */
/* Home                                                                */
/* ------------------------------------------------------------------ */

interface HomeViewProps {
  url: string;
  onUrlChange: (url: string) => void;
  onExtract: (url: string) => void | Promise<void>;
  isExtracting: boolean;
  extractionError?: string | null;
  mediaInfo?: MediaInfo | null;
  onViewQueue: () => void;
  onDropUrl: (url: string) => void | Promise<void>;
}

function HomeView({
  url,
  onUrlChange,
  onExtract,
  isExtracting,
  extractionError,
  mediaInfo,
  onViewQueue,
  onDropUrl,
}: HomeViewProps) {
  const [isDragging, setIsDragging] = useState(false);

  const handleDrop = (event: React.DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    setIsDragging(false);
    const raw =
      event.dataTransfer.getData('text/uri-list') || event.dataTransfer.getData('text/plain');
    const dropped = raw
      .split(/\r?\n/)
      .map((line) => line.trim())
      .find((line) => line && !line.startsWith('#'));

    if (!dropped) {
      toast({
        variant: 'destructive',
        title: 'Nothing to download',
        description: 'Drop a link (not a file) into this window.',
      });
      return;
    }

    const normalized = normalizeUrl(dropped);
    onUrlChange(normalized);
    void onDropUrl(normalized);
  };

  return (
    <div
      className={cn(
        'mx-auto max-w-3xl rounded-xl transition-shadow',
        isDragging && 'ring-2 ring-primary ring-offset-4 ring-offset-background',
      )}
      onDragOver={(event) => {
        event.preventDefault();
        setIsDragging(true);
      }}
      onDragLeave={() => setIsDragging(false)}
      onDrop={handleDrop}
    >
      <PageHeader
        title="MediaFlow Desktop"
        description="Paste a link to preview and download audio or video."
      />

      <div className="space-y-6">
        <URLInput
          url={url}
          onUrlChange={onUrlChange}
          onExtract={onExtract}
          disabled={isExtracting}
          isLoading={isExtracting}
        />

        {extractionError && !isExtracting && (
          <div
            role="alert"
            className="flex items-start gap-3 rounded-lg border border-destructive/50 bg-destructive/10 p-4"
          >
            <AlertCircle aria-hidden className="mt-0.5 h-5 w-5 shrink-0 text-destructive" />
            <div className="min-w-0 flex-1">
              <p className="font-medium text-destructive">Extraction failed</p>
              <p className="whitespace-pre-line break-words text-sm text-destructive/90">
                {extractionError}
              </p>
            </div>
            <Button size="sm" variant="outline" onClick={() => onExtract(url)}>
              Try again
            </Button>
          </div>
        )}

        {isExtracting && <ExtractionSkeleton />}

        {mediaInfo && !isExtracting && (
          // key → reseta a seleção de formato quando uma nova mídia é extraída
          <MediaPreview key={mediaInfo.id} media={mediaInfo} onViewQueue={onViewQueue} />
        )}

        {!mediaInfo && !isExtracting && !extractionError && (
          <p className="text-center text-xs text-muted-foreground">
            Tip: you can also drag a link from your browser straight into this window.
          </p>
        )}
      </div>
    </div>
  );
}

function ExtractionSkeleton() {
  return (
    <div role="status" aria-live="polite" className="overflow-hidden rounded-lg border bg-card">
      <span className="sr-only">Extracting media information...</span>
      <div className="aspect-video w-full animate-pulse bg-muted" />
      <div className="space-y-3 p-6">
        <div className="h-6 w-3/4 animate-pulse rounded bg-muted" />
        <div className="h-4 w-1/3 animate-pulse rounded bg-muted" />
        <div className="grid grid-cols-4 gap-4 pt-4">
          {Array.from({ length: 4 }).map((_, i) => (
            <div key={i} className="h-10 animate-pulse rounded bg-muted" />
          ))}
        </div>
        <div className="h-10 animate-pulse rounded bg-muted" />
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* History                                                             */
/* ------------------------------------------------------------------ */

function HistoryView({ onReuse }: { onReuse: (url: string) => void }) {
  const { history, clearHistory } = useMediaStore();

  const handleOpenFile = async (path: string) => {
    try {
      await openPath(path);
    } catch (error) {
      toast({
        variant: 'destructive',
        title: 'Could not open the file',
        description: error instanceof Error ? error.message : String(error),
      });
    }
  };

  const handleShowFolder = async (path: string) => {
    const dir = path.replace(/[\\/][^\\/]+$/, '');
    try {
      await openFolder(dir);
    } catch (error) {
      toast({
        variant: 'destructive',
        title: 'Could not open the folder',
        description: error instanceof Error ? error.message : String(error),
      });
    }
  };

  return (
    <div className="mx-auto max-w-4xl">
      <div className="mb-6 flex items-center justify-between">
        <PageHeader title="History" description="Everything you've downloaded, in one place." />
        {history.length > 0 && (
          <Button variant="outline" size="sm" onClick={clearHistory}>
            Clear all
          </Button>
        )}
      </div>

      {history.length === 0 ? (
        <Card>
          <CardContent className="pt-6">
            <EmptyState
              icon={HistoryIcon}
              title="Nothing here yet"
              description="Completed downloads will appear here."
            />
          </CardContent>
        </Card>
      ) : (
        <Card>
          <CardContent className="pt-4">
            <ul className="divide-y">
              {history.map((entry) => (
                <li key={entry.id} className="flex items-start justify-between gap-4 py-3">
                  <div className="min-w-0">
                    <p className="truncate font-medium" title={entry.title}>{entry.title}</p>
                    <p className="text-sm text-muted-foreground">
                      {entry.sourceName} • {entry.quality} • {entry.ext.toUpperCase()}
                    </p>
                    <p className="truncate text-xs text-muted-foreground" title={entry.outputPath}>
                      {entry.outputPath}
                    </p>
                  </div>

                  <div className="flex shrink-0 items-center gap-1">
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      onClick={() => void handleOpenFile(entry.outputPath)}
                      aria-label={`Open ${entry.title}`}
                      title="Open file"
                    >
                      <FileDown className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      onClick={() => void handleShowFolder(entry.outputPath)}
                      aria-label={`Show ${entry.title} in folder`}
                      title="Show in folder"
                    >
                      <FolderOpen className="h-4 w-4" />
                    </Button>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      onClick={() => onReuse(entry.url)}
                      aria-label={`Download ${entry.title} again`}
                      title="Download again"
                    >
                      <RotateCcw className="h-4 w-4" />
                    </Button>
                    <span className="ml-2 text-xs text-muted-foreground">
                      {new Date(entry.completedAt).toLocaleDateString()}
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          </CardContent>
        </Card>
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Settings                                                            */
/* ------------------------------------------------------------------ */

const THEME_OPTIONS: { value: Theme; label: string; icon: LucideIcon }[] = [
  { value: 'light', label: 'Light', icon: Sun },
  { value: 'dark', label: 'Dark', icon: Moon },
  { value: 'system', label: 'System', icon: Monitor },
];

const COOKIE_BROWSERS: { value: CookiesBrowser; label: string }[] = [
  { value: 'none', label: 'No cookies' },
  { value: 'chrome', label: 'Google Chrome' },
  { value: 'edge', label: 'Microsoft Edge' },
  { value: 'firefox', label: 'Mozilla Firefox' },
  { value: 'brave', label: 'Brave' },
  { value: 'opera', label: 'Opera' },
  { value: 'vivaldi', label: 'Vivaldi' },
];

const AUDIO_FORMATS: { value: AudioFormat; label: string }[] = [
  { value: 'keep', label: 'Keep original' },
  { value: 'mp3', label: 'MP3 (converted)' },
  { value: 'm4a', label: 'M4A (converted)' },
];

function SettingsView() {
  const { theme, setTheme } = useTheme();
  const {
    settings,
    setDownloadDirectory,
    saveSettings,
    update,
    updateError,
    isCheckingUpdate,
    checkForUpdates,
    ytDlpVersion,
    isUpdatingExtractor,
    extractorError,
    loadExtractorVersion,
    updateExtractor,
  } = useMediaStore();

  const [appVersion, setAppVersion] = useState<string | null>(null);

  useEffect(() => {
    getAppVersion().then(setAppVersion).catch(() => setAppVersion(null));
    void loadExtractorVersion();
  }, [loadExtractorVersion]);

  const patch = (changes: Partial<AppSettings>) => void saveSettings({ ...settings, ...changes });

  const handlePickFolder = async () => {
    const folder = await invoke<string | null>('pick_download_folder');
    if (folder) {
      setDownloadDirectory(folder);
      await saveSettings({ ...settings, downloadDirectory: folder });
    }
  };

  const handlePickCookiesFile = async () => {
    try {
      const file = await pickFile();
      if (file) patch({ cookiesFile: file });
    } catch (error) {
      toast({
        variant: 'destructive',
        title: 'Could not read the file',
        description: error instanceof Error ? error.message : String(error),
      });
    }
  };

  const handleSetTheme = (value: Theme) => {
    setTheme(value);
    const themeToSave = value === 'system' ? 'dark' : value;
    void saveSettings({ ...settings, theme: themeToSave });
  };

  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <PageHeader title="Settings" description="Customize how MediaFlow looks and behaves." />

      <Card>
        <CardHeader>
          <CardTitle>Download Folder</CardTitle>
          <CardDescription>Where downloaded files will be saved.</CardDescription>
        </CardHeader>
        <CardContent>
          <div className="flex items-center gap-2">
            <code className="flex-1 truncate rounded bg-muted px-3 py-2 text-sm">
              {settings.downloadDirectory || 'Default Downloads folder'}
            </code>
            <Button variant="outline" onClick={handlePickFolder}>Browse...</Button>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Downloads</CardTitle>
          <CardDescription>How many files download at once and how audio is saved.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Simultaneous downloads</span>
              <span className="block text-xs text-muted-foreground">
                Extra downloads wait in the queue.
              </span>
            </span>
            <Input
              type="number"
              min={1}
              max={10}
              value={settings.maxConcurrentDownloads}
              onChange={(event) => {
                const value = Number(event.target.value);
                if (Number.isFinite(value)) {
                  patch({ maxConcurrentDownloads: Math.min(10, Math.max(1, value)) });
                }
              }}
              className="w-20 text-center"
              aria-label="Simultaneous downloads"
            />
          </div>

          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Audio format</span>
              <span className="block text-xs text-muted-foreground">
                Applied when you download an audio-only format.
              </span>
            </span>
            <Select
              value={settings.audioFormat}
              onValueChange={(value) => patch({ audioFormat: value as AudioFormat })}
            >
              <SelectTrigger className="w-44" aria-label="Audio format">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {AUDIO_FORMATS.map(({ value, label }) => (
                  <SelectItem key={value} value={value}>{label}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Login & cookies</CardTitle>
          <CardDescription>
            Instagram, Facebook and private content need a signed-in session. MediaFlow reads the
            cookies from the browser where you are logged in.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Browser cookies</span>
              <span className="block text-xs text-muted-foreground">
                Uses --cookies-from-browser with this browser.
              </span>
            </span>
            <Select
              value={settings.cookiesBrowser}
              onValueChange={(value) => patch({ cookiesBrowser: value as CookiesBrowser })}
            >
              <SelectTrigger className="w-44" aria-label="Cookies browser">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {COOKIE_BROWSERS.map(({ value, label }) => (
                  <SelectItem key={value} value={value}>{label}</SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          <div className="space-y-2 rounded-lg border p-3">
            <div className="flex items-center justify-between gap-3">
              <span className="min-w-0">
                <span className="block text-sm">cookies.txt</span>
                <span className="block text-xs text-muted-foreground">
                  Optional Netscape cookie export, used as a second fallback.
                </span>
              </span>
              <div className="flex shrink-0 gap-1">
                <Button variant="outline" size="sm" onClick={handlePickCookiesFile}>
                  Browse...
                </Button>
                {settings.cookiesFile && (
                  <Button variant="ghost" size="sm" onClick={() => patch({ cookiesFile: '' })}>
                    Clear
                  </Button>
                )}
              </div>
            </div>
            <code className="block truncate rounded bg-muted px-3 py-2 text-xs text-muted-foreground">
              {settings.cookiesFile || 'No cookies file selected'}
            </code>
          </div>

          <CheckRow
            label="Impersonate a browser"
            description="Adds --impersonate chrome. Fixes “Instagram sent an empty media response”."
            checked={settings.impersonate}
            onChange={(value) => patch({ impersonate: value })}
          />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Post-processing</CardTitle>
          <CardDescription>Extras written into the downloaded file by FFmpeg.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <CheckRow
            label="Embed metadata"
            description="Title, upload date, description and chapters inside the file."
            checked={settings.embedMetadata}
            onChange={(value) => patch({ embedMetadata: value })}
          />
          <CheckRow
            label="Embed thumbnail"
            description="Cover art in the file (needs FFmpeg)."
            checked={settings.embedThumbnail}
            onChange={(value) => patch({ embedThumbnail: value })}
          />
          <CheckRow
            label="Download subtitles"
            description="Writes and embeds subtitles in the downloaded file."
            checked={settings.subtitles}
            onChange={(value) => patch({ subtitles: value })}
          />
          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Subtitle languages</span>
              <span className="block text-xs text-muted-foreground">Comma separated, e.g. pt,en</span>
            </span>
            <Input
              value={settings.subtitleLangs}
              disabled={!settings.subtitles}
              onChange={(event) => patch({ subtitleLangs: event.target.value })}
              className="w-32"
              aria-label="Subtitle languages"
            />
          </div>
          <CheckRow
            label="Split by chapters"
            description="Creates one file per chapter when the video has chapters."
            checked={settings.splitChapters}
            onChange={(value) => patch({ splitChapters: value })}
          />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Appearance</CardTitle>
          <CardDescription>Choose a theme or follow your operating system.</CardDescription>
        </CardHeader>
        <CardContent>
          <div role="group" aria-label="Theme" className="grid grid-cols-3 gap-2">
            {THEME_OPTIONS.map(({ value, label, icon: Icon }) => (
              <Button
                key={value}
                variant={theme === value ? 'default' : 'outline'}
                aria-pressed={theme === value}
                onClick={() => handleSetTheme(value)}
              >
                <Icon className="h-4 w-4" />
                {label}
              </Button>
            ))}
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Extractor</CardTitle>
          <CardDescription>
            yt-dlp is what actually reads the sites. Updating it fixes links that stopped working.
            Network options apply to every extraction and download.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          <div className="flex items-center justify-between gap-4">
            <div className="min-w-0">
              <p className="text-sm font-medium">yt-dlp version</p>
              <p className="text-sm text-muted-foreground">{ytDlpVersion ?? 'unknown'}</p>
            </div>
            <Button
              variant="outline"
              loading={isUpdatingExtractor}
              onClick={() => void updateExtractor()}
            >
              Update now
            </Button>
          </div>
          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Proxy</span>
              <span className="block text-xs text-muted-foreground">
                Optional. http://host:port or socks5://host:port
              </span>
            </span>
            <Input
              value={settings.proxy}
              onChange={(event) => patch({ proxy: event.target.value })}
              placeholder="System default"
              className="w-52"
              aria-label="Proxy"
            />
          </div>

          <div className="flex items-center justify-between gap-4 rounded-lg border p-3">
            <span className="min-w-0">
              <span className="block text-sm">Speed limit</span>
              <span className="block text-xs text-muted-foreground">
                Per download, e.g. 5M for 5 MB/s. Empty means unlimited.
              </span>
            </span>
            <Input
              value={settings.rateLimit}
              onChange={(event) => patch({ rateLimit: event.target.value })}
              placeholder="Unlimited"
              className="w-32"
              aria-label="Speed limit"
            />
          </div>

          {extractorError && (
            <p className="break-words text-sm text-destructive">{extractorError}</p>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Updates</CardTitle>
          <CardDescription>
            MediaFlow looks for new versions on the GitHub releases page.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <div className="flex items-center justify-between gap-4">
            <div className="min-w-0">
              <p className="text-sm font-medium">Current version</p>
              <p className="text-sm text-muted-foreground">{appVersion ? `v${appVersion}` : '—'}</p>
            </div>
            <Button variant="outline" loading={isCheckingUpdate} onClick={() => void checkForUpdates()}>
              Check now
            </Button>
          </div>

          {update?.updateAvailable ? (
            <div className="space-y-2 rounded-lg border border-primary/40 bg-primary/10 p-3">
              <p className="text-sm font-medium">v{update.latestVersion} is available</p>
              {update.releaseName && (
                <p className="break-words text-sm text-muted-foreground">{update.releaseName}</p>
              )}
              <Button size="sm" onClick={() => void openExternal(update.releaseUrl)}>
                Open release
              </Button>
            </div>
          ) : update ? (
            <p className="text-sm text-muted-foreground">You are on the latest version.</p>
          ) : updateError ? (
            <p className="break-words text-sm text-destructive">{updateError}</p>
          ) : (
            <p className="text-sm text-muted-foreground">Not checked yet.</p>
          )}

          <CheckRow
            label="Check for updates when the app starts"
            checked={settings.checkUpdates}
            onChange={(value) => patch({ checkUpdates: value })}
          />
        </CardContent>
      </Card>
    </div>
  );
}
