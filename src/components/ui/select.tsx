import * as React from 'react';
import { Check, ChevronDown } from 'lucide-react';
import { cn } from '@/lib/utils';

/* ------------------------------------------------------------------ */
/* Types                                                               */
/* ------------------------------------------------------------------ */

export interface SelectProps {
  value?: string;
  defaultValue?: string;
  onValueChange?: (value: string) => void;
  disabled?: boolean;
  className?: string;
  children: React.ReactNode;
}

export interface SelectTriggerProps
  extends Omit<React.ButtonHTMLAttributes<HTMLButtonElement>, 'children' | 'onClick' | 'onKeyDown' | 'type'> {
  children: React.ReactNode;
}

export interface SelectContentProps {
  children: React.ReactNode;
  className?: string;
}

export interface SelectItemProps {
  children: React.ReactNode;
  value: string;
  disabled?: boolean;
  className?: string;
  /** Texto usado no SelectValue e no typeahead. Padrão: texto extraído dos children. */
  textValue?: string;
  onSelect?: () => void;
}

export interface SelectValueProps {
  placeholder?: string;
  className?: string;
}

interface SelectOption {
  value: string;
  label: string;
  disabled: boolean;
}

type MoveTarget = 'next' | 'prev' | 'first' | 'last';

interface SelectContextValue {
  open: boolean;
  disabled: boolean;
  selectedValue: string;
  selectedLabel: string | null;
  activeValue: string | null;
  triggerId: string;
  listboxId: string;
  triggerRef: React.RefObject<HTMLButtonElement | null>;
  openMenu: () => void;
  closeMenu: (restoreFocus?: boolean) => void;
  selectValue: (value: string) => void;
  setActiveValue: (value: string | null) => void;
  moveActive: (target: MoveTarget) => void;
  typeahead: (char: string) => void;
}

const SelectContext = React.createContext<SelectContextValue | null>(null);

function useSelectContext(component: string): SelectContextValue {
  const context = React.useContext(SelectContext);
  if (!context) {
    throw new Error(`${component} must be used within a Select component`);
  }
  return context;
}

/* ------------------------------------------------------------------ */
/* Helpers                                                             */
/* ------------------------------------------------------------------ */

function getNodeText(node: React.ReactNode): string {
  if (node == null || typeof node === 'boolean') return '';
  if (typeof node === 'string' || typeof node === 'number') return String(node);
  if (Array.isArray(node)) return node.map(getNodeText).join(' ');
  if (React.isValidElement<{ children?: React.ReactNode }>(node)) {
    return getNodeText(node.props.children);
  }
  return '';
}

type ItemLikeProps = Partial<SelectItemProps> & { children?: React.ReactNode };

function collectOptions(children: React.ReactNode, acc: SelectOption[] = []): SelectOption[] {
  React.Children.forEach(children, (child) => {
    if (!React.isValidElement<ItemLikeProps>(child)) return;

    if (child.type === SelectItem) {
      const { value, textValue, disabled, children: itemChildren } = child.props;
      if (value !== undefined) {
        acc.push({
          value,
          label: (textValue ?? getNodeText(itemChildren)).replace(/\s+/g, ' ').trim(),
          disabled: Boolean(disabled),
        });
      }
      return;
    }

    if (child.props.children) collectOptions(child.props.children, acc);
  });
  return acc;
}

const optionDomId = (listboxId: string, value: string) =>
  `${listboxId}-opt-${encodeURIComponent(value)}`;

/* ------------------------------------------------------------------ */
/* Select (root)                                                       */
/* ------------------------------------------------------------------ */

export function Select({
  value,
  defaultValue,
  onValueChange,
  disabled = false,
  className,
  children,
}: SelectProps) {
  const [internalValue, setInternalValue] = React.useState(defaultValue ?? '');
  const [open, setOpen] = React.useState(false);
  const [activeValue, setActiveValue] = React.useState<string | null>(null);

  const rootRef = React.useRef<HTMLDivElement>(null);
  const triggerRef = React.useRef<HTMLButtonElement>(null);
  const baseId = React.useId();

  const isControlled = value !== undefined;
  const selectedValue = isControlled ? value : internalValue;
  const isOpen = open && !disabled;

  const options = collectOptions(children);
  const selectedLabel = options.find((o) => o.value === selectedValue)?.label ?? null;

  const openMenu = () => {
    if (disabled) return;
    const selectedIsUsable = options.some((o) => o.value === selectedValue && !o.disabled);
    setActiveValue(selectedIsUsable ? selectedValue : (options.find((o) => !o.disabled)?.value ?? null));
    setOpen(true);
  };

  const closeMenu = (restoreFocus = true) => {
    setOpen(false);
    if (restoreFocus) triggerRef.current?.focus();
  };

  const selectValue = (next: string) => {
    if (!isControlled) setInternalValue(next);
    onValueChange?.(next);
    closeMenu();
  };

  const moveActive = (target: MoveTarget) => {
    const enabled = options.filter((o) => !o.disabled);
    if (!enabled.length) return;

    const index = enabled.findIndex((o) => o.value === activeValue);
    let next: SelectOption | undefined;

    switch (target) {
      case 'first':
        next = enabled[0];
        break;
      case 'last':
        next = enabled[enabled.length - 1];
        break;
      case 'prev':
        next = enabled[index <= 0 ? enabled.length - 1 : index - 1];
        break;
      default:
        next = enabled[(index + 1) % enabled.length];
    }
    if (next) setActiveValue(next.value);
  };

  const typeahead = (char: string) => {
    const enabled = options.filter((o) => !o.disabled);
    const start = enabled.findIndex((o) => o.value === activeValue);
    const ordered = [...enabled.slice(start + 1), ...enabled.slice(0, start + 1)];
    const match = ordered.find((o) => o.label.toLowerCase().startsWith(char.toLowerCase()));
    if (!match) return;
    if (!isOpen) openMenu();
    setActiveValue(match.value);
  };

  // Fecha ao clicar fora
  React.useEffect(() => {
    if (!isOpen) return;
    const onPointerDown = (event: PointerEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener('pointerdown', onPointerDown);
    return () => document.removeEventListener('pointerdown', onPointerDown);
  }, [isOpen]);

  const context: SelectContextValue = {
    open: isOpen,
    disabled,
    selectedValue,
    selectedLabel,
    activeValue,
    triggerId: `${baseId}-trigger`,
    listboxId: `${baseId}-listbox`,
    triggerRef,
    openMenu,
    closeMenu,
    selectValue,
    setActiveValue,
    moveActive,
    typeahead,
  };

  return (
    <SelectContext.Provider value={context}>
      <div
        ref={rootRef}
        className={cn('relative w-full', className)}
        data-disabled={disabled || undefined}
        data-state={isOpen ? 'open' : 'closed'}
      >
        {children}
      </div>
    </SelectContext.Provider>
  );
}

/* ------------------------------------------------------------------ */
/* Trigger                                                             */
/* ------------------------------------------------------------------ */

export function SelectTrigger({ children, disabled, className, id, ...props }: SelectTriggerProps) {
  const ctx = useSelectContext('SelectTrigger');
  const isDisabled = ctx.disabled || disabled;

  const handleKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>) => {
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        if (ctx.open) ctx.moveActive('next');
        else ctx.openMenu();
        break;
      case 'ArrowUp':
        event.preventDefault();
        if (ctx.open) ctx.moveActive('prev');
        else ctx.openMenu();
        break;
      case 'Home':
        if (ctx.open) {
          event.preventDefault();
          ctx.moveActive('first');
        }
        break;
      case 'End':
        if (ctx.open) {
          event.preventDefault();
          ctx.moveActive('last');
        }
        break;
      case 'Escape':
        if (ctx.open) {
          event.preventDefault();
          event.stopPropagation();
          ctx.closeMenu();
        }
        break;
      case 'Tab':
        if (ctx.open) ctx.closeMenu(false);
        break;
      default:
        if (event.key.length === 1 && event.key !== ' ' && !event.ctrlKey && !event.metaKey && !event.altKey) {
          ctx.typeahead(event.key);
        }
    }
  };

  const handleClick = (event: React.MouseEvent<HTMLButtonElement>) => {
    if (!ctx.open) {
      ctx.openMenu();
      return;
    }
    // detail === 0 → clique originado do teclado (Enter/Space): confirma a opção ativa
    if (event.detail === 0 && ctx.activeValue !== null) ctx.selectValue(ctx.activeValue);
    else ctx.closeMenu();
  };

  return (
    <button
      {...props}
      ref={ctx.triggerRef}
      id={id ?? ctx.triggerId}
      type="button"
      role="combobox"
      aria-haspopup="listbox"
      aria-expanded={ctx.open}
      aria-controls={ctx.open ? ctx.listboxId : undefined}
      aria-activedescendant={
        ctx.open && ctx.activeValue !== null ? optionDomId(ctx.listboxId, ctx.activeValue) : undefined
      }
      disabled={isDisabled}
      onClick={handleClick}
      onKeyDown={handleKeyDown}
      className={cn(
        'flex h-10 w-full items-center justify-between gap-2 rounded-md border border-input bg-background px-3 py-2 text-sm shadow-sm',
        'transition-colors hover:border-muted-foreground/40',
        'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:ring-offset-background',
        'disabled:cursor-not-allowed disabled:opacity-50',
        className,
      )}
    >
      <span className="flex min-w-0 flex-1 items-center text-left">{children}</span>
      <ChevronDown
        aria-hidden
        className={cn('h-4 w-4 shrink-0 opacity-50 transition-transform', ctx.open && 'rotate-180')}
      />
    </button>
  );
}

/* ------------------------------------------------------------------ */
/* Value                                                               */
/* ------------------------------------------------------------------ */

export function SelectValue({ placeholder = 'Select...', className }: SelectValueProps) {
  const { selectedLabel } = useSelectContext('SelectValue');

  return (
    <span className={cn('truncate', !selectedLabel && 'text-muted-foreground', className)}>
      {selectedLabel || placeholder}
    </span>
  );
}

/* ------------------------------------------------------------------ */
/* Content                                                             */
/* ------------------------------------------------------------------ */

export function SelectContent({ children, className }: SelectContentProps) {
  const { open, listboxId, triggerId } = useSelectContext('SelectContent');

  if (!open) return null;

  return (
    <div
      id={listboxId}
      role="listbox"
      aria-labelledby={triggerId}
      // evita que o trigger perca o foco ao clicar numa opção
      onPointerDown={(event) => event.preventDefault()}
      className={cn(
        'absolute left-0 top-full z-50 mt-1 max-h-72 w-full overflow-y-auto rounded-md border bg-popover p-1 text-popover-foreground shadow-lg',
        'animate-pop-in',
        className,
      )}
    >
      {children}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Item                                                                */
/* ------------------------------------------------------------------ */

export function SelectItem({ children, value, disabled, className, onSelect }: SelectItemProps) {
  const ctx = useSelectContext('SelectItem');
  const ref = React.useRef<HTMLDivElement>(null);

  const isSelected = ctx.selectedValue === value;
  const isActive = ctx.activeValue === value;

  React.useEffect(() => {
    if (isActive) ref.current?.scrollIntoView({ block: 'nearest' });
  }, [isActive]);

  const handleSelect = () => {
    if (disabled) return;
    ctx.selectValue(value);
    onSelect?.();
  };

  return (
    <div
      ref={ref}
      id={optionDomId(ctx.listboxId, value)}
      role="option"
      aria-selected={isSelected}
      aria-disabled={disabled || undefined}
      data-active={isActive || undefined}
      onClick={handleSelect}
      onMouseEnter={() => !disabled && ctx.setActiveValue(value)}
      className={cn(
        'relative flex cursor-default select-none items-center rounded-sm py-1.5 pl-2 pr-8 text-sm outline-none',
        isActive && 'bg-accent text-accent-foreground',
        isSelected && 'font-medium',
        disabled && 'pointer-events-none opacity-50',
        className,
      )}
    >
      <div className="min-w-0 flex-1">{children}</div>
      {isSelected && (
        <Check aria-hidden className="absolute right-2 h-4 w-4 text-primary" />
      )}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* Label / Separator                                                   */
/* ------------------------------------------------------------------ */

export function SelectLabel({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex cursor-default select-none items-center px-2 py-1.5 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
      {children}
    </div>
  );
}

export function SelectSeparator() {
  return <div role="separator" className="-mx-1 my-1 h-px bg-border" />;
}
