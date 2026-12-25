import { ConnectionBadge } from '@/components/ConnectionBadge';
import { SkeletonCard } from '@/components/SkeletonCard';
import { useMatchStore } from '@/stores/matchStore';
import { Clock, ShieldAlert } from 'lucide-react';

interface Props {
  onRetry: () => void;
}

export function ScoreboardCard({ onRetry }: Props) {
  const summary = useMatchStore((s) => s.matchSummary);
  const scorecard = useMatchStore((s) => s.scorecard);
  const status = useMatchStore((s) => s.connectionStatus);
  const isStaleOffline = useMatchStore((s) => s.isStaleOffline);
  const lastUpdatedAt = useMatchStore((s) => s.lastUpdatedAt);
  const lastAppliedSeq = useMatchStore((s) => s.lastAppliedSeq);

  if (!summary) {
    return <SkeletonCard lines={4} />;
  }

  const activeInnings = scorecard?.innings.find((i) => i.inningsNo === summary.innings);
  const striker = activeInnings?.batters.find((b) => b.onStrike);
  const nonStriker = activeInnings?.batters.find((b) => b.nonStrike);
  const bowler = activeInnings?.bowlers.find((b) => b.currentBowler);

  const remainingBalls = Math.max(0, 120 - summary.score.legalBalls);
  const runsNeeded =
    summary.score.target !== null ? Math.max(0, summary.score.target - summary.score.runs) : null;

  return (
    <section
      aria-label="Live scoreboard"
      className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850 sm:p-5"
    >
      {(isStaleOffline || status === 'offline') && (
        <div
          role="status"
          className="mb-3 flex items-center gap-2 rounded-lg border border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs text-amber-700 dark:text-amber-300"
        >
          <ShieldAlert className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>
            Offline mode — showing cached snapshot (seq #{lastAppliedSeq}). Data may be stale.
          </span>
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="rounded bg-slate-100 px-2 py-0.5 text-[11px] font-semibold uppercase tracking-wider text-slate-600 dark:bg-navy-800 dark:text-slate-300">
            Simulated T20 · Cycle #{summary.cycleNumber}
          </span>
          {activeInnings?.freeHit && (
            <span className="rounded bg-rose-500/20 px-2 py-0.5 text-[11px] font-bold uppercase text-rose-500">
              Free Hit
            </span>
          )}
        </div>
        <ConnectionBadge status={status} onRetry={onRetry} />
      </div>

      <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="flex items-center gap-2 text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>{summary.homeTeam.shortName}</span>
            <span>vs</span>
            <span>{summary.awayTeam.shortName}</span>
            <span>·</span>
            <span>Innings {summary.innings}</span>
          </div>
          <h2 className="mt-1 text-lg font-bold tracking-tight text-slate-900 dark:text-white sm:text-xl">
            {summary.battingTeam.name}
          </h2>
          <div className="mt-1 flex items-baseline gap-2.5">
            <span className="text-3xl font-extrabold tabular-nums tracking-tight text-slate-900 dark:text-white sm:text-4xl">
              {summary.score.runs}/{summary.score.wickets}
            </span>
            <span className="text-base font-semibold tabular-nums text-slate-500 dark:text-slate-400">
              ({summary.score.overs} ov)
            </span>
          </div>
        </div>

        <div className="grid grid-cols-2 gap-x-6 gap-y-1 text-xs sm:text-right">
          <div>
            <span className="text-slate-500 dark:text-slate-400">CRR </span>
            <span className="font-semibold tabular-nums text-slate-900 dark:text-white">
              {summary.score.runRate.toFixed(2)}
            </span>
          </div>
          {summary.score.target !== null && (
            <div>
              <span className="text-slate-500 dark:text-slate-400">Target </span>
              <span className="font-semibold tabular-nums text-emerald-600 dark:text-emerald-400">
                {summary.score.target}
              </span>
            </div>
          )}
          {summary.score.requiredRunRate !== null && (
            <div>
              <span className="text-slate-500 dark:text-slate-400">RRR </span>
              <span className="font-semibold tabular-nums text-amber-600 dark:text-amber-400">
                {summary.score.requiredRunRate.toFixed(2)}
              </span>
            </div>
          )}
          {runsNeeded !== null && (
            <div>
              <span className="text-slate-500 dark:text-slate-400">Need </span>
              <span className="font-semibold tabular-nums text-slate-900 dark:text-white">
                {runsNeeded} off {remainingBalls}b
              </span>
            </div>
          )}
        </div>
      </div>

      {(striker || nonStriker || bowler) && (
        <div className="mt-4 grid grid-cols-1 gap-2 border-t border-slate-200 pt-3 text-xs dark:border-slate-800 sm:grid-cols-3">
          <div className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 dark:bg-navy-800/70">
            <span className="font-medium text-slate-900 dark:text-slate-100">
              {striker ? `${striker.name}*` : '—'}
            </span>
            <span className="tabular-nums text-slate-600 dark:text-slate-300">
              {striker ? `${striker.runs} (${striker.balls})` : ''}
            </span>
          </div>
          <div className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 dark:bg-navy-800/70">
            <span className="font-medium text-slate-700 dark:text-slate-300">
              {nonStriker ? nonStriker.name : '—'}
            </span>
            <span className="tabular-nums text-slate-600 dark:text-slate-400">
              {nonStriker ? `${nonStriker.runs} (${nonStriker.balls})` : ''}
            </span>
          </div>
          <div className="flex items-center justify-between rounded-lg bg-slate-50 px-3 py-2 dark:bg-navy-800/70">
            <span className="font-medium text-slate-700 dark:text-slate-300">
              {bowler ? bowler.name : '—'}
            </span>
            <span className="tabular-nums text-slate-600 dark:text-slate-400">
              {bowler ? `${bowler.wickets}-${bowler.runs} (${bowler.overs})` : ''}
            </span>
          </div>
        </div>
      )}

      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 text-[11px] text-slate-500 dark:text-slate-400">
        <span className="inline-flex items-center gap-1">
          <Clock className="h-3 w-3" aria-hidden="true" />
          {lastUpdatedAt ? `Updated ${new Date(lastUpdatedAt).toLocaleTimeString()}` : 'Waiting for feed'}
        </span>
        <span className="tabular-nums">Seq #{lastAppliedSeq}</span>
      </div>
    </section>
  );
}
