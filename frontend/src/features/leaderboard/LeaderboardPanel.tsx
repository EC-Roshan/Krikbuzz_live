import { useMatchStore } from '@/stores/matchStore';
import { Trophy } from 'lucide-react';

export function LeaderboardPanel() {
  const entries = useMatchStore((s) => s.leaderboardEntries);

  return (
    <section
      aria-label="Live leaderboard"
      className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between">
        <h3 className="inline-flex items-center gap-1.5 text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          <Trophy className="h-4 w-4 text-amber-400" aria-hidden="true" />
          Cycle Leaderboard
        </h3>
        <span className="text-xs text-slate-500 dark:text-slate-400">Live ranks</span>
      </div>

      {entries.length === 0 ? (
        <p className="mt-3 text-xs text-slate-500 dark:text-slate-400">
          No predictions have been scored in this cycle yet.
        </p>
      ) : (
        <ol className="mt-3 divide-y divide-slate-100 dark:divide-slate-800">
          {entries.slice(0, 10).map((entry) => (
            <li key={entry.userId} className="flex items-center justify-between py-2 text-xs">
              <div className="flex items-center gap-2.5">
                <span className="inline-flex h-6 w-6 items-center justify-center rounded-full bg-slate-100 font-bold tabular-nums text-slate-700 dark:bg-navy-800 dark:text-slate-200">
                  {entry.rank}
                </span>
                <span className="font-medium text-slate-900 dark:text-slate-100">{entry.name}</span>
              </div>
              <span className="font-bold tabular-nums text-emerald-600 dark:text-emerald-400">
                {entry.points} pts
              </span>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
