import { useEffect, useMemo, useRef, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { dailyHelpProviderApi, ProviderReadError, type AvailableHelpJob } from '../../services/domains/dailyHelpProviderApi';
import type { DailyHelpBooking, DailyHelpProfessional, DailyHelpProfessionalEarnings, DailyHelpSlot } from '../../types';

const indiaDateString = (date = new Date()) => new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(date);

type Progress = 'PROFESSIONAL_ASSIGNED' | 'ARRIVING' | 'READY_TO_START';
type BookingActions = Map<string, Progress | 'start' | 'complete'>;

const TERMINAL_STATUSES = new Set<DailyHelpBooking['status']>(['CANCELLED', 'CANCELLED_BY_BUYER', 'COMPLETED']);
const ACTIVE_STATUSES = ['PROFESSIONAL_ASSIGNED', 'ARRIVING', 'READY_TO_START', 'IN_PROGRESS'];

export const useDailyHelpProviderOperations = () => {
  const { user, showToast } = useApp();
  const [professional, setProfessional] = useState<DailyHelpProfessional | null>(null);
  const [earnings, setEarnings] = useState<DailyHelpProfessionalEarnings | null>(null);
  const [availableJobs, setAvailableJobs] = useState<AvailableHelpJob[] | null>(null);
  const [jobs, setJobs] = useState<DailyHelpBooking[] | null>(null);
  const [readWarning, setReadWarning] = useState('');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [otpInputs, setOtpInputs] = useState<Record<string, string>>({});
  const [completionOtpInputs, setCompletionOtpInputs] = useState<Record<string, string>>({});
  const [overrideReasons, setOverrideReasons] = useState<Record<string, string>>({});
  const [now, setNow] = useState(Date.now());
  const [slotDate, selectDate] = useState(indiaDateString());
  const [slotStart, setSlotStart] = useState('09:00');
  const [slotEnd, setSlotEnd] = useState('11:00');
  const providerId = professional?.professionalId;
  const [revision, setRevision] = useState(0);
  const [slotResult, setSlotResult] = useState<{ key: string; rows: DailyHelpSlot[] | null }>();
  const slotKey = JSON.stringify([providerId, slotDate, revision]);
  const mySlots = slotResult?.key === slotKey ? slotResult.rows : undefined;
  const retrySlots = () => setRevision(value => value + 1);
  const setSlotDate = (date: string) => { selectDate(date); retrySlots(); };
  const writing = useRef(false);
  const [slotBusy, setSlotBusy] = useState(false);
  const [registrationName, setRegistrationName] = useState(user.name || '');
  const [registrationWardNumber, setRegistrationWardNumber] = useState('');
  const [registering, setRegistering] = useState(false);

  const [profileError, setProfileError] = useState(false);
  // Keep terminal confirmations across lagging history reads within this session.
  // Keep only status, never contact details from a claim response.
  const progress = useRef(new Map<string, { status: DailyHelpBooking['status']; local: boolean }>());
  const startedAt = useRef(new Map<string, string>());
  const confirmed = useRef(new Set<string>());
  const inFlight = useRef<BookingActions>(new Map());
  const [bookingActions, setBookingActions] = useState<BookingActions>(new Map());
  const generation = useRef(0);
  const pending = useRef(false);
  const load = async (silent = false) => {
    const request = ++generation.current;
    pending.current = true;
    if (!silent) setLoading(true);
    try {
      if (!user.phone) throw new Error('Missing signed-in phone');
      const profile = await dailyHelpProviderApi.getDailyHelpProfessionalByPhone(user.phone);
      if (request !== generation.current) return;
      if (!profile) {
        setProfessional(null);
        setProfileError(false);
        return;
      }
      const [nextJobs, history, money] = await Promise.allSettled([
        dailyHelpProviderApi.getDailyHelpProfessionalAvailableJobs(profile.professionalId),
        dailyHelpProviderApi.getDailyHelpProfessionalJobs(profile.professionalId),
        dailyHelpProviderApi.getDailyHelpProfessionalEarnings(profile.professionalId),
      ]);
      if (request !== generation.current) return;
      setProfessional(profile);
      // Prune ordinary observations only. Missing rows cannot reopen terminal jobs.
      if (history.status === 'fulfilled') {
        const seen = new Set(history.value.map(job => JSON.stringify([profile.professionalId, job.id])));
        for (const [key, entry] of progress.current) {
          if (!entry.local && !seen.has(key) && !TERMINAL_STATUSES.has(entry.status) && !confirmed.current.has(key)) {
            progress.current.delete(key);
          }
        }
      }
      setJobs(history.status === 'fulfilled' ? history.value.map(job => {
        const key = JSON.stringify([profile.professionalId, job.id]);
        const previous = progress.current.get(key)?.status;
        if (previous && ACTIVE_STATUSES.includes(job.status) &&
            (TERMINAL_STATUSES.has(previous) ||
              ACTIVE_STATUSES.indexOf(previous) > ACTIVE_STATUSES.indexOf(job.status))) {
          job = { ...job, status: previous };
        }
        progress.current.set(key, {
          status: job.status,
          local: progress.current.get(key)?.local || inFlight.current.get(job.id) === 'PROFESSIONAL_ASSIGNED',
        });
        if (job.status === 'COMPLETED') confirmed.current.add(key);
        if (confirmed.current.has(key) && ACTIVE_STATUSES.includes(job.status)) {
          return { ...job, status: 'COMPLETED' as const };
        }
        // A lagging pre-start read must not reopen an already consumed OTP.
        if (job.status === 'IN_PROGRESS' && job.serviceStartedAt && Number.isFinite(Date.parse(job.serviceStartedAt))) {
          startedAt.current.set(key, job.serviceStartedAt);
          return job;
        }
        const startTime = startedAt.current.get(key);
        if (startTime && ACTIVE_STATUSES.includes(job.status)) {
          return { ...job, status: 'IN_PROGRESS' as const, serviceStartedAt: startTime };
        }
        return job;
      }) : null);
      setAvailableJobs(nextJobs.status === 'fulfilled' ? nextJobs.value.filter(job =>
        !progress.current.has(JSON.stringify([profile.professionalId, job.id]))) : null);
      setEarnings(money.status === 'fulfilled' ? money.value : null);
      const failures = [nextJobs, history, money].flatMap(result =>
        result.status === 'rejected' ? [result.reason instanceof ProviderReadError ? result.reason.status : 0] : []);
      setReadWarning(failures.includes(401) ? 'Sign in again to refresh your workspace.'
        : failures.includes(403) ? 'Access denied for part of your workspace. Check your active role.'
        : failures.length ? 'Some information is unavailable. Check your connection and retry.' : '');
      setProfileError(false);
    } catch {
      if (request === generation.current) setProfileError(true);
    } finally {
      if (request === generation.current) {
        pending.current = false;
        setLoading(false);
      }
    }
  };

  useEffect(() => {
    void load();
    setBookingActions(new Map());
    return () => {
      generation.current++;
      confirmed.current.clear();
      progress.current.clear();
      startedAt.current.clear();
      inFlight.current = new Map();
    };
  }, [user.phone]);

  useEffect(() => {
    if (!providerId || !slotDate) return;
    let cancelled = false;
    dailyHelpProviderApi.getDailyHelpProfessionalSlots(providerId, slotDate).then(
      rows => { if (!cancelled) setSlotResult({ key: slotKey, rows }); },
      () => { if (!cancelled) setSlotResult({ key: slotKey, rows: null }); },
    );
    return () => { cancelled = true; };
  }, [providerId, slotDate, slotKey]);

  useEffect(() => {
    if (!professional?.professionalId) return;
    const interval = window.setInterval(() => { if (!pending.current) void load(true); }, 10000);
    return () => window.clearInterval(interval);
  }, [professional?.professionalId, user.phone]);

  useEffect(() => {
    const hasRunningTimer = () => jobs?.some(j =>
      j.status === 'IN_PROGRESS' && j.serviceStartedAt &&
      Date.now() < new Date(j.serviceStartedAt).getTime() + Math.max(0, Number(j.requestedHours || 0)) * 3600000
    );
    if (!hasRunningTimer()) return;
    const interval = window.setInterval(() => {
      setNow(Date.now());
      if (!hasRunningTimer()) window.clearInterval(interval);
    }, 1000);
    return () => window.clearInterval(interval);
  }, [jobs]);

  const activeJobs = useMemo(
    () => (jobs ?? []).filter(j => ACTIVE_STATUSES.includes(j.status)),
    [jobs]
  );

  const register = async () => {
    const name = registrationName.trim();
    const locality = user.locality?.trim() || 'Kurali';
    const wardNumber = registrationWardNumber.trim();
    const phone = user.phone?.trim() || '';
    if (!name || !phone || !wardNumber) {
      showToast('Enter your full name and ward number. Your signed-in mobile number is required.', 'error');
      return;
    }
    setRegistering(true);
    try {
      const created = await dailyHelpProviderApi.registerDailyHelpProfessional({ name, phone, locality, wardNumber });
      if (!created) {
        showToast('Profile was not created. Check your signed-in mobile number and try again.', 'error');
        return;
      }
      setProfessional(created);
      showToast('Professional profile created successfully.', 'success');
      await load(true);
    } catch (error: any) {
      showToast(error?.message || 'Unable to create Daily Help professional profile.', 'error');
    } finally {
      setRegistering(false);
    }
  };

  const toggleAvailability = async () => {
    if (!professional) return;
    setRefreshing(true);
    const next = professional.status === 'AVAILABLE' ? 'OFFLINE' : 'AVAILABLE';
    const updated = await dailyHelpProviderApi.updateDailyHelpProfessionalAvailability(
      professional.professionalId,
      next,
      professional.currentLocality
    );
    setRefreshing(false);
    if (!updated) {
      showToast('Unable to update availability.', 'error');
      return;
    }
    setProfessional(updated);
    showToast(next === 'AVAILABLE' ? 'You are now available for Daily Help jobs.' : 'You are now offline.', 'success');
    await load(true);
  };

  const advance = async (id: string, status: Progress) => {
    const requests = inFlight.current;
    const key = JSON.stringify([providerId, id]);
    const previous = progress.current.get(key)?.status;
    const claim = status === 'PROFESSIONAL_ASSIGNED';
    if (!providerId || requests.has(id) || confirmed.current.has(key) || startedAt.current.has(key)) return;
    if (claim) {
      if (previous || professional?.status !== 'AVAILABLE' || !availableJobs?.some(job => job.id === id)) return;
    } else if (previous !== (status === 'ARRIVING' ? 'PROFESSIONAL_ASSIGNED' : 'ARRIVING')) return;
    requests.set(id, status);
    setBookingActions(new Map(requests));
    try {
      const result = claim
        ? await dailyHelpProviderApi.acceptDailyHelpJob(providerId, id)
        : await dailyHelpProviderApi.updateDailyHelpBookingStatus(id, providerId, status);
      if (requests !== inFlight.current) return;
      const current = progress.current.get(key)?.status;
      if (result?.id === id && result.professionalId === providerId && result.status === status &&
          (current === previous || current === status)) {
        progress.current.set(key, { status, local: true });
        if (claim) setAvailableJobs(rows => rows?.filter(row => row.id !== id) ?? null);
        else setJobs(rows => rows?.map(row => row.id === id && row.professionalId === providerId &&
          row.status === previous ? { ...row, status } : row) ?? null);
        showToast(claim ? 'Job accepted. Refresh if details are delayed.'
          : status === 'ARRIVING' ? 'On the way status saved.' : 'Arrival marked. Ask the customer for the OTP.', 'success');
      } else {
        showToast('Update not confirmed. Check the refreshed jobs before retrying.', 'error');
      }
      await load(true);
    } finally {
      requests.delete(id);
      if (requests === inFlight.current) setBookingActions(new Map(requests));
    }
  };

  const start = async (booking: DailyHelpBooking) => {
    const requests = inFlight.current;
    const key = JSON.stringify([providerId, booking.id]);
    if (!providerId || booking.professionalId !== providerId || booking.status !== 'READY_TO_START' ||
        requests.has(booking.id) || confirmed.current.has(key) || startedAt.current.has(key)) return;
    const otp = (otpInputs[booking.id] || '').replace(/\D/g, '');
    if (otp.length !== 4) {
      showToast('Enter the 4-digit customer OTP.', 'error');
      return;
    }
    requests.set(booking.id, 'start');
    setBookingActions(new Map(requests));
    try {
      const result = await dailyHelpProviderApi.startDailyHelpBooking(booking.id, providerId, otp);
      if (requests !== inFlight.current || confirmed.current.has(key)) return;
      const timestamp = result?.serviceStartedAt;
      if (result?.id === booking.id && result.professionalId === providerId && result.status === 'IN_PROGRESS' &&
          typeof timestamp === 'string' && Number.isFinite(Date.parse(timestamp))) {
        startedAt.current.set(key, timestamp);
        setNow(Date.now());
        setJobs(rows => rows?.map(row => row.id === booking.id && row.professionalId === providerId &&
          row.status === 'READY_TO_START' ? { ...row, status: 'IN_PROGRESS' as const, serviceStartedAt: timestamp } : row) ?? null);
        setOtpInputs(prev => ({ ...prev, [booking.id]: '' }));
        showToast('Service start confirmed.', 'success');
      } else {
        showToast('Start not confirmed. Check booking status and the customer OTP before retrying.', 'error');
      }
      await load(true);
    } finally {
      requests.delete(booking.id);
      if (requests === inFlight.current) setBookingActions(new Map(requests));
    }
  };

  const complete = async (booking: DailyHelpBooking, useOverride = false) => {
    const requests = inFlight.current;
    const key = JSON.stringify([providerId, booking.id]);
    if (!providerId || booking.professionalId !== providerId || booking.status !== 'IN_PROGRESS' ||
        requests.has(booking.id) || confirmed.current.has(key)) return;
    const otp = (completionOtpInputs[booking.id] || '').replace(/\D/g, '');
    const overrideReason = (overrideReasons[booking.id] || '').trim();
    if (!useOverride && otp.length !== 4) {
      showToast('Enter the 4-digit customer completion OTP.', 'error');
      return;
    }
    if (useOverride && overrideReason.length < 10) {
      showToast('Enter at least 10 characters explaining why the customer OTP is unavailable.', 'error');
      return;
    }
    requests.set(booking.id, 'complete');
    setBookingActions(new Map(requests));
    try {
      const result = await dailyHelpProviderApi.completeDailyHelpBooking(
        booking.id, providerId, useOverride ? { overrideReason } : { otp }
      );
      if (requests !== inFlight.current) return;
      if (result?.id === booking.id && result.professionalId === providerId && result.status === 'COMPLETED') {
        confirmed.current.add(key);
        setJobs(rows => rows?.map(row => row.id === booking.id && row.professionalId === providerId
          ? { ...row, status: 'COMPLETED' as const } : row) ?? null);
        setCompletionOtpInputs(prev => ({ ...prev, [booking.id]: '' }));
        setOverrideReasons(prev => ({ ...prev, [booking.id]: '' }));
        showToast(useOverride ? 'Service completed with audited OTP override.' : 'Customer OTP verified. Service completed.', 'success');
      } else {
        showToast('Completion not confirmed. Check the booking status before retrying.', 'error');
      }
      await load(true);
    } finally {
      requests.delete(booking.id);
      if (requests === inFlight.current) setBookingActions(new Map(requests));
    }
  };

  const openNavigation = (address: string) => {
    window.open(`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(address)}`, '_blank', 'noopener,noreferrer');
  };

  const changeSlot = async (slotId?: string) => {
    if (!providerId || !mySlots || writing.current) return;
    if (slotId && !mySlots.some(row => row.slotId === slotId && row.status === 'AVAILABLE')) return;
    if (!slotId && slotEnd <= slotStart) {
      showToast('End time must be later than start time.', 'error');
      return;
    }
    writing.current = true;
    setSlotBusy(true);
    try {
      const result = slotId
        ? await dailyHelpProviderApi.cancelDailyHelpProfessionalSlot(providerId, slotId)
        : await dailyHelpProviderApi.createDailyHelpProfessionalSlot(providerId, slotDate, slotStart, slotEnd);
      if (!result?.slotId || result.professionalId !== providerId || result.slotDate !== slotDate ||
          (slotId ? result.slotId !== slotId || result.status !== 'CANCELLED' : result.status !== 'AVAILABLE')) {
        throw new Error('Availability change unconfirmed. Check the refreshed date before retrying.');
      }
      showToast(slotId ? 'Availability slot removed.' : 'Availability window added. Buyers can book available time within it.', 'success');
    } catch (error: unknown) {
      showToast(error instanceof Error ? error.message : 'Unable to confirm availability.', 'error');
    } finally {
      retrySlots();
      writing.current = false;
      setSlotBusy(false);
    }
  };
  const createSlot = () => changeSlot();
  const cancelSlot = (slotId: string) => changeSlot(slotId);

  return {
    professional, earnings, availableJobs, jobs, readWarning, loading, profileError, refreshing, setRefreshing, otpInputs, setOtpInputs, completionOtpInputs, setCompletionOtpInputs, overrideReasons, setOverrideReasons, now,
    slotDate, setSlotDate, slotStart, setSlotStart, slotEnd, setSlotEnd, mySlots, slotBusy, retrySlots,
    registrationName, setRegistrationName,
    registrationWardNumber, setRegistrationWardNumber, registering, activeJobs,
    register, toggleAvailability, advance, start, complete, bookingActions, openNavigation, createSlot, cancelSlot, load,
  };
};
