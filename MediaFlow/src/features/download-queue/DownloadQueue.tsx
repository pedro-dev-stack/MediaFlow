import { DownloadCloud, Pause, Play, RotateCcw, Trash2, X } from 'lucide-react';
import { Badge, type BadgeProps } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Progress } from '@/components/ui/progress';
import type { DownloadJob } from '@/types';

interface DownloadQueueProps {
  jobs?: DownloadJob[];
  onCancel?: (jobId: string) => void;
  onPause?: (jobId: string) => void;
  onResume?: (jobId: string) => void;
  onRetry?: (jobId: string) => void;
  onRemove?: (jobId: string) => void;
  onClearFinished?: () => void;
}

type BadgeVariant = NonNullable<BadgeProps['variant']>;

const STATUS_META: Record<string, { label: string; variant: BadgeVariant }> = {
  pending: { label: 'Queued', variant: 'secondary' },
  queued: { label: 'Queued', variant: 'secondary' },
  downloading: { label: 'Downloading', variant: 'info' },
  processing: { label: 'Processing', variant: 'info' },
  paused: { label: 'Paused', variant: 'warning' },
  completed: { label: 'Completed', variant: 'success' },
  failed: { label: 'Failed', variant: 'destructive' },
  cancelled: { label: 'Cancelled', variant: 'secondary' },
};

const TERMINAL_STATUSES = new Set(['completed', 'failed', 'cancelled']);
const RETRYABLE_STATUSES = new Set(['failed', 'cancelled']);

function getStatusMeta(status: string) {
  return STATUS_META[status] ?? { label: status, variant: 'outline' as BadgeVariant };
}

export function DownloadQueue({
  jobs = [],
  onCancel,
  onPause,
  onResume,
  onRetry,
  onRemove,
  onClearFinished,
}: DownloadQueueProps) {
  if (jobs.length === 0) {
    return (
      <Card className="mx-auto max-w-3xl">
        <CardHeader>
          <CardTitle>Download Queue</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="flex flex-col items-center gap-3 py-10 text-center">
            <div className="rounded-full bg-muted p-3 text-muted-foreground">
              <DownloadCloud className="h-6 w-6" aria-hidden />
            </div>
            <p className="font-medium">No downloads yet</p>
            <p className="max-w-xs text-sm text-muted-foreground">
              Paste a link on the Home screen and pick a format to start downloading.
            </p>
          </div>
        </CardContent>
      </Card>
    );
  }

  const activeCount = jobs.filter((job) => !TERMINAL_STATUSES.has(job.status)).length;
  const hasFinished = jobs.length > activeCount;

  return (
    <Card className="mx-auto max-w-3xl">
      <CardHeader className="flex-row items-center justify-between space-y-0">
        <div className="flex items-center gap-3">
          <CardTitle>Download Queue</CardTitle>
          <Badge variant="secondary">{jobs.length}</Badge>
          {activeCount > 0 && (
            <Badge variant="info" dot>
              {activeCount} active
            </Badge>
          )}
        </div>

        {onClearFinished && hasFinished && (
          <Button variant="ghost" size="sm" onClick={onClearFinished}>
            <Trash2 className="h-4 w-4" />
            Clear finished
          </Button>
        )}
      </CardHeader>

      <CardContent>
        <ul className="space-y-3">
          {jobs.map((job) => {
            const meta = getStatusMeta(job.status);
            const isTerminal = TERMINAL_STATUSES.has(job.status);
            const isCompleted = job.status === 'completed';
            const isFailed = job.status === 'failed';
            const isProcessing = job.status === 'processing' || job.status === 'downloading';
            const title = job.mediaInfo?.title || 'Unknown';
            const progress = Number.isFinite(job.progress) ? job.progress : 0;

            return (
              <li key={job.id} className="rounded-lg border bg-card p-4 transition-colors hover:bg-accent/30">
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <h3 className="truncate font-medium" title={title}>
                      {title}
                    </h3>
                    <p className="truncate text-sm text-muted-foreground">
                      {job.mediaInfo?.sourceName ?? 'Unknown source'} • {job.format?.quality || 'Unknown quality'}
                    </p>
                  </div>
                  <Badge variant={meta.variant}>{meta.label}</Badge>
                </div>

                <div className="mt-3 space-y-1.5">
                  <div className="flex items-center justify-between text-xs text-muted-foreground">
                    <span className="tabular-nums">
                      {isProcessing ? meta.label : `${Math.round(isCompleted ? 100 : progress)}%`}
                    </span>
                    {!isTerminal && job.speed && <span className="tabular-nums">{job.speed}</span>}
                  </div>
                  <Progress
                    value={isProcessing ? null : isCompleted ? 100 : progress}
                    aria-label={`Progress of ${title}`}
                    indicatorClassName={
                      isFailed ? 'bg-destructive' : isCompleted ? 'bg-success' : undefined
                    }
                  />
                </div>

                {job.error && <p className="mt-2 break-words text-sm text-destructive">{job.error}</p>}
                <div className="mt-3 flex flex-wrap justify-end gap-1">
                  {job.status === 'paused' && onResume && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => onResume(job.id)}
                      aria-label={`Resume download of ${title}`}
                    >
                      <Play className="h-4 w-4" />
                      Resume
                    </Button>
                  )}
                  {!isTerminal && job.status !== 'paused' && onPause && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => onPause(job.id)}
                      aria-label={`Pause download of ${title}`}
                    >
                      <Pause className="h-4 w-4" />
                      Pause
                    </Button>
                  )}
                  {!isTerminal && onCancel && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => onCancel(job.id)}
                      aria-label={`Cancel download of ${title}`}
                    >
                      <X className="h-4 w-4" />
                      Cancel
                    </Button>
                  )}
                  {RETRYABLE_STATUSES.has(job.status) && onRetry && (
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() => onRetry(job.id)}
                      aria-label={`Retry download of ${title}`}
                    >
                      <RotateCcw className="h-4 w-4" />
                      Retry
                    </Button>
                  )}
                  {isTerminal && onRemove && (
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      onClick={() => onRemove(job.id)}
                      aria-label={`Remove ${title} from list`}
                      title="Remove from list"
                    >
                      <Trash2 className="h-4 w-4" />
                    </Button>
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      </CardContent>
    </Card>
  );
}
