import * as React from 'react';
import { cn } from '@/lib/utils';

export interface ProgressProps extends Omit<React.HTMLAttributes<HTMLDivElement>, 'children'> {
  /** 0..max. Se `undefined`/`null`, a barra fica em modo indeterminado. */
  value?: number | null;
  max?: number;
  indicatorClassName?: string;
}

const Progress = React.forwardRef<HTMLDivElement, ProgressProps>(
  ({ className, value, max = 100, indicatorClassName, ...props }, ref) => {
    const indeterminate = value == null || !Number.isFinite(value);
    const percent = indeterminate
      ? 0
      : Math.min(100, Math.max(0, ((value as number) / max) * 100));

    return (
      <div
        ref={ref}
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={max}
        aria-valuenow={indeterminate ? undefined : Math.round((percent / 100) * max)}
        className={cn('relative h-2 w-full overflow-hidden rounded-full bg-secondary', className)}
        {...props}
      >
        <div
          className={cn(
            'h-full rounded-full bg-primary transition-[width] duration-300 ease-out',
            indeterminate && 'w-2/5 animate-indeterminate transition-none',
            indicatorClassName,
          )}
          style={indeterminate ? undefined : { width: `${percent}%` }}
        />
      </div>
    );
  },
);
Progress.displayName = 'Progress';

export { Progress };