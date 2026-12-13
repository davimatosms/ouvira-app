import type { AdminMetrics } from "./types";

/** Modo demo: métricas de mentira, estáveis (sem aleatório), só para ver a tela. */
export function demoAdminMetrics(days: number): AdminMetrics {
  const today = new Date();
  const daily = Array.from({ length: days }, (_, i) => {
    const d = new Date(Date.UTC(today.getUTCFullYear(), today.getUTCMonth(), today.getUTCDate() - (days - 1 - i)));
    const created = 2 + ((i * 5) % 7);
    const failed = i % 4 === 0 ? 1 : 0;
    return { date: d.toISOString().slice(0, 10), meetingsCreated: created, meetingsDone: created - failed, meetingsFailed: failed, newUsers: i % 3 === 0 ? 1 : 0 };
  });
  const sum = (k: "meetingsCreated" | "meetingsDone" | "meetingsFailed" | "newUsers") => daily.reduce((a, d) => a + d[k], 0);
  const done = sum("meetingsDone");
  const failed = sum("meetingsFailed");
  return {
    days,
    from: daily[0].date + "T00:00:00Z",
    to: new Date().toISOString(),
    users: { total: 24, newInWindow: sum("newUsers"), activeInWindow: Math.min(18, 3 + days) },
    meetings: {
      created: sum("meetingsCreated"),
      byStatus: { DONE: done, FAILED: failed },
      bySource: { upload: Math.round(done * 0.8), extension: done - Math.round(done * 0.8) + failed },
      failuresByErrorCode: failed ? { TRANSCRIPTION_FAILED: Math.ceil(failed / 2), AUDIO_INVALID: Math.floor(failed / 2) } : {},
      successRate: done + failed ? Math.round((done / (done + failed)) * 100) / 100 : null,
    },
    processing: { avgSeconds: 142, p50Seconds: 118, p95Seconds: 410, avgAudioMinutes: 23.4, queuedJobs: 1, oldestQueuedSeconds: 35 },
    usage: { audioMinutes: Math.round(done * 23.4), groqAudioSecondsToday: 5400, groqAudioDailyQuotaSeconds: 28800 },
    feedback: { count: 6, avgRating: 4.3 },
    daily,
  };
}
