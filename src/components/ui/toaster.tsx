import { useEffect, useState, useSyncExternalStore, type ReactNode } from 'react';
import { AlertCircle, CheckCircle2, X } from 'lucide-react';
import { cn } from '@/lib/utils';

/* ------------------------------------------------------------------ */
/* Types                                                               */
/* ------------------------------------------------------------------ */

export type ToastVariant = 'default' | 'success' | 'destructive';

export interface Toast {
  id: string;
  title?: string;
  description?: string;
  action?: ReactNode;
  variant?: ToastVariant;
  /** ms. Use 0 para não fechar automaticamente. Padrão: 5000. */
  duration?: number;
}

export type ToastInput = Omit<Toast, 'id'>;

/* ------------------------------------------------------------------ */
/* Store global (fora do React)                                        */
/* ------------------------------------------------------------------ */

const TOAST_LIMIT = 5;
const DEFAULT_DURATION = 5000;

let toastCounter = 0;
let toastList: Toast[] = [];
const listeners = new Set<() => void>();

const emit = () => listeners.forEach((listener) => listener());

const subscribe = (listener: () => void) => {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
};

const getSnapshot = () => toastList;

export function dismissToast(id: string) {
  toastList = toastList.filter((t) => t.id !== id);
  emit();
}

export function toast(input: ToastInput): string {
  const id = String(++toastCounter);
  toastList = [...toastList, { ...input, id }].slice(-TOAST_LIMIT);
  emit();
  return id;
}

export function useToast() {
  const toasts = useSyncExternalStore(subscribe, getSnapshot, getSnapshot);
  return { toasts, toast, dismiss: dismissToast };
}

/* ------------------------------------------------------------------ */
/* UI                                                                  */
/* ------------------------------------------------------------------ */

const variantStyles: Record<ToastVariant, string> = {
  default: 'border-border',
  success: 'border-success/40',
  destructive: 'border-destructive/50',
};

function ToastItem({ item }: { item: Toast }) {
  const [paused, setPaused] = useState(false);
  const { id, title, description, action, variant = 'default' } = item;
  const duration = item.duration ?? DEFAULT_DURATION;

  useEffect(() => {
    if (paused || duration <= 0) return;
    const timer = window.setTimeout(() => dismissToast(id), duration);
    return () => window.clearTimeout(timer);
  }, [paused, duration, id]);

  return (
    <div
      role={variant === 'destructive' ? 'alert' : 'status'}
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocus={() => setPaused(true)}
      onBlur={() => setPaused(false)}
      className={cn(
        'pointer-events-auto flex w-full items-start gap-3 rounded-lg border bg-popover p-3 text-sm text-popover-foreground',
        'shadow-lg animate-slide-in-right',
        variantStyles[variant],
      )}
    >
      {variant === 'success' && <CheckCircle2 aria-hidden className="mt-0.5 h-4 w-4 shrink-0 text-success" />}
      {variant === 'destructive' && <AlertCircle aria-hidden className="mt-0.5 h-4 w-4 shrink-0 text-destructive" />}

      <div className="flex min-w-0 flex-1 flex-col gap-0.5">
        {title && <div className="font-semibold leading-tight">{title}</div>}
        {description && <div className="break-words text-muted-foreground">{description}</div>}
        {action && <div className="mt-2">{action}</div>}
      </div>

      <button
        type="button"
        onClick={() => dismissToast(id)}
        aria-label="Dismiss notification"
        className="rounded-md p-1 text-muted-foreground transition-colors hover:bg-accent hover:text-accent-foreground focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
      >
        <X className="h-4 w-4" />
      </button>
    </div>
  );
}

export function Toaster() {
  const { toasts } = useToast();

  return (
    <div
      aria-live="polite"
      aria-label="Notifications"
      className="pointer-events-none fixed right-0 top-0 z-[100] flex w-full max-w-sm flex-col gap-2 p-4"
    >
      {toasts.map((item) => (
        <ToastItem key={item.id} item={item} />
      ))}
    </div>
  );
}