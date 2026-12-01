import React, { useEffect, useRef } from 'react';
import type { ButtonHTMLAttributes, HTMLAttributes, InputHTMLAttributes, ReactNode, SelectHTMLAttributes } from 'react';
import { formatINR } from '../formatters/money';


/** Focus trap and Escape handling for full-screen Buyer/Seller dialogs. */
export const useDialogFocus = <T extends HTMLElement = HTMLDivElement,>(onClose: () => void, enabled = true) => {
  const dialogRef = useRef<T>(null);
  const closeRef = useRef(onClose);
  useEffect(() => { closeRef.current = onClose; }, [onClose]);
  useEffect(() => {
    if (!enabled) return;
    const dialog = dialogRef.current;
    if (!dialog) return;
    const previouslyFocused = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    const focusableSelector = 'a[href],button:not([disabled]),input:not([disabled]),select:not([disabled]),textarea:not([disabled]),[tabindex]:not([tabindex="-1"])';
    const focusables = () => Array.from(dialog.querySelectorAll<HTMLElement>(focusableSelector)).filter(element => element.getAttribute('aria-hidden') !== 'true');
    const first = focusables()[0];
    if (first) first.focus();
    else { dialog.tabIndex = -1; dialog.focus(); }
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopPropagation();
        closeRef.current();
        return;
      }
      if (event.key !== 'Tab') return;
      const items = focusables();
      if (items.length === 0) { event.preventDefault(); dialog.focus(); return; }
      const firstItem = items[0];
      const lastItem = items[items.length - 1];
      if (event.shiftKey && document.activeElement === firstItem) { event.preventDefault(); lastItem.focus(); }
      else if (!event.shiftKey && document.activeElement === lastItem) { event.preventDefault(); firstItem.focus(); }
    };
    dialog.addEventListener('keydown', handleKeyDown);
    return () => {
      dialog.removeEventListener('keydown', handleKeyDown);
      previouslyFocused?.focus();
    };
  }, [enabled]);
  return dialogRef;
};

export type ButtonVariant = 'primary' | 'secondary' | 'quiet' | 'danger';
export const Button: React.FC<ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ButtonVariant }> = ({variant='primary',className='',...props}) => <button {...props} className={`inline-flex min-h-11 items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-bold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-amber-600 disabled:cursor-not-allowed disabled:opacity-50 ${variant==='primary'?'bg-slate-950 text-white hover:bg-slate-800':variant==='danger'?'bg-rose-700 text-white hover:bg-rose-800':variant==='secondary'?'border border-slate-200 bg-white text-slate-800 hover:bg-slate-50':'text-slate-600 hover:bg-slate-100'} ${className}`} />;
export const IconButton: React.FC<ButtonHTMLAttributes<HTMLButtonElement> & {label:string}> = ({label,className='',...props}) => <button {...props} aria-label={label} className={`inline-flex min-h-11 min-w-11 items-center justify-center rounded-xl text-slate-600 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-amber-600 disabled:opacity-50 ${className}`} />;
export const Card: React.FC<HTMLAttributes<HTMLElement> & {children:ReactNode}> = ({className='',...props}) => <section {...props} className={`rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5 ${className}`} />;
export const Badge: React.FC<{children:ReactNode;tone?:'neutral'|'success'|'warning'|'danger'|'info';className?:string}> = ({children,tone='neutral',className=''}) => <span className={`inline-flex items-center rounded-full px-2.5 py-1 text-[10px] font-extrabold ${tone==='success'?'bg-emerald-50 text-emerald-800':tone==='warning'?'bg-amber-50 text-amber-900':tone==='danger'?'bg-rose-50 text-rose-800':tone==='info'?'bg-blue-50 text-blue-800':'bg-slate-100 text-slate-700'} ${className}`}>{children}</span>;
export const Stat: React.FC<{label:string;value:ReactNode;detail?:string}> = ({label,value,detail}) => <Card><p className="text-xs font-semibold text-slate-500">{label}</p><p className="mt-2 text-xl font-black tabular-nums text-slate-950">{value}</p>{detail&&<p className="mt-1 text-[11px] text-slate-500">{detail}</p>}</Card>;
export const Sheet: React.FC<{open:boolean;title:string;onClose:()=>void;children:ReactNode}> = ({open,title,onClose,children}) => { const dialogRef=useDialogFocus<HTMLSectionElement>(onClose,open); return open ? <div className="fixed inset-0 z-[200] flex items-end bg-slate-950/50 sm:items-center sm:justify-center" onMouseDown={event=>{if(event.target===event.currentTarget)onClose();}}><section ref={dialogRef} role="dialog" aria-modal="true" aria-label={title} className="max-h-[90dvh] w-full overflow-y-auto rounded-t-3xl bg-white p-5 shadow-2xl sm:max-w-xl sm:rounded-3xl"><div className="mb-4 flex items-center justify-between"><h2 className="text-base font-black">{title}</h2><IconButton label="Close" onClick={onClose}>×</IconButton></div>{children}</section></div> : null; };
export const Modal: React.FC<{open:boolean;title:string;onClose:()=>void;children:ReactNode}> = ({open,title,onClose,children}) => { const dialogRef=useDialogFocus<HTMLSectionElement>(onClose,open); return open ? <div className="fixed inset-0 z-[200] flex items-center justify-center bg-slate-950/55 p-3" onMouseDown={event=>{if(event.target===event.currentTarget)onClose();}}><section ref={dialogRef} role="dialog" aria-modal="true" aria-label={title} className="max-h-[92dvh] w-full max-w-2xl overflow-y-auto rounded-3xl bg-white p-5 shadow-2xl"><div className="mb-4 flex items-center justify-between"><h2 className="text-base font-black">{title}</h2><IconButton label="Close" onClick={onClose}>×</IconButton></div>{children}</section></div> : null; };
export const Tabs: React.FC<{items:Array<{id:string;label:string;disabled?:boolean}>;value:string;onChange:(value:string)=>void;label:string}> = ({items,value,onChange,label}) => <div role="tablist" aria-label={label} className="flex flex-wrap gap-1 rounded-2xl bg-slate-100 p-1">{items.map(item=><button key={item.id} type="button" role="tab" aria-selected={value===item.id} disabled={item.disabled} onClick={()=>onChange(item.id)} className={`min-h-10 rounded-xl px-3 text-xs font-bold focus-visible:outline-2 focus-visible:outline-amber-600 disabled:opacity-40 ${value===item.id?'bg-white text-slate-950 shadow-sm':'text-slate-600 hover:text-slate-950'}`}>{item.label}</button>)}</div>;
export const Field: React.FC<{label:string;htmlFor:string;hint?:string;error?:string;children:ReactNode}> = ({label,htmlFor,hint,error,children}) => <div className="space-y-1"><label htmlFor={htmlFor} className="block text-xs font-bold text-slate-700">{label}</label>{children}{error?<p role="alert" className="text-xs text-rose-700">{error}</p>:hint?<p className="text-[11px] text-slate-500">{hint}</p>:null}</div>;
export const Input: React.FC<InputHTMLAttributes<HTMLInputElement>> = ({className='',...props}) => <input {...props} className={`min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none placeholder:text-slate-400 focus:border-amber-600 focus:ring-2 focus:ring-amber-100 ${className}`} />;
export const Select: React.FC<SelectHTMLAttributes<HTMLSelectElement>> = ({className='',...props}) => <select {...props} className={`min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 outline-none focus:border-amber-600 focus:ring-2 focus:ring-amber-100 ${className}`} />;
export const Skeleton: React.FC<{className?:string}> = ({className=''}) => <div aria-hidden="true" className={`animate-pulse rounded-xl bg-slate-200 motion-reduce:animate-none ${className}`} />;
export const EmptyState: React.FC<{title:string;description:string;action?:ReactNode}> = ({title,description,action}) => <div className="rounded-2xl border border-dashed border-slate-300 bg-slate-50 p-8 text-center"><h3 className="text-sm font-extrabold text-slate-900">{title}</h3><p className="mx-auto mt-2 max-w-md text-xs leading-5 text-slate-600">{description}</p>{action&&<div className="mt-4">{action}</div>}</div>;
export const ErrorState: React.FC<{title?:string;message:string;onRetry?:()=>void}> = ({title='Something went wrong',message,onRetry}) => <div role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 p-4"><h3 className="text-sm font-extrabold text-rose-900">{title}</h3><p className="mt-1 text-xs text-rose-800">{message}</p>{onRetry&&<Button variant="secondary" className="mt-3" onClick={onRetry}>Try again</Button>}</div>;
export const Toast: React.FC<{message:string;tone?:'success'|'error'|'info'}> = ({message,tone='info'}) => <div role={tone==='error'?'alert':'status'} aria-live="polite" className={`rounded-xl px-4 py-3 text-xs font-bold text-white shadow-lg ${tone==='success'?'bg-emerald-800':tone==='error'?'bg-rose-800':'bg-slate-900'}`}>{message}</div>;
export const Money: React.FC<{value:number|string|null|undefined;className?:string}> = ({value,className=''}) => <span className={`tabular-nums ${className}`}>{formatINR(value)}</span>;
export const PageHeader: React.FC<{eyebrow?:string;title:string;description?:string;actions?:ReactNode}> = ({eyebrow,title,description,actions}) => <header className="flex flex-wrap items-end justify-between gap-3"><div className="min-w-0">{eyebrow&&<p className="text-[10px] font-extrabold uppercase tracking-[0.16em] text-amber-700">{eyebrow}</p>}<h1 className="mt-1 text-xl font-black tracking-tight text-slate-950 sm:text-2xl">{title}</h1>{description&&<p className="mt-1 max-w-2xl text-xs leading-5 text-slate-600">{description}</p>}</div>{actions&&<div className="shrink-0">{actions}</div>}</header>;
