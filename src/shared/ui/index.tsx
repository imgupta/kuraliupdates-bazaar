import React, { useEffect, useId, useRef } from 'react';
import type { ButtonHTMLAttributes, HTMLAttributes, InputHTMLAttributes, ReactNode, SelectHTMLAttributes } from 'react';
import { formatINR } from '../formatters/money';
import { Toast as SharedToast } from './Toast';

const dialogStack: HTMLElement[] = [];
const focusableSelector = 'a[href],button,input,select,textarea,summary,[contenteditable="true"],[tabindex]';

function tabbableElements(dialog: HTMLElement): HTMLElement[] {
  const eligible = Array.from(dialog.querySelectorAll<HTMLElement>(focusableSelector))
    .filter(element => element.tabIndex >= 0
      && !element.matches(':disabled')
      && !element.closest('[hidden],[inert],[aria-hidden="true"]')
      && element.getClientRects().length > 0
      && !['hidden', 'collapse'].includes(window.getComputedStyle(element).visibility));
  // Keep named radio groups a single tab stop, as with native Tab navigation.
  const tabbables = eligible.filter(element => {
    if (!(element instanceof HTMLInputElement) || element.type !== 'radio' || !element.name) return true;
    const group = eligible.filter((candidate): candidate is HTMLInputElement =>
      candidate instanceof HTMLInputElement && candidate.type === 'radio'
      && candidate.name === element.name && candidate.form === element.form);
    return element === (group.find(candidate => candidate.checked) ?? group[0]);
  });
  const tabOrder = (element: HTMLElement) => element.tabIndex || Number.MAX_SAFE_INTEGER;
  return tabbables.sort((left, right) => tabOrder(left) - tabOrder(right));
}

/** Keyboard focus, Escape handling and opener restoration for modal dialogs. */
export const useDialogFocus = <T extends HTMLElement = HTMLDivElement,>(onClose: () => void, enabled = true) => {
  const dialogRef = useRef<T>(null);
  const closeRef = useRef(onClose);
  useEffect(() => { closeRef.current = onClose; }, [onClose]);
  useEffect(() => {
    if (!enabled) return;
    const dialog = dialogRef.current;
    if (!dialog) return;
    const previouslyFocused = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    dialogStack.push(dialog);
    const isTop = () => dialogStack[dialogStack.length - 1] === dialog;
    const focusFirst = () => {
      const first = tabbableElements(dialog)[0];
      if (first) first.focus();
      else { dialog.tabIndex = -1; dialog.focus(); }
    };
    focusFirst();
    const handleKeyDown = (event: KeyboardEvent) => {
      if (!isTop()) return;
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopPropagation();
        closeRef.current();
        return;
      }
      if (event.key !== 'Tab') return;
      const items = tabbableElements(dialog);
      if (items.length === 0) { event.preventDefault(); focusFirst(); return; }
      const current = items.findIndex(item => item === document.activeElement);
      const next = current < 0
        ? (event.shiftKey ? items.length - 1 : 0)
        : (current + (event.shiftKey ? -1 : 1) + items.length) % items.length;
      event.preventDefault();
      items[next].focus();
    };
    const containFocus = (event: FocusEvent) => {
      if (isTop() && event.target instanceof Node && !dialog.contains(event.target)) focusFirst();
    };
    dialog.addEventListener('keydown', handleKeyDown);
    document.addEventListener('focusin', containFocus);
    return () => {
      dialog.removeEventListener('keydown', handleKeyDown);
      document.removeEventListener('focusin', containFocus);
      const wasTop = isTop();
      const index = dialogStack.lastIndexOf(dialog);
      if (index >= 0) dialogStack.splice(index, 1);
      if (wasTop && previouslyFocused?.isConnected) previouslyFocused?.focus();
    };
  }, [enabled]);
  return dialogRef;
};

export type ButtonVariant = 'primary' | 'secondary' | 'quiet' | 'danger';

const buttonVariants: Record<ButtonVariant, string> = {
  primary: 'ku-ui-primary',
  secondary: 'ku-ui-secondary border',
  quiet: 'ku-ui-quiet',
  danger: 'ku-ui-danger',
};

export const Button: React.FC<ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ButtonVariant }> = ({
  variant = 'primary', className = '', ...props
}) => (
  <button {...props} className={`ku-ui-control ku-ui-focus inline-flex items-center justify-center gap-2 px-4 py-2.5 text-sm font-bold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 disabled:cursor-not-allowed disabled:opacity-50 ${buttonVariants[variant]} ${className}`} />
);

export const IconButton: React.FC<ButtonHTMLAttributes<HTMLButtonElement> & { label: string }> = ({
  label, className = '', ...props
}) => (
  <button {...props} aria-label={label} className={`ku-ui-control ku-ui-icon-control ku-ui-focus ku-ui-quiet inline-flex items-center justify-center focus-visible:outline-2 focus-visible:outline-offset-2 disabled:cursor-not-allowed disabled:opacity-50 ${className}`} />
);

export const Card: React.FC<HTMLAttributes<HTMLElement> & { children: ReactNode }> = ({
  className = '', ...props
}) => <section {...props} className={`ku-ui-card border p-4 shadow-sm sm:p-5 ${className}`} />;

const badgeTones = {
  neutral: 'ku-ui-neutral',
  success: 'ku-ui-success',
  warning: 'ku-ui-warning',
  danger: 'ku-ui-status-danger',
  info: 'ku-ui-info',
};

export const Badge: React.FC<{ children: ReactNode; tone?: keyof typeof badgeTones; className?: string }> = ({
  children, tone = 'neutral', className = ''
}) => (
  <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-[10px] font-extrabold ${badgeTones[tone]} ${className}`}>{children}</span>
);

export const Stat: React.FC<{ label: string; value: ReactNode; detail?: string }> = ({
  label, value, detail
}) => (
  <Card>
    <p className="ku-ui-muted text-xs font-semibold">{label}</p>
    <p className="ku-ui-display mt-2 text-xl font-black tabular-nums">{value}</p>
    {detail && <p className="ku-ui-muted mt-1 text-[11px]">{detail}</p>}
  </Card>
);

type DialogProps = { open: boolean; title: string; onClose: () => void; children: ReactNode };

const DialogSurface: React.FC<DialogProps & { layout: 'sheet' | 'modal' }> = ({
  open, title, onClose, children, layout
}) => {
  const dialogRef = useDialogFocus<HTMLElement>(onClose, open);
  const titleId = useId();
  const isSheet = layout === 'sheet';
  if (!open) return null;
  return (
    <div
      className={`fixed inset-0 z-[200] flex ${isSheet ? 'ku-ui-dialog-backdrop items-end sm:items-center sm:justify-center' : 'ku-ui-modal-backdrop items-center justify-center p-3'}`}
      onMouseDown={event => { if (event.target === event.currentTarget) onClose(); }}
    >
      <section
        ref={dialogRef} role="dialog" aria-modal="true" aria-labelledby={titleId}
        className={`ku-ui-dialog w-full overflow-y-auto shadow-2xl ${isSheet ? 'ku-ui-sheet max-h-[90dvh] sm:max-w-xl' : 'ku-ui-modal max-h-[92dvh] max-w-2xl'}`}
      >
        <div className="mb-4 flex items-center justify-between gap-2">
          <h2 id={titleId} className="ku-ui-title min-w-0 break-words text-base font-black">{title}</h2>
          <IconButton type="button" label="Close" className="shrink-0" onClick={onClose}>×</IconButton>
        </div>
        {children}
      </section>
    </div>
  );
};

export const Sheet: React.FC<DialogProps> = props => <DialogSurface {...props} layout="sheet" />;
export const Modal: React.FC<DialogProps> = props => <DialogSurface {...props} layout="modal" />;

type TabItem = { id: string; label: string; disabled?: boolean; tabId?: string; panelId?: string };

export const Tabs: React.FC<{ items: TabItem[]; value: string; onChange: (value: string) => void; label: string }> = ({
  items, value, onChange, label
}) => {
  const tabs = useRef(new Map<string, HTMLButtonElement>());
  const enabled = items.filter(item => !item.disabled);
  const tabStop = enabled.find(item => item.id === value)?.id ?? enabled[0]?.id;
  const handleKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, item: TabItem) => {
    const index = enabled.findIndex(candidate => candidate.id === item.id);
    if (index < 0) return;
    let next: TabItem;
    switch (event.key) {
      case 'ArrowLeft': next = enabled[(index - 1 + enabled.length) % enabled.length]; break;
      case 'ArrowRight': next = enabled[(index + 1) % enabled.length]; break;
      case 'Home': next = enabled[0]; break;
      case 'End': next = enabled[enabled.length - 1]; break;
      default: return;
    }
    event.preventDefault();
    onChange(next.id);
    tabs.current.get(next.id)?.focus();
  };
  return (
    <div role="tablist" aria-label={label} className="ku-ui-tab-list flex flex-wrap gap-1 p-1">
      {items.map(item => (
        <button
          key={item.id} type="button" role="tab" id={item.tabId}
          ref={element => { if (element) tabs.current.set(item.id, element); else tabs.current.delete(item.id); }}
          aria-selected={value === item.id} aria-controls={item.panelId}
          tabIndex={tabStop === item.id ? 0 : -1} disabled={item.disabled}
          onClick={() => onChange(item.id)} onKeyDown={event => handleKeyDown(event, item)}
          className={`ku-ui-control ku-ui-focus px-3 text-xs font-bold focus-visible:outline-2 focus-visible:outline-offset-2 disabled:opacity-40 ${value === item.id ? 'ku-ui-tab-active shadow-sm' : 'ku-ui-tab-inactive'}`}
        >{item.label}</button>
      ))}
    </div>
  );
};

export const Field: React.FC<{ label: string; htmlFor: string; hint?: string; error?: string; children: ReactNode }> = ({
  label, htmlFor, hint, error, children
}) => {
  const descriptionId = useId();
  const description = error || hint;
  // Apply the description to the direct control matching the existing label ID.
  // Preserve any caller-provided aria-describedby references.
  const controls = React.Children.map(children, child => {
    if (!description || !React.isValidElement<React.AriaAttributes & { id?: string }>(child) || child.props.id !== htmlFor) return child;
    const describedBy = [child.props['aria-describedby'], descriptionId].filter(Boolean).join(' ');
    return React.cloneElement(child, {
      'aria-describedby': describedBy,
      'aria-invalid': error ? true : child.props['aria-invalid'],
    });
  });
  return (
    <div className="space-y-1">
      <label htmlFor={htmlFor} className="ku-ui-label block text-xs font-bold">{label}</label>
      {controls}
      {error ? <p id={descriptionId} role="alert" className="ku-ui-field-error text-xs">{error}</p> : hint ? <p id={descriptionId} className="ku-ui-muted text-[11px]">{hint}</p> : null}
    </div>
  );
};

export const Input: React.FC<InputHTMLAttributes<HTMLInputElement>> = ({ className = '', ...props }) => (
  <input {...props} className={`ku-ui-control ku-ui-field-control w-full border px-3 py-2 text-sm ${className}`} />
);
export const Select: React.FC<SelectHTMLAttributes<HTMLSelectElement>> = ({ className = '', ...props }) => (
  <select {...props} className={`ku-ui-control ku-ui-field-control w-full border px-3 py-2 text-sm ${className}`} />
);
export const Skeleton: React.FC<{ className?: string }> = ({ className = '' }) => (
  <div aria-hidden="true" className={`ku-ui-skeleton animate-pulse motion-reduce:animate-none ${className}`} />
);
export const EmptyState: React.FC<{ title: string; description: string; action?: ReactNode }> = ({
  title, description, action
}) => (
  <div className="ku-ui-empty border border-dashed p-8 text-center">
    <h3 className="ku-ui-title text-sm font-extrabold">{title}</h3>
    <p className="ku-ui-secondary-text mx-auto mt-2 max-w-md text-xs leading-5">{description}</p>
    {action && <div className="mt-4">{action}</div>}
  </div>
);
export const ErrorState: React.FC<{ title?: string; message: string; onRetry?: () => void }> = ({
  title = 'Something went wrong', message, onRetry
}) => (
  <div role="alert" className="ku-ui-error border p-4">
    <h3 className="ku-ui-error-title text-sm font-extrabold">{title}</h3>
    <p className="mt-1 text-xs">{message}</p>
    {onRetry && <Button type="button" variant="secondary" className="mt-3" onClick={onRetry}>Try again</Button>}
  </div>
);

// Preserve the public kit export without forcing the shell to load every primitive.
export const Toast = SharedToast;
export const Money: React.FC<{ value: number | string | null | undefined; className?: string }> = ({
  value, className = ''
}) => <span className={`tabular-nums ${className}`}>{formatINR(value)}</span>;
export const PageHeader: React.FC<{ eyebrow?: string; title: string; description?: string; actions?: ReactNode }> = ({
  eyebrow, title, description, actions
}) => (
  <header className="flex flex-wrap items-end justify-between gap-3">
    <div className="min-w-0">
      {eyebrow && <p className="ku-ui-eyebrow text-[10px] font-extrabold uppercase tracking-[0.16em]">{eyebrow}</p>}
      <h1 className="ku-ui-display mt-1 text-xl font-black tracking-tight sm:text-2xl">{title}</h1>
      {description && <p className="ku-ui-secondary-text mt-1 max-w-2xl text-xs leading-5">{description}</p>}
    </div>
    {actions && <div className="max-w-full shrink-0">{actions}</div>}
  </header>
);
