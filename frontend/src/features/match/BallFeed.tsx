import { useMatchStore } from '@/stores/matchStore';
import type { BallDto } from '@/types/api';
import { Sparkles } from 'lucide-react';

function ballBadge(ball: BallDto): { label: string; cls: string } {
  if (ball.wicket) {
    return { label: 'W', cls: 'bg-rose-500 text-white' };
  }
  if (ball.extraType === 'WIDE') {
    return { label: 'WD', cls: 'bg-amber-500/20 text-amber-600 dark:text-amber-300' };
  }
  if (ball.extraType === 'NO_BALL') {
    return { label: `NB+${ball.batRuns}`, cls: 'bg-amber-500/20 text-amber-600 dark:text-amber-300' };
  }
  if (ball.batRuns === 6) {
    return { label: '6', cls: 'bg-emerald-500 text-white' };
  }
  if (ball.batRuns === 4) {
    return { label: '4', cls: 'bg-sky-500 text-white' };
  }
  return {
    label: String(ball.batRuns),
    cls: 'bg-slate-200 text-slate-800 dark:bg-navy-700 dark:text-slate-200',
  };
}

export function BallFeed() {
  const recentBalls = useMatchStore((s) => s.recentBalls);
  const commentaryBySeq = useMatchStore((s) => s.commentaryBySeq);
  const inningsHighlights = useMatchStore((s) => s.inningsHighlights);

  const reversed = [...recentBalls].reverse().slice(0, 36);

  return (
    <section
      aria-label="Ball by ball commentary"
      className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          Ball-by-Ball Commentary
        </h3>
        <span className="text-xs text-slate-500 dark:text-slate-400">
          {reversed.length} recent
        </span>
      </div>

      {inningsHighlights && (
        <div className="mt-3 rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-3">
          <div className="flex items-center gap-1.5 text-xs font-bold uppercase text-emerald-700 dark:text-emerald-300">
            <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
            Innings {inningsHighlights.inningsNo} Highlights ({inningsHighlights.source})
          </div>
          <ul className="mt-1.5 list-disc space-y-1 pl-4 text-xs text-slate-800 dark:text-slate-200">
            {inningsHighlights.highlights.map((h, i) => (
              <li key={i}>{h}</li>
            ))}
          </ul>
        </div>
      )}

      {reversed.length === 0 ? (
        <p className="mt-4 text-sm text-slate-500 dark:text-slate-400">
          Waiting for the next simulated delivery...
        </p>
      ) : (
        <ul className="mt-3 divide-y divide-slate-200 dark:divide-slate-800">
          {reversed.map((ball) => {
            const badge = ballBadge(ball);
            const comm = commentaryBySeq[ball.seq];
            return (
              <li key={ball.seq} className="flex items-start gap-3 py-2.5">
                <span
                  className={`mt-0.5 inline-flex h-7 min-w-[2.25rem] shrink-0 items-center justify-center rounded-md px-1.5 text-xs font-bold tabular-nums ${badge.cls}`}
                >
                  {badge.label}
                </span>
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
                    <span className="font-semibold tabular-nums text-slate-700 dark:text-slate-300">
                      Ov {ball.over}.{ball.deliveryNo}
                    </span>
                    <span>·</span>
                    <span className="tabular-nums">
                      {ball.score.runs}/{ball.score.wickets} ({ball.score.overs})
                    </span>
                    {comm && (
                      <span className="rounded bg-slate-100 px-1.5 py-0.5 text-[10px] font-semibold text-slate-600 dark:bg-navy-800 dark:text-slate-400">
                        {comm.source}
                      </span>
                    )}
                  </div>
                  <p className="mt-0.5 text-sm text-slate-800 dark:text-slate-100">
                    {comm
                      ? comm.text
                      : ball.wicket
                        ? `Wicket (${ball.dismissalType ?? 'OUT'})!`
                        : ball.extraType !== 'NONE'
                          ? `${ball.extraType.replace('_', ' ')} (+${ball.batRuns + ball.extras})`
                          : `${ball.batRuns} run${ball.batRuns === 1 ? '' : 's'}.`}
                  </p>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
