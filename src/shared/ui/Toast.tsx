import React from 'react';
import type { ReactNode } from 'react';

const toastTones = { success: 'ku-ui-toast-success', error: 'ku-ui-toast-error', info: 'ku-ui-toast-info' };
export const Toast: React.FC<{ message: string; tone?: keyof typeof toastTones; icon?: ReactNode; className?: string }> = ({
  message, tone = 'info', icon, className = ''
}) => (
  <div role={tone === 'error' ? 'alert' : 'status'} aria-live={tone === 'error' ? 'assertive' : 'polite'} aria-atomic="true"
    className={`ku-ui-toast flex items-center gap-2.5 px-4 py-3 text-xs font-bold shadow-lg ${toastTones[tone]} ${className}`}>
    {icon && <span aria-hidden="true" className="shrink-0">{icon}</span>}
    <span className="min-w-0 break-words">{message}</span>
  </div>
);
