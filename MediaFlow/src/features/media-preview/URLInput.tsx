import { useRef, useState, type FormEvent } from 'react';
import { ClipboardPaste, Loader2, Play, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { detectSite, normalizeUrl } from '@/lib/utils';

interface URLInputProps {
  url: string;
  onUrlChange: (url: string) => void;
  /** Recebe a URL já normalizada (trim + https://). */
  onExtract: (url: string) => void | Promise<void>;
  disabled?: boolean;
  /** Mostra spinner no botão de envio. */
  isLoading?: boolean;
  autoFocus?: boolean;
}

function isValidHttpUrl(value: string): boolean {
  try {
    const { protocol } = new URL(value);
    return protocol === 'http:' || protocol === 'https:';
  } catch {
    return false;
  }
}

export function URLInput({
  url,
  onUrlChange,
  onExtract,
  disabled = false,
  isLoading = false,
  autoFocus = true,
}: URLInputProps) {
  const [touched, setTouched] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);

  const normalized = normalizeUrl(url);
  const isEmpty = normalized === '';
  const isValid = !isEmpty && isValidHttpUrl(normalized);
  const showError = touched && !isEmpty && !isValid;
  const site = isValid ? detectSite(normalized) : null;
  const hintId = 'url-input-hint';

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setTouched(true);
    if (disabled || !isValid) return;
    if (normalized !== url) onUrlChange(normalized);
    void onExtract(normalized);
  };

  const handleClear = () => {
    onUrlChange('');
    setTouched(false);
    inputRef.current?.focus();
  };

  const handlePaste = async () => {
    try {
      const text = await navigator.clipboard.readText();
      if (text.trim()) {
        onUrlChange(text.trim());
        setTouched(true);
      }
    } catch {
      // Permissão negada ou clipboard indisponível: o usuário ainda pode usar Ctrl/⌘+V
      inputRef.current?.focus();
    }
    inputRef.current?.focus();
  };

  const canPaste = typeof navigator !== 'undefined' && Boolean(navigator.clipboard?.readText);

  return (
    <form onSubmit={handleSubmit} noValidate className="w-full" role="search">
      <div className="relative">
        <Input
          ref={inputRef}
          type="url"
          inputMode="url"
          autoComplete="off"
          autoCorrect="off"
          spellCheck={false}
          autoFocus={autoFocus}
          aria-label="Media URL"
          aria-invalid={showError}
          aria-describedby={showError ? hintId : undefined}
          placeholder="Paste a URL to extract media information..."
          value={url}
          disabled={disabled}
          onChange={(event) => onUrlChange(event.target.value)}
          onBlur={() => setTouched(true)}
          className="h-12 pr-24 text-base"
        />

        <div className="absolute right-1.5 top-1/2 flex -translate-y-1/2 items-center gap-1">
          {!isEmpty && !disabled && (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              onClick={handleClear}
              aria-label="Clear URL"
              title="Clear"
            >
              <X className="h-4 w-4" />
            </Button>
          )}

          {isEmpty && canPaste && !disabled && (
            <Button
              type="button"
              variant="ghost"
              size="icon-sm"
              onClick={handlePaste}
              aria-label="Paste from clipboard"
              title="Paste from clipboard"
            >
              <ClipboardPaste className="h-4 w-4" />
            </Button>
          )}

          <Button
            type="submit"
            size="icon"
            className="h-9 w-9"
            disabled={disabled || isEmpty}
            aria-label="Extract media information"
            title="Extract (Enter)"
          >
            {isLoading ? <Loader2 className="h-5 w-5 animate-spin" /> : <Play className="h-5 w-5" />}
          </Button>
        </div>
      </div>

      {site && !showError && (
        <p className="mt-2 flex items-center gap-1.5 text-xs text-muted-foreground">
          <span aria-hidden className="h-1.5 w-1.5 rounded-full bg-success" />
          Detected: <span className="font-medium text-foreground">{site}</span>
        </p>
      )}

      {showError && (
        <p id={hintId} role="alert" className="mt-2 text-sm text-destructive">
          Enter a valid link starting with http:// or https://
        </p>
      )}
    </form>
  );
}