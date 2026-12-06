import { ClipboardPaste, FolderOpen, Moon, Sun, type LucideIcon } from 'lucide-react';
import logoUrl from '/logo_MediaFlow.png';
import type { NavItem } from '@/config/navigation';
import { useTheme } from '@/components/ui/theme-provider';
import { cn } from '@/lib/utils';

interface SidebarProps {
  navigation: NavItem[];
  currentPath: string;
  onNavigate: (path: string) => void;
  /** Contadores por rota, ex.: { '/downloads': 3 } */
  badges?: Record<string, number>;
  /** Lê a URL da área de transferência e já extrai. */
  onQuickPaste?: () => void;
  /** Abre a pasta de downloads no explorador. */
  onOpenFolder?: () => void;
}

const modKey =
  typeof navigator !== 'undefined' && /mac/i.test(navigator.platform) ? '⌘' : 'Ctrl';

interface RailButtonProps {
  label: string;
  icon: LucideIcon;
  onClick: () => void;
  active?: boolean;
  badge?: number;
  hint?: string;
}

function RailButton({ label, icon: Icon, onClick, active = false, badge = 0, hint }: RailButtonProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      aria-label={badge > 0 ? `${label}, ${badge} active` : label}
      aria-current={active ? 'page' : undefined}
      className={cn(
        'group relative flex h-10 w-10 items-center justify-center rounded-md text-muted-foreground transition-colors',
        'hover:bg-accent hover:text-accent-foreground',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring',
        active && 'bg-primary/15 text-primary hover:bg-primary/20 hover:text-primary',
      )}
    >
      {active && (
        <span aria-hidden className="absolute -left-3 h-5 w-1 rounded-r-full bg-primary" />
      )}

      <Icon className="h-5 w-5" aria-hidden />

      {badge > 0 && (
        <span
          aria-hidden
          className="absolute -right-1 -top-1 flex h-4 min-w-[1rem] items-center justify-center rounded-full bg-primary px-1 text-[10px] font-semibold leading-none text-primary-foreground"
        >
          {badge > 9 ? '9+' : badge}
        </span>
      )}

      <span
        role="tooltip"
        className={cn(
          'pointer-events-none absolute left-full top-1/2 z-50 ml-3 flex -translate-y-1/2 items-center gap-2 whitespace-nowrap',
          'rounded-md border bg-popover px-2 py-1 text-xs font-medium text-popover-foreground shadow-md',
          'opacity-0 transition-opacity delay-300 group-hover:opacity-100 group-focus-visible:opacity-100',
        )}
      >
        {label}
        {hint && <kbd className="rounded bg-muted px-1 font-sans text-[10px] text-muted-foreground">{hint}</kbd>}
      </span>
    </button>
  );
}

export function Sidebar({
  navigation,
  currentPath,
  onNavigate,
  badges = {},
  onQuickPaste,
  onOpenFolder,
}: SidebarProps) {
  const { resolvedTheme, toggleTheme } = useTheme();

  const topItems = navigation.filter((item) => item.position !== 'bottom');
  const bottomItems = navigation.filter((item) => item.position === 'bottom');

  const renderItem = (item: NavItem) => {
    const index = navigation.indexOf(item);
    return (
      <RailButton
        key={item.href}
        label={item.name}
        icon={item.icon}
        active={currentPath === item.href}
        badge={badges[item.href]}
        hint={index < 9 ? `${modKey}+${index + 1}` : undefined}
        onClick={() => onNavigate(item.href)}
      />
    );
  };

  const isDark = resolvedTheme === 'dark';

  return (
    <aside className="flex h-full w-16 shrink-0 flex-col items-center border-r border-border bg-background px-3 py-4">
      <div aria-hidden className="mb-6 flex h-10 w-10 items-center justify-center">
        <img src={logoUrl} alt="MediaFlow" className="h-10 w-10 rounded-xl object-contain" />
      </div>

      <nav aria-label="Main navigation" className="flex flex-col gap-2">
        {topItems.map(renderItem)}
      </nav>

      <div className="mt-4 flex flex-col gap-2 border-t border-border pt-4">
        {onQuickPaste && (
          <RailButton
            label="Paste link and extract"
            icon={ClipboardPaste}
            onClick={onQuickPaste}
          />
        )}
        {onOpenFolder && (
          <RailButton
            label="Open downloads folder"
            icon={FolderOpen}
            onClick={onOpenFolder}
          />
        )}
      </div>

      <div className="mt-auto flex flex-col gap-2">
        <RailButton
          label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
          icon={isDark ? Sun : Moon}
          onClick={toggleTheme}
        />
        {bottomItems.map(renderItem)}
      </div>
    </aside>
  );
}