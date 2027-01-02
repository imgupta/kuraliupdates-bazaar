import { useRef } from 'react';
import { BadgeCheck, ChevronDown, ClipboardList, FileCheck, MessagesSquare, Settings2, Users, Wallet } from 'lucide-react';
import { formatINR } from '../../shared/formatters/money';

export type AdminTask = keyof typeof labels;

const labels = {
  approvals: 'Approvals', complaints: 'Disputes', 'seller-documents': 'Documents',
  trends: 'Market demand & search trends', orders: 'Orders', fleet: 'Delivery fleet',
  'seller-management': 'Seller applications & all sellers', 'seller-leads': 'Merchant onboarding CRM',
  'seller-billing': 'Seller billing & prepaid verification', 'seller-payment-review': 'Seller payment methods & UPI verification',
  'delivery-config': 'Delivery charges & payouts', stores: 'All active stores', buyers: 'Buyers',
  'daily-helpers': 'Daily Help helpers', 'daily-help': 'Daily Help services', directory: 'User & role IDs',
  accounts: 'Accounts & permissions', 'return-policies': 'Category return policies',
  'seller-area-config': 'Seller registration radius', 'registration-otp-config': 'Seller registration OTP controls',
  'india-compliance': 'Seller compliance settings', diagnostics: 'Diagnostics',
};

const groups = [
  { title: 'Orders & delivery', section: 'Marketplace & Merchants', icon: ClipboardList, tasks: ['orders','fleet','daily-help'] },
  { title: 'Finance & Seller Management', icon: Wallet,
    tasks: ['seller-billing','seller-payment-review','delivery-config','seller-management','seller-leads'] },
  { title: 'People', icon: Users, tasks: ['buyers','stores','daily-helpers','directory'] },
  { title: 'Settings', icon: Settings2,
    tasks: ['accounts','return-policies','seller-area-config','registration-otp-config','india-compliance','diagnostics'] },
] as const;
const reviews = [['approvals', BadgeCheck], ['complaints', MessagesSquare], ['seller-documents', FileCheck]] as const;
const focus = 'focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[var(--ku-color-focus)]';
const press = focus + ' min-h-11 motion-safe:transition-colors hover:bg-indigo-50 active:bg-indigo-100';

type Props = {
  active: AdminTask;
  select: (task: AdminTask) => void;
  counts: Partial<Record<AdminTask, number>>;
  analytics: {totalGmv?: number; approvedStores?: number; activeDeliveryAgents?: number} | null;
};

export function AdminTasks({active, select, counts, analytics}: Props) {
  const menu = useRef<HTMLElement>(null);
  const destination = useRef<HTMLHeadingElement>(null);
  const open = (task: AdminTask) => {
    select(task);
    // Let the destination label and workspace update before moving focus.
    requestAnimationFrame(() => {
      destination.current?.focus({preventScroll:true});
      destination.current?.scrollIntoView({block:'start'});
    });
  };
  const stats = [
    ['Total GMV', Number.isFinite(analytics?.totalGmv) ? formatINR(analytics?.totalGmv) : '—'],
    ['Approved stores', Number.isFinite(analytics?.approvedStores) ? analytics?.approvedStores : '—'],
    ['Active fleet', Number.isFinite(analytics?.activeDeliveryAgents) ? analytics?.activeDeliveryAgents : '—'],
  ] as const;

  return <div className="space-y-3 text-[var(--ku-color-text-primary)]">
    <header className="rounded-2xl bg-indigo-950 p-4 text-white">
      <h1 className="text-base font-bold tracking-tight">KuraliUpdates Marketplace Control</h1>
      <dl className="mt-3 grid grid-cols-[1.3fr_1fr_1fr] gap-2 border-t border-white/20 pt-3">
        {stats.map(([name,value]) => <div key={name} className="flex min-w-0 flex-col justify-between">
          <dt className="text-[11px] leading-tight text-indigo-100">{name}</dt>
          <dd className="mt-1 break-words text-sm font-bold tabular-nums sm:text-lg">{value}</dd>
        </div>)}
      </dl>
    </header>
    <nav ref={menu} tabIndex={-1} aria-label="Admin sections" className={'scroll-mt-32 space-y-3 '+focus}>
      <h2 className="text-sm font-bold">Review queue</h2>
      <div className="grid grid-cols-3 gap-2">
        {reviews.map(([key,Icon]) => <button key={key} type="button" aria-current={active===key?'page':undefined}
          className={press+' flex flex-col items-center justify-center gap-1 rounded-xl border border-indigo-100 bg-indigo-50/50 py-3 text-xs font-semibold text-indigo-950 aria-current:border-indigo-600 sm:flex-row sm:gap-2'}
          onClick={()=>open(key)}>
          <Icon size={19} aria-hidden className="text-indigo-700" />
          {labels[key]}{key==='approvals' && !!counts.approvals && <span className="rounded-full bg-indigo-700 px-2 text-white">{counts.approvals} {counts.approvals===1?'seller':'sellers'}</span>}
        </button>)}
      </div>
      <div className="grid items-start gap-2 sm:grid-cols-2 xl:grid-cols-4">
        {groups.map(({title,icon:Icon,tasks,...group}) => <details key={title} name="admin-work" className="group rounded-xl border border-[var(--ku-color-border)] bg-[var(--ku-color-surface)]">
          <summary aria-label={'section' in group ? group.section : title} aria-labelledby={'admin-'+tasks[0]}
            className={press+' flex cursor-pointer list-none items-center gap-2 rounded-xl px-3 py-2 text-sm font-semibold [&::-webkit-details-marker]:hidden'}>
            <Icon aria-hidden size={18} className="text-indigo-700" /><span id={'admin-'+tasks[0]}>{title}</span>
            <ChevronDown aria-hidden size={16} className="ml-auto group-open:rotate-180 motion-safe:transition-transform" />
          </summary>
          <div className="border-t p-1">{tasks.map(key=><button type="button" key={key}
            className={press+' block w-full rounded-lg px-3 py-2 text-left text-sm aria-current:bg-indigo-50 aria-current:font-semibold aria-current:text-indigo-900'}
            aria-current={active===key?'page':undefined} onClick={()=>open(key)}>
            {labels[key]}{counts[key] ? ' ('+counts[key]+')' : ''}
          </button>)}</div>
        </details>)}
      </div>
      {active!=='trends' && <button type="button" onClick={()=>open('trends')} className={press+' rounded-lg px-2 text-sm font-semibold text-indigo-800'}>Back to overview</button>}
    </nav>
    <div className="flex items-center justify-between gap-3 border-t border-[var(--ku-color-border)]">
      <h2 ref={destination} tabIndex={-1} className={'scroll-mt-32 text-sm font-bold '+focus}>{labels[active]}</h2>
      <button type="button" className={press+' shrink-0 rounded-lg px-2 text-xs font-semibold text-indigo-800'} onClick={()=>{
        menu.current?.focus({preventScroll:true});
        menu.current?.scrollIntoView({block:'start'});
      }}>All tasks ↑</button>
    </div>
  </div>;
}
