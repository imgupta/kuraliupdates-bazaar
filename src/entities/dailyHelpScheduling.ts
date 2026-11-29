import type { DailyHelpSlot } from '../types';

export const formatDuration = (seconds: number): string => {
  const safe = Math.max(0, seconds);
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  const remainingSeconds = safe % 60;
  return hours > 0
    ? `${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}:${String(remainingSeconds).padStart(2, '0')}`
    : `${String(minutes).padStart(2, '0')}:${String(remainingSeconds).padStart(2, '0')}`;
};

export const indiaDateString = (date = new Date()): string => new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit',
}).format(date);

export const formatDailyHelpTime = (time: string): string => time?.slice(0, 5) || '';

export const formatDailyHelpDate = (date: string): string => new Date(`${date}T00:00:00+05:30`).toLocaleDateString('en-IN', {
  weekday: 'short', day: 'numeric', month: 'short', timeZone: 'Asia/Kolkata',
});

/** Build 15-minute start choices while excluding past times and slots too short for the requested duration. */
export const bookableStartTimes = (
  slot: DailyHelpSlot,
  durationHours: number,
  now = new Date(),
): string[] => {
  const [startHour, startMinute] = formatDailyHelpTime(slot.startTime).split(':').map(Number);
  const [endHour, endMinute] = formatDailyHelpTime(slot.endTime).split(':').map(Number);
  const windowStart = startHour * 60 + startMinute;
  const windowEnd = endHour * 60 + endMinute;
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
  }).formatToParts(now);
  const currentMinute = Number(parts.find(part => part.type === 'hour')?.value || 0) * 60
    + Number(parts.find(part => part.type === 'minute')?.value || 0);
  const today = slot.slotDate === indiaDateString(now);
  const earliest = today ? Math.max(windowStart, currentMinute) : windowStart;
  const first = Math.ceil(earliest / 15) * 15;
  return Array.from(
    { length: Math.max(0, Math.floor((windowEnd - first - durationHours * 60) / 15) + 1) },
    (_, index) => first + index * 15,
  ).filter(minute => {
    if (!today) return true;
    const instant = new Date(`${slot.slotDate}T${String(Math.floor(minute / 60)).padStart(2, '0')}:${String(minute % 60).padStart(2, '0')}:00+05:30`);
    return instant.getTime() >= now.getTime();
  }).map(minute => `${String(Math.floor(minute / 60)).padStart(2, '0')}:${String(minute % 60).padStart(2, '0')}`);
};
