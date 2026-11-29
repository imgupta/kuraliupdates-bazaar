import React from 'react';
import { LoaderCircle } from 'lucide-react';
import type { ButtonHTMLAttributes, ReactNode } from 'react';

type SellerActionButtonProps = Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'children'> & {
  children: ReactNode;
  pending?: boolean;
  pendingLabel?: string;
};

/**
 * Consistent, immediately visible feedback for seller mutations.
 * Business rules and retry safety remain owned by the calling workflow/server.
 */
export const SellerActionButton: React.FC<SellerActionButtonProps> = ({
  children,
  pending = false,
  pendingLabel = 'Working…',
  disabled,
  className = '',
  type = 'button',
  ...props
}) => (
  <button
    {...props}
    type={type}
    disabled={disabled || pending}
    aria-busy={pending || undefined}
    className={['transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-55', className].filter(Boolean).join(' ')}
  >
    <span className="inline-flex min-w-0 items-center justify-center gap-2">
      {pending && <LoaderCircle aria-hidden="true" className="h-4 w-4 shrink-0 animate-spin motion-reduce:animate-none" />}
      <span>{pending ? pendingLabel : children}</span>
    </span>
    <span className="sr-only" role="status" aria-live="polite" aria-atomic="true">
      {pending ? pendingLabel : ''}
    </span>
  </button>
);
