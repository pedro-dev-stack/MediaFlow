import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import {
  AlertCircle,
  History as HistoryIcon,
  Monitor,
  Moon,
  Sun,
  type LucideIcon,
} from 'lucide-react';
import { ThemeProvider, useTheme, type Theme } from '@/components/ui/theme-provider';
import { Toaster } from '@/components/ui/toaster';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Sidebar } from '@/components/layout/Sidebar';
import { URLInput } from '@/features/media-preview/URLInput';
import { MediaPreview } from '@/features/media-preview/MediaPreview';
import { DownloadQueue } from '@/features/download-queue/DownloadQueue';
import { navItems } from '@/config/navigation';
import { useMediaStore } from '@/stores/mediaStore';
import type { MediaInfo } from '@/types';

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

  const { mediaInfo, isExtracting, extractionError, extractMedia, downloadQueue, resetPreview, loadSettings, retryDownload, removeJob, clearFinished, cancelDownload, loadHistory } =
    useMediaStore();

  useEffect(() => { loadSettings(); loadHistory(); }, [loadSettings, loadHistory]);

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
      view = <DownloadQueue jobs={downloadQueue} onCancel={cancelDownload} onRetry={retryDownload} onRemove={removeJob} onClearFinished={clearFinished} />;
      break;
    case '/history':
      view = <HistoryView />;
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
        />
      );
  }

  return (
    <div className="flex h-screen w-full bg-background text-foreground">
      <Sidebar
        navigation={navItems}
        currentPath={currentPath}
        onNavigate={setCurrentPath}
        badges={{ '/downloads': activeDownloads }}
      />

      <main className="flex-1 overflow-y-auto">
        <div className="flex items-center justify-end gap-4 px-6 pt-3">
          <a
            href="https://github.com/pedro-dev-stack"
            target="_blank"
            rel="noopener noreferrer"
            className="text-xs text-muted-foreground hover:text-foreground transition-colors"
          >
            GitHub
          </a>
          <a
            href="https://www.instagram.com/pedro.stack?utm_source=ig_web_button_share_sheet&avpt=ZDNlZDc0MzIxNw=="
            target="_blank"
            rel="noopener noreferrer"
            className="text-xs text-muted-foreground hover:text-foreground transition-colors"
          >
            Created by Pedro.Stack
          </a>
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
}

function HomeView({
  url,
  onUrlChange,
  onExtract,
  isExtracting,
  extractionError,
  mediaInfo,
  onViewQueue,
}: HomeViewProps) {
  return (
    <div className="mx-auto max-w-3xl">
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
              <p className="break-words text-sm text-destructive/90">{extractionError}</p>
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

function HistoryView() {
  const { history, clearHistory } = useMediaStore();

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
                <li key={entry.id} className="flex items-center justify-between gap-4 py-3">
                  <div className="min-w-0">
                    <p className="truncate font-medium" title={entry.title}>{entry.title}</p>
                    <p className="text-sm text-muted-foreground">
                      {entry.sourceName} • {entry.quality} • {entry.ext.toUpperCase()}
                    </p>
                    <p className="truncate text-xs text-muted-foreground" title={entry.outputPath}>
                      {entry.outputPath}
                    </p>
                  </div>
                  <span className="shrink-0 text-xs text-muted-foreground">
                    {new Date(entry.completedAt).toLocaleDateString()}
                  </span>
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

function SettingsView() {
  const { theme, setTheme } = useTheme();
  const { settings, setDownloadDirectory, saveSettings } = useMediaStore();

  const handlePickFolder = async () => {
    const { invoke } = await import('@tauri-apps/api/core');
    const folder = await invoke<string | null>('pick_download_folder');
    if (folder) {
      setDownloadDirectory(folder);
      await saveSettings({ ...settings, downloadDirectory: folder });
    }
  };

  const handleSetTheme = (value: Theme) => {
    setTheme(value);
    const themeToSave = value === 'system' ? 'dark' : value;
    saveSettings({ ...settings, theme: themeToSave });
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
    </div>
  );
}
