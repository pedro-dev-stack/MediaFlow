import { invoke } from '@tauri-apps/api/core';
import { useEffect, useMemo, useState } from 'react';
import { Download as DownloadIcon, Music, Video } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toaster';
import { useMediaStore } from '@/stores/mediaStore';
import { formatDuration, formatSize } from '@/lib/utils';
import type { MediaFormat, MediaInfo } from '@/types';

interface MediaPreviewProps {
  media: MediaInfo;
  /** Se informado, o toast de sucesso exibe um atalho "View queue". */
  onViewQueue?: () => void;
}

type DownloadType = 'audio' | 'video';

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
  const [thumbFailed, setThumbFailed] = useState(false);
  const [thumbSrc, setThumbSrc] = useState<string | null>(media.thumbnail ?? null);

  // Proxy thumbnail via backend para evitar Tracking Prevention do WebView2
  useEffect(() => {
    if (!media.thumbnail) return;
    invoke<string>('fetch_image', { url: media.thumbnail })
      .then(setThumbSrc)
      .catch(() => setThumbFailed(true));
  }, [media.thumbnail]);

  const availableFormats = formatsByType[downloadType];
  // Se nada foi escolhido (ou a escolha não existe nesse tipo), usa o melhor formato
  const selectedFormat =
    availableFormats.find((f) => f.formatId === selectedId) ?? availableFormats[0] ?? null;

  const handleDownload = async () => {
    if (!selectedFormat || isStarting) return;

    setIsStarting(true);
    try {
      const { settings } = useMediaStore.getState();
      const dir = settings.downloadDirectory?.trim() || '';
      const filename = `${sanitizeFilename(media.title)}.${selectedFormat.ext}`;
      const outputPath = dir ? `${dir}\\${filename}` : filename;

      // DIAGNÓSTICO TEMPORÁRIO — remove após resolver o bug
      const diag = await invoke<string>('diagnose_download', {
        url: media.webpageUrl,
        formatId: selectedFormat.formatId,
        outputPath,
      });
      console.warn('[MediaFlow Diag]', diag);

      await startDownload(media, selectedFormat, outputPath);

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

  const typeButtons: { type: DownloadType; label: string; icon: typeof Music }[] = [
    { type: 'audio', label: 'Audio', icon: Music },
    { type: 'video', label: 'Video', icon: Video },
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
        <dl className="grid grid-cols-2 gap-4 md:grid-cols-4">
          <Stat label="Duration" value={formatDuration(media.duration || 0)} />
          <Stat label="Formats" value={String(media.formats.length)} />
          <Stat label="Extracted" value={formatExtractDate(media.extractDate)} />
          <Stat
            label="Selected size"
            value={selectedFormat?.filesize ? formatSize(selectedFormat.filesize) : '—'}
          />
        </dl>

        <div className="space-y-3">
          <div role="group" aria-label="Download type" className="grid grid-cols-2 gap-2 rounded-lg bg-muted p-1">
            {typeButtons.map(({ type, label, icon: Icon }) => {
              const count = formatsByType[type].length;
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

          <Button
            onClick={handleDownload}
            disabled={!selectedFormat}
            loading={isStarting}
            size="lg"
            className="w-full"
          >
            {!isStarting && <DownloadIcon className="h-4 w-4" />}
            {isStarting ? 'Downloading...' : 'Download'}
          </Button>
        </div>
      </CardContent>
    </Card>
  );
}
