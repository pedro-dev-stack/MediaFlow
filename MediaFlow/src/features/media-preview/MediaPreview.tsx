import { invoke } from '@tauri-apps/api/core';
import { useEffect, useMemo, useState } from 'react';
import { Download as DownloadIcon, Music, Scissors, Sparkles, Video } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toaster';
import { useMediaStore } from '@/stores/mediaStore';
import { cn, formatCount, formatDuration, formatSize } from '@/lib/utils';
import type { MediaFormat, MediaInfo } from '@/types';

interface MediaPreviewProps {
  media: MediaInfo;
  /** Se informado, o toast de sucesso exibe um atalho "View queue". */
  onViewQueue?: () => void;
}

type DownloadType = 'audio' | 'video' | 'best';

/** Formato sintético: não é um format_id real, o backend resolve com "bv*+ba/b". */
const BEST_FORMAT: MediaFormat = {
  formatId: 'best',
  quality: 'Best available',
  ext: 'mp4',
};

/** Aceita mm:ss, hh:mm:ss e segundos soltos. */
const TIME_RE = /^\d{1,3}(:\d{1,2}){0,2}(\.\d{1,3})?$/;

const AUDIO_EXTENSIONS = new Set(['mp3', 'm4a', 'aac', 'opus', 'ogg', 'oga', 'wav', 'flac', 'weba']);

/** Usa `vcodec` quando existir no formato; senão, infere pela extensão. */
function isAudioFormat(format: MediaFormat): boolean {
  const { vcodec } = format;
  if (vcodec) return vcodec === 'none';
  return AUDIO_EXTENSIONS.has(format.ext.toLowerCase());
}

function sanitizeFilename(name: string): string {
  const cleaned = name
    // eslint-disable-next-line no-control-regex
    .replace(/[<>:"/\\|?*%\u0000-\u001f]/g, '_')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/[. ]+$/, '') // sem ponto/espaço no final
    .slice(0, 120);
  // Nomes reservados do Windows
  const reserved = /^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])$/i;
  return reserved.test(cleaned) ? `_${cleaned}` : cleaned || 'media';
}

function formatExtractDate(value: unknown): string {
  const date = new Date(value as string | number | Date);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleDateString();
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="space-y-0.5">
      <dt className="text-xs uppercase tracking-wide text-muted-foreground">{label}</dt>
      <dd className="truncate text-sm font-medium">{value}</dd>
    </div>
  );
}

export function MediaPreview({ media, onViewQueue }: MediaPreviewProps) {
  const { startDownload } = useMediaStore();

  const formatsByType = useMemo(() => {
    const sorted = media.formats.filter((f) => !(f.vcodec === 'none' && f.acodec === 'none'))
      .sort((a, b) => (b.filesize ?? 0) - (a.filesize ?? 0));
    return {
      audio: sorted.filter(isAudioFormat),
      video: sorted.filter((f) => !isAudioFormat(f)),
    };
  }, [media.formats]);

  const [downloadType, setDownloadType] = useState<DownloadType>(() =>
    formatsByType.audio.length > 0 || formatsByType.video.length === 0 ? 'audio' : 'video',
  );
  const [selectedId, setSelectedId] = useState('');
  const [isStarting, setIsStarting] = useState(false);
  const [descExpanded, setDescExpanded] = useState(false);
  const [thumbFailed, setThumbFailed] = useState(false);
  // Prefere a miniatura de maior resolução disponível
  const thumbnailUrl = media.thumbnailHigh ?? media.thumbnail ?? null;
  const [thumbSrc, setThumbSrc] = useState<string | null>(thumbnailUrl);
  const [trimStart, setTrimStart] = useState('');
  const [trimEnd, setTrimEnd] = useState('');

  // Proxy thumbnail via backend para evitar Tracking Prevention do WebView2
  useEffect(() => {
    if (!thumbnailUrl) return;
    invoke<string>('fetch_image', { url: thumbnailUrl })
      .then(setThumbSrc)
      .catch(() => setThumbFailed(true));
  }, [thumbnailUrl]);

  const availableFormats = downloadType === 'best' ? [] : formatsByType[downloadType];
  // Se nada foi escolhido (ou a escolha não existe nesse tipo), usa o melhor formato
  const selectedFormat =
    downloadType === 'best'
      ? BEST_FORMAT
      : (availableFormats.find((f) => f.formatId === selectedId) ?? availableFormats[0] ?? null);

  const trimFilled = trimStart.trim() !== '' || trimEnd.trim() !== '';
  const trimValid = TIME_RE.test(trimStart.trim()) && TIME_RE.test(trimEnd.trim());
  const trim = trimFilled && trimValid ? { start: trimStart.trim(), end: trimEnd.trim() } : undefined;

  const handleDownload = async () => {
    if (!selectedFormat || isStarting) return;

    setIsStarting(true);
    try {
      const { settings } = useMediaStore.getState();
      const dir = settings.downloadDirectory?.trim() || '';
      const filename = `${sanitizeFilename(media.title)}.${selectedFormat.ext}`;
      const outputPath = dir ? `${dir}\\${filename}` : filename;

      await startDownload(media, selectedFormat, outputPath, downloadType, trim);

      toast({
        variant: 'success',
        title: 'Download started',
        description: 'Track progress in the Downloads queue.',
        action: onViewQueue ? (
          <Button size="sm" variant="outline" onClick={onViewQueue}>
            View queue
          </Button>
        ) : undefined,
      });
    } catch (error) {
      toast({
        variant: 'destructive',
        title: 'Download failed',
        description: error instanceof Error ? error.message : String(error),
      });
    } finally {
      setIsStarting(false);
    }
  };

  const description = media.description?.trim() ?? '';
  const hasLongDescription = description.length > 280 || description.split('\n').length > 4;

  const typeButtons: { type: DownloadType; label: string; icon: typeof Music }[] = [
    { type: 'audio', label: 'Audio', icon: Music },
    { type: 'video', label: 'Video', icon: Video },
    { type: 'best', label: 'Best', icon: Sparkles },
  ];

  return (
    <Card className="w-full overflow-hidden animate-fade-in">
      {thumbSrc && !thumbFailed && (
        <div className="relative aspect-video w-full bg-muted">
          <img
            src={thumbSrc}
            alt={media.title}
            className="h-full w-full object-cover"
            onError={() => setThumbFailed(true)}
          />
          {Boolean(media.duration) && (
            <Badge variant="secondary" className="absolute bottom-3 right-3 bg-black/70 text-white">
              {formatDuration(media.duration || 0)}
            </Badge>
          )}
        </div>
      )}

      <CardHeader>
        <CardTitle className="line-clamp-2 text-xl" title={media.title}>
          {media.title}
        </CardTitle>
        <p className="text-sm text-muted-foreground">
          {media.sourceName} • {media.formats.length} formats available
        </p>
      </CardHeader>

      <CardContent className="space-y-6">
        <dl className="grid grid-cols-2 gap-4 md:grid-cols-3">
          <Stat label="Duration" value={formatDuration(media.duration || 0)} />
          <Stat label="Published" value={media.uploadDate ? formatExtractDate(media.uploadDate) : '—'} />
          <Stat label="Views" value={media.viewCount != null ? formatCount(media.viewCount) : '—'} />
          <Stat label="Likes" value={media.likeCount != null ? formatCount(media.likeCount) : '—'} />
          <Stat label="Formats" value={String(media.formats.length)} />
          <Stat
            label="Selected size"
            value={selectedFormat?.filesize ? formatSize(selectedFormat.filesize) : '—'}
          />
        </dl>

        <div className="space-y-3">
          <div role="group" aria-label="Download type" className="grid grid-cols-3 gap-2 rounded-lg bg-muted p-1">
            {typeButtons.map(({ type, label, icon: Icon }) => {
              const count = type === 'best' ? 1 : formatsByType[type].length;
              const active = downloadType === type;
              return (
                <Button
                  key={type}
                  variant={active ? 'default' : 'ghost'}
                  aria-pressed={active}
                  disabled={count === 0}
                  onClick={() => setDownloadType(type)}
                >
                  <Icon className="h-4 w-4" />
                  {label}
                  <span className="text-xs opacity-70">({count})</span>
                </Button>
              );
            })}
          </div>

          {downloadType === 'best' ? (
            <p className="text-xs text-muted-foreground">
              Downloads the highest resolution video and audio and merges them into an MP4.
            </p>
          ) : (
            <Select
            value={selectedFormat?.formatId ?? ''}
            onValueChange={setSelectedId}
            disabled={availableFormats.length === 0}
          >
            <SelectTrigger aria-label="Format">
              <SelectValue
                placeholder={availableFormats.length ? 'Select format...' : `No ${downloadType} formats available`}
              />
            </SelectTrigger>
            <SelectContent>
              {availableFormats.map((format) => (
                <SelectItem
                  key={format.formatId}
                  value={format.formatId}
                  textValue={`${format.quality} ${format.ext}`}
                >
                  <div className="flex items-center justify-between gap-3">
                    <span className="flex items-center gap-2 truncate">
                      {format.quality}
                      {format.acodec === 'none' && <Badge variant="secondary">Video only</Badge>}
                    </span>
                    <span className="shrink-0 text-xs text-muted-foreground">
                      {format.ext} • {format.filesize ? formatSize(format.filesize) : 'Unknown size'}
                    </span>
                  </div>
                </SelectItem>
              ))}
            </SelectContent>
            </Select>
          )}

          <details className="rounded-lg border p-3">
            <summary className="flex cursor-pointer items-center gap-2 text-sm">
              <Scissors className="h-4 w-4 text-muted-foreground" aria-hidden />
              Cut a section (optional)
            </summary>
            <div className="mt-3 grid grid-cols-2 gap-2">
              <label className="space-y-1">
                <span className="block text-xs text-muted-foreground">From</span>
                <Input
                  value={trimStart}
                  onChange={(event) => setTrimStart(event.target.value)}
                  placeholder="00:10"
                  aria-label="Cut from"
                  aria-invalid={trimFilled && !trimValid}
                  inputMode="numeric"
                />
              </label>
              <label className="space-y-1">
                <span className="block text-xs text-muted-foreground">To</span>
                <Input
                  value={trimEnd}
                  onChange={(event) => setTrimEnd(event.target.value)}
                  placeholder="01:30"
                  aria-label="Cut to"
                  aria-invalid={trimFilled && !trimValid}
                  inputMode="numeric"
                />
              </label>
            </div>
            <p className={cn('mt-2 text-xs', trimFilled && !trimValid ? 'text-destructive' : 'text-muted-foreground')}>
              {trimFilled && !trimValid
                ? 'Use mm:ss or hh:mm:ss, and make sure “To” is after “From”.'
                : 'mm:ss or hh:mm:ss. Leave both empty to download the whole media.'}
            </p>
          </details>

          <Button
            onClick={handleDownload}
            disabled={!selectedFormat || (trimFilled && !trimValid)}
            loading={isStarting}
            size="lg"
            className="w-full"
          >
            {!isStarting && <DownloadIcon className="h-4 w-4" />}
            {isStarting ? 'Downloading...' : 'Download'}
          </Button>
        </div>

        {(description || (media.tags?.length ?? 0) > 0 || (media.chapters?.length ?? 0) > 0) && (
          <div className="space-y-4 border-t border-border pt-4">
            {description && (
              <div className="space-y-1.5">
                <div className="flex items-center justify-between gap-3">
                  <h3 className="text-sm font-semibold">Description</h3>
                  {hasLongDescription && (
                    <Button
                      variant="link"
                      size="sm"
                      className="h-auto p-0 text-xs"
                      aria-expanded={descExpanded}
                      onClick={() => setDescExpanded((value) => !value)}
                    >
                      {descExpanded ? 'Show less' : 'Show more'}
                    </Button>
                  )}
                </div>
                <p
                  className={cn(
                    'whitespace-pre-line break-words text-sm text-muted-foreground',
                    !descExpanded && 'line-clamp-4',
                  )}
                >
                  {description}
                </p>
              </div>
            )}

            {(media.tags?.length ?? 0) > 0 && (
              <div className="flex flex-wrap items-center gap-1.5">
                {media.tags!.slice(0, 12).map((tag) => (
                  <Badge key={tag} variant="outline">
                    #{tag}
                  </Badge>
                ))}
                {media.tags!.length > 12 && (
                  <Badge variant="secondary">+{media.tags!.length - 12}</Badge>
                )}
              </div>
            )}

            {(media.chapters?.length ?? 0) > 0 && (
              <div className="space-y-1.5">
                <h3 className="text-sm font-semibold">
                  Chapters <span className="text-muted-foreground">({media.chapters!.length})</span>
                </h3>
                <ul className="max-h-44 divide-y overflow-y-auto rounded-md border text-sm">
                  {media.chapters!.map((chapter, index) => (
                    <li
                      key={`${chapter.startTime}-${index}`}
                      className="flex items-center justify-between gap-3 px-3 py-1.5"
                    >
                      <span className="truncate" title={chapter.title}>
                        {chapter.title}
                      </span>
                      <span className="shrink-0 tabular-nums text-xs text-muted-foreground">
                        {formatDuration(chapter.startTime)}
                      </span>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </CardContent>
    </Card>
  );
}
