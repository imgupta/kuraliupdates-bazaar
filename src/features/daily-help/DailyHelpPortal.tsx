import React from 'react';
import { Button } from '../../shared/ui';
import {
  BadgeCheck, CalendarClock, CheckCircle2, Clock3, IndianRupee, MapPin,
  Navigation, Phone, Power, RefreshCw, ShieldCheck, Timer, Wallet, XCircle, KeyRound
} from 'lucide-react';
import { useDailyHelpProviderOperations } from './useDailyHelpProviderOperations';

const formatDuration = (seconds: number) => {
  const safe = Math.max(0, seconds);
  const h = Math.floor(safe / 3600);
  const m = Math.floor((safe % 3600) / 60);
  const s = safe % 60;
  return h > 0
    ? `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
    : `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
};

const statusLabel: Record<string, string> = {
  PROFESSIONAL_ASSIGNED: 'Assigned',
  ARRIVING: 'On the way',
  READY_TO_START: 'At customer location',
  IN_PROGRESS: 'Service in progress',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
  CANCELLED_BY_BUYER: 'Cancelled by buyer',
};

export const DailyHelpProfessionalDashboard: React.FC = () => {
  const {
    professional, earnings, availableJobs, jobs, readWarning, loading, profileError, refreshing, setRefreshing, load, otpInputs, setOtpInputs, completionOtpInputs, setCompletionOtpInputs, overrideReasons, setOverrideReasons, now,
    slotDate, setSlotDate, slotStart, setSlotStart, slotEnd, setSlotEnd, mySlots, slotBusy, retrySlots,
    registrationName, setRegistrationName,
    registrationWardNumber, setRegistrationWardNumber, registering, activeJobs,
    register, toggleAvailability, advance, start, complete, bookingActions, openNavigation, createSlot, cancelSlot,
  } = useDailyHelpProviderOperations();

  const refreshDashboard = () => {
    setRefreshing(true);
    void load(true).finally(() => setRefreshing(false));
  };

  if (loading) {
    return <div role="status" className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">Loading Daily Help professional workspace...</div>;
  }

  if (profileError) {
    return (
      <section className="mx-auto max-w-xl space-y-4 rounded-2xl border bg-white p-5 text-center">
        <div role="alert">
          <h1 className="text-lg font-bold text-slate-900">Could not verify your Daily Help profile</h1>
          <p className="mt-2 text-sm text-slate-700">Check your connection and make sure you’re signed in, then try again.</p>
        </div>
        <Button type="button" onClick={() => void load()}>Try again</Button>
      </section>
    );
  }

  if (!professional) {
    return (
      <div className="max-w-xl mx-auto bg-white rounded-3xl border border-slate-200 p-6 sm:p-8 text-center shadow-sm">
        <div className="w-16 h-16 mx-auto rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center"><ShieldCheck className="w-8 h-8" /></div>
        <h1 className="text-xl font-black text-slate-900 mt-4">Become a Daily Help professional</h1>
        <p className="text-sm text-slate-500 mt-2">Enter your name and ward number. We’ll use the mobile number from your signed-in account.</p>
        <div className="mt-5 space-y-3 text-left">
          <label className="block text-xs font-bold text-slate-700">Full name
            <input value={registrationName} onChange={e => setRegistrationName(e.target.value)} autoComplete="name" className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm" required />
          </label>
          <p className="text-xs text-slate-500">Mobile: linked to your signed-in account</p>
          <label className="block text-xs font-bold text-slate-700">Ward number
            <input value={registrationWardNumber} onChange={e => setRegistrationWardNumber(e.target.value)} placeholder="Enter your ward number" className="mt-1 w-full rounded-xl border border-slate-200 px-3 py-2.5 text-sm" required />
          </label>
        </div>
        <button onClick={register} disabled={registering} className="mt-5 px-5 py-3 rounded-xl bg-slate-900 text-white text-sm font-black cursor-pointer disabled:opacity-60">{registering ? 'Creating profile…' : 'Create Professional Profile'}</button>
      </div>
    );
  }

  if (!professional.verified) {
    return (
      <div className="max-w-xl mx-auto bg-white rounded-3xl border border-amber-200 p-6 sm:p-8 text-center shadow-sm">
        <div className="w-16 h-16 mx-auto rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center"><ShieldCheck className="w-8 h-8" /></div>
        <h1 className="text-xl font-black text-slate-900 mt-4">Application submitted</h1>
        <p className="text-sm text-slate-600 mt-2">Your Daily Help profile is waiting for admin verification. You can go online and receive jobs after approval.</p>
        <p className="text-xs text-slate-500 mt-4">{professional.fullName} · {professional.currentLocality}</p>
        <button onClick={() => { setRefreshing(true); void load(true).finally(() => setRefreshing(false)); }} disabled={refreshing} className="mt-5 px-5 py-2.5 rounded-xl bg-slate-900 text-white text-sm font-bold disabled:opacity-60">{refreshing ? "Checking…" : "Check approval status"}</button>
      </div>
    );
  }

  return (
    <div className="space-y-5 pb-12">
      <section className="bg-gradient-to-br from-slate-900 via-slate-800 to-amber-900 rounded-3xl p-5 sm:p-7 text-white shadow-lg">
        <div className="flex flex-col sm:flex-row sm:items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <div className="w-11 h-11 rounded-xl bg-white/10 flex items-center justify-center"><ShieldCheck className="w-6 h-6 text-amber-300" /></div>
              <div>
                <h1 className="text-xl font-black">{professional.fullName}</h1>
                <p className="text-xs text-slate-300 flex items-center gap-1"><BadgeCheck className="w-3.5 h-3.5 text-emerald-300" /> Approved Daily Help professional</p>
              </div>
            </div>
            <div className="mt-3 text-xs text-slate-300">★ {professional.rating} ({professional.reviewCount} reviews) · {professional.currentLocality}</div>
          </div>
          <button onClick={toggleAvailability} disabled={refreshing} className={`px-4 py-2.5 rounded-xl text-xs font-black flex items-center justify-center gap-2 cursor-pointer ${professional.status === 'AVAILABLE' ? 'bg-emerald-500 text-white' : 'bg-white/10 text-white border border-white/20'}`}>
            <Power className="w-4 h-4" /> {professional.status === 'AVAILABLE' ? 'Available' : 'Go Available'}
          </button>
        </div>
        {earnings ? (
          <div className="mt-6 border-t border-white/10 pt-5">
            <h2 className="text-sm font-bold">Completed booking estimates</h2>
            <p className="mt-1 text-xs text-slate-300">Before commission. Payout status unavailable.</p>
            <div className="mt-3 grid grid-cols-3 gap-2 [overflow-wrap:anywhere]">
              <div><p className="text-xs text-slate-300">Today</p><p className="text-lg font-black">₹{earnings.today}</p></div>
              <div><p className="text-xs text-slate-300">Lifetime</p><p className="text-lg font-black">₹{earnings.lifetime}</p></div>
              <div><p className="text-xs text-slate-300">Completed</p><p className="text-lg font-black">{earnings.completedBookings}</p></div>
            </div>
          </div>
        ) : <p className="mt-4 text-sm">Booking estimates and completed count unavailable.</p>}
        {readWarning && (
          <div className="mt-4 rounded-xl bg-amber-50 p-3 text-sm text-amber-950">
            <p role="alert">{readWarning}</p>
            {!jobs && <p>Active bookings and history could not be verified.</p>}
            <button type="button" disabled={refreshing} onClick={refreshDashboard}
              className="mt-2 min-h-11 rounded-xl bg-slate-900 px-4 font-bold text-white">
              {refreshing ? 'Checking…' : 'Retry dashboard'}
            </button>
          </div>
        )}
      </section>

      <section className="bg-white border border-slate-200 rounded-2xl p-4 sm:p-5">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 className="text-sm font-black uppercase tracking-wide text-slate-800">My Availability Windows</h2>
            <p className="text-xs text-slate-500 mt-1">Set one continuous availability window. Buyers can choose different, non-overlapping booking times within it.</p>
          </div>
          <CalendarClock className="w-5 h-5 text-amber-600" />
        </div>
        <div className="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-2">
          <label className="text-[11px] font-bold text-slate-700">Date
            <input disabled={slotBusy} type="date" min={new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())} value={slotDate} onChange={e => setSlotDate(e.target.value)} className="mt-1 w-full border border-slate-200 rounded-xl px-3 py-2.5" />
          </label>
          <label className="text-[11px] font-bold text-slate-700">Start
            <input disabled={slotBusy} type="time" value={slotStart} onChange={e => setSlotStart(e.target.value)} className="mt-1 w-full border border-slate-200 rounded-xl px-3 py-2.5" />
          </label>
          <label className="text-[11px] font-bold text-slate-700">End
            <input disabled={slotBusy} type="time" value={slotEnd} onChange={e => setSlotEnd(e.target.value)} className="mt-1 w-full border border-slate-200 rounded-xl px-3 py-2.5" />
          </label>
        </div>
        <button
          disabled={!mySlots || slotBusy}
          onClick={() => void createSlot()}
          className="mt-3 min-h-11 disabled:opacity-50 px-4 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-black cursor-pointer"
        >Add Availability Window</button>

        <div className="mt-4 space-y-2">
          {!slotDate ? <p role="status">Choose a date to check availability.</p>
            : slotBusy || mySlots === undefined ? <p role="status">{slotBusy ? 'Saving availability…' : 'Checking availability…'}</p>
            : mySlots === null ? (
              <div role="alert" className="rounded-xl bg-amber-50 p-3 text-sm text-amber-950">
                <p>Could not verify availability for this date. Check the list before making changes.</p>
                <button type="button" className="mt-2 min-h-11 rounded-xl bg-slate-900 px-4 font-bold text-white" onClick={retrySlots}>Retry availability</button>
              </div>
            ) : mySlots.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-300 p-5 text-center text-xs text-slate-500">No slots added for this date.</div>
          ) : mySlots.map(slot => (
            <div key={slot.slotId} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 p-3">
              <div>
                <p className="text-xs font-black text-slate-900">{slot.startTime.slice(0,5)} - {slot.endTime.slice(0,5)}</p>
                <p className="text-[10px] text-slate-500">{slot.status === 'BOOKED' ? 'Booked' : slot.status === 'AVAILABLE' ? 'Available to customers' : 'Cancelled'}</p>
              </div>
              {slot.status === 'AVAILABLE' && (
                <button
                  onClick={() => void cancelSlot(slot.slotId)}
                  className="min-h-11 px-3 py-1.5 rounded-lg bg-rose-50 text-rose-700 text-xs font-black cursor-pointer"
                >Remove</button>
              )}
            </div>
          ))}
        </div>
      </section>

      {activeJobs.length > 0 && (
        <section>
          <div className="flex items-center justify-between mb-3"><h2 className="text-sm font-black uppercase tracking-wide text-slate-800">Active Jobs</h2><span className="text-xs text-emerald-700 font-bold">{activeJobs.length} active</span></div>
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {activeJobs.map(job => {
              const elapsedRaw = job.serviceStartedAt ? Math.floor((now - new Date(job.serviceStartedAt).getTime()) / 1000) : 0;
              const bookedSeconds = Math.max(0, Math.round(Number(job.requestedHours || 0) * 3600));
              const elapsed = Math.min(Math.max(0, elapsedRaw), bookedSeconds);
              return (
                <article key={job.id} className="bg-white border-2 border-amber-300 rounded-3xl p-5 shadow-sm space-y-4">
                  <div className="flex justify-between gap-3">
                    <div><p className="font-mono text-[10px] font-black text-amber-700">{job.id}</p><h3 className="font-black text-slate-900 mt-1">{job.serviceName}</h3><p className="text-xs text-slate-500">{job.requestedHours} hr · ₹{job.hourlyRate}/hr · {statusLabel[job.status]}</p></div>
                    <CalendarClock className="w-5 h-5 text-slate-400" />
                  </div>
                  <div className="rounded-2xl bg-slate-50 p-3 text-xs space-y-2">
                    <div className="font-bold text-slate-800">{job.buyerName}</div>
                    <div className="flex items-start gap-2 text-slate-600"><MapPin className="w-4 h-4 shrink-0" />{job.address}</div>
                    <div className="flex items-center gap-2 text-slate-600"><Phone className="w-4 h-4" />{job.buyerPhone}</div>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <button onClick={() => openNavigation(job.address)} className="px-3 py-2 rounded-xl bg-slate-100 text-slate-800 text-[11px] font-black flex items-center gap-1.5 cursor-pointer"><Navigation className="w-4 h-4" /> Navigate</button>
                    {job.status === 'PROFESSIONAL_ASSIGNED' && <button disabled={bookingActions.has(job.id)} aria-busy={bookingActions.has(job.id)} onClick={() => advance(job.id, 'ARRIVING')} className="min-h-11 disabled:opacity-60 px-3 py-2 rounded-xl bg-blue-600 text-white text-[11px] font-black cursor-pointer">{bookingActions.has(job.id) ? 'Saving…' : "I'm on the way"}</button>}
                    {job.status === 'ARRIVING' && <button disabled={bookingActions.has(job.id)} aria-busy={bookingActions.has(job.id)} onClick={() => advance(job.id, 'READY_TO_START')} className="min-h-11 disabled:opacity-60 px-3 py-2 rounded-xl bg-amber-600 text-white text-[11px] font-black cursor-pointer">{bookingActions.has(job.id) ? 'Saving…' : "I've arrived"}</button>}
                  </div>

                  {job.status === 'READY_TO_START' && (
                    <div className="rounded-2xl border border-amber-200 bg-amber-50 p-4">
                      <p className="text-[10px] uppercase font-black tracking-wide text-amber-800">Customer OTP</p>
                      <div className="flex gap-2 mt-2">
                        <div className="relative flex-1"><KeyRound className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-slate-400" /><input aria-label="Customer start OTP" disabled={bookingActions.has(job.id)} value={otpInputs[job.id] || ''} onChange={e => setOtpInputs(p => ({...p, [job.id]: e.target.value.replace(/\D/g, '').slice(0,4)}))} maxLength={4} inputMode="numeric" placeholder="4-digit OTP" className="w-full pl-9 pr-3 py-2.5 rounded-xl border border-slate-200 bg-white text-center font-mono font-black" /></div>
                        <button disabled={bookingActions.has(job.id)} onClick={() => start(job)} className="min-h-11 disabled:opacity-60 px-4 rounded-xl bg-emerald-600 text-white text-xs font-black cursor-pointer">Start Timer</button>
                      </div>
                      {bookingActions.get(job.id) === 'start' && <p role="status">Checking service start…</p>}
                      <p className="text-[10px] text-amber-800 mt-2">Only enter the OTP provided by the customer after you have arrived.</p>
                    </div>
                  )}

                  {job.status === 'IN_PROGRESS' && (
                    <div className="rounded-2xl bg-slate-900 text-white p-4">
                      <div className="flex items-center justify-center gap-2 text-emerald-300 text-[10px] font-black uppercase"><Timer className="w-4 h-4" /> Service Timer</div>
                      <div className="text-4xl font-mono font-black mt-1 text-center">{formatDuration(elapsed)}</div>
                      <p className="text-[10px] text-slate-300 mt-1 text-center">Timer starts after start OTP and is capped at the booked {job.requestedHours} hour duration.</p>
                      {elapsedRaw >= bookedSeconds && <p className="mt-2 rounded-lg bg-amber-400/15 p-2 text-[10px] text-amber-200 text-center">Booked duration reached. Job remains open until customer OTP or audited override is submitted.</p>}
                      <label className="block mt-3 text-[11px] font-bold text-slate-200">Customer completion OTP
                        <input disabled={bookingActions.has(job.id)} value={completionOtpInputs[job.id] || ''} onChange={e => setCompletionOtpInputs(p => ({...p, [job.id]: e.target.value.replace(/\D/g, '').slice(0,4)}))} maxLength={4} inputMode="numeric" placeholder="4-digit end OTP" className="mt-1 w-full rounded-xl border border-slate-600 bg-white px-3 py-2.5 text-center font-mono font-black text-slate-900" />
                      </label>
                      <button disabled={bookingActions.has(job.id)} onClick={() => complete(job)} className="min-h-11 disabled:opacity-60 mt-2 w-full px-4 py-2.5 rounded-xl bg-emerald-500 text-white text-xs font-black cursor-pointer flex items-center justify-center gap-1.5"><CheckCircle2 className="w-4 h-4" /> Verify OTP & Complete</button>
                      {bookingActions.get(job.id) === 'complete' && <p role="status" className="mt-2 text-sm">Checking completion…</p>}
                      <details className="mt-3 rounded-xl border border-white/15 p-3">
                        <summary className="cursor-pointer text-[11px] font-bold text-amber-200">Customer cannot provide OTP? Use rare override</summary>
                        <p className="mt-2 text-[10px] text-slate-300">Use only when the customer is genuinely unable to share the code. Your reason and identity are permanently recorded.</p>
                        <textarea aria-label="Reason for override" disabled={bookingActions.has(job.id)} value={overrideReasons[job.id] || ''} onChange={e => setOverrideReasons(p => ({...p, [job.id]: e.target.value.slice(0,1000)}))} rows={3} maxLength={1000} placeholder="Explain why the customer completion OTP is unavailable (minimum 10 characters)" className="mt-2 w-full rounded-lg bg-white p-2 text-xs text-slate-900" />
                        <button disabled={bookingActions.has(job.id)} onClick={() => complete(job, true)} className="min-h-11 disabled:opacity-60 mt-2 w-full rounded-lg bg-amber-500 px-3 py-2 text-xs font-black text-slate-950">Complete with reasoned override</button>
                      </details>
                    </div>
                  )}
                </article>
              );
            })}
          </div>
        </section>
      )}

      <section>
        <div className="flex items-center justify-between mb-3"><h2 className="text-sm font-black uppercase tracking-wide text-slate-800">Available Jobs</h2><button disabled={refreshing} onClick={refreshDashboard} className="min-h-11 px-2 text-xs font-bold text-slate-700 flex items-center gap-1 cursor-pointer"><RefreshCw className={`w-3.5 h-3.5 ${refreshing ? 'motion-safe:animate-spin' : ''}`} /> Refresh</button></div>
        {professional.status !== 'AVAILABLE' ? (
          <div className="bg-white border border-slate-200 rounded-2xl p-7 text-center"><Power className="w-7 h-7 mx-auto text-slate-300" /><p className="font-bold text-slate-700 mt-2">You are offline</p><p className="text-xs text-slate-500 mt-1">Go available to receive nearby Daily Help jobs.</p></div>
        ) : !availableJobs ? (
          <p className="rounded-xl bg-amber-50 p-4 text-sm text-amber-950">Nearby jobs unavailable. Refresh to check again.</p>
        ) : availableJobs.length === 0 ? (
          <div className="bg-white border border-slate-200 rounded-2xl p-7 text-center"><Clock3 className="w-7 h-7 mx-auto text-slate-300" /><p className="font-bold text-slate-700 mt-2">No nearby jobs right now</p><p className="text-xs text-slate-500 mt-1">We will keep checking for jobs in {professional.currentLocality}.</p></div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {availableJobs.map(job => (
              <article key={job.id} className="bg-white border border-slate-200 rounded-2xl p-4 hover:border-amber-300 transition-colors">
                <div className="flex justify-between gap-3"><div><p className="text-[10px] uppercase font-black text-amber-700">{job.serviceName}</p><h3 className="font-black mt-1">{job.locality}</h3></div><div className="text-right"><p className="text-xs text-slate-600">Booking estimate</p><span className="font-black text-slate-900">₹{job.estimatedTotal}</span></div></div>
                <p className="text-xs text-slate-500 mt-2 flex gap-1.5">Contact details and address appear after you accept.</p>
                <div className="mt-3 flex justify-between items-center"><span className="text-[11px] font-bold text-slate-500">{job.requestedHours} hr · {new Date(job.scheduledStart).toLocaleString()}</span><button disabled={bookingActions.has(job.id)} aria-busy={bookingActions.has(job.id)} onClick={() => advance(job.id, 'PROFESSIONAL_ASSIGNED')} className="min-h-11 shrink-0 px-3 py-2 rounded-xl bg-slate-900 text-white text-[11px] font-black cursor-pointer">{bookingActions.has(job.id) ? 'Accepting…' : "Accept Job"}</button></div>
              </article>
            ))}
          </div>
        )}
      </section>

      <section>
        <div className="flex items-center gap-2 mb-3"><Wallet className="w-4 h-4 text-amber-700" /><h2 className="text-sm font-black uppercase tracking-wide text-slate-800">Booking History</h2></div>
        <div className="bg-white border border-slate-200 rounded-2xl overflow-hidden">
          {!jobs ? <p className="p-4 text-sm">Booking history unavailable.</p> : jobs.length === 0 ? <p className="p-6 text-center text-xs text-slate-500">No bookings yet.</p> : jobs.map(job => (
            <div key={job.id} className="p-4 border-b last:border-b-0 border-slate-100 flex flex-wrap items-center justify-between gap-3">
              <div><p className="font-mono text-[10px] text-slate-400">{job.id}</p><p className="font-bold text-sm">{job.serviceName} · {job.buyerName}</p><p className="text-[11px] text-slate-500">{new Date(job.scheduledStart).toLocaleString()} · <span>{statusLabel[job.status] || job.status}</span></p></div>
              <div className="text-right">
                <p className="text-xs text-slate-600">Booking estimate</p>
                <p className="font-black text-slate-900">₹{job.estimatedTotal}</p>
              </div>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
};
