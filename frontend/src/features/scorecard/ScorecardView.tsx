import { SkeletonCard } from '@/components/SkeletonCard';
import { useMatchStore } from '@/stores/matchStore';
import { useState } from 'react';

export function ScorecardView() {
  const scorecard = useMatchStore((s) => s.scorecard);
  const [selectedInnings, setSelectedInnings] = useState<number | null>(null);

  if (!scorecard || scorecard.innings.length === 0) {
    return <SkeletonCard lines={6} />;
  }

  const activeNo =
    selectedInnings ?? scorecard.innings[scorecard.innings.length - 1].inningsNo;
  const inn =
    scorecard.innings.find((i) => i.inningsNo === activeNo) ??
    scorecard.innings[scorecard.innings.length - 1];

  return (
    <section
      aria-label="Match scorecard"
      className="space-y-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          Scorecard · Cycle #{scorecard.cycleNumber}
        </h3>
        <div className="flex gap-1.5" role="tablist" aria-label="Innings selector">
          {scorecard.innings.map((item) => {
            const active = item.inningsNo === inn.inningsNo;
            return (
              <button
                key={item.inningsNo}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setSelectedInnings(item.inningsNo)}
                className={`focus-ring rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                  active
                    ? 'bg-emerald-500 text-white'
                    : 'bg-slate-100 text-slate-700 hover:bg-slate-200 dark:bg-navy-800 dark:text-slate-300 dark:hover:bg-navy-700'
                }`}
              >
                {item.battingTeam.shortName} ({item.score.runs}/{item.score.wickets})
              </button>
            );
          })}
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full min-w-[460px] text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800 dark:text-slate-400">
              <th className="py-2 pr-3 font-semibold">Batter</th>
              <th className="py-2 px-2 text-right font-semibold">R</th>
              <th className="py-2 px-2 text-right font-semibold">B</th>
              <th className="py-2 px-2 text-right font-semibold">4s</th>
              <th className="py-2 px-2 text-right font-semibold">6s</th>
              <th className="py-2 pl-2 text-right font-semibold">SR</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800/70">
            {inn.batters.map((b) => (
              <tr key={b.playerId}>
                <td className="py-2 pr-3">
                  <div className="font-medium text-slate-900 dark:text-slate-100">
                    {b.name}
                    {b.onStrike ? '*' : ''}
                  </div>
                  <div className="text-[11px] text-slate-500 dark:text-slate-400">
                    {b.dismissal ? b.dismissal : 'not out'}
                  </div>
                </td>
                <td className="py-2 px-2 text-right font-bold tabular-nums">{b.runs}</td>
                <td className="py-2 px-2 text-right tabular-nums text-slate-600 dark:text-slate-300">{b.balls}</td>
                <td className="py-2 px-2 text-right tabular-nums text-slate-600 dark:text-slate-300">{b.fours}</td>
                <td className="py-2 px-2 text-right tabular-nums text-slate-600 dark:text-slate-300">{b.sixes}</td>
                <td className="py-2 pl-2 text-right tabular-nums text-slate-600 dark:text-slate-300">
                  {b.strikeRate.toFixed(1)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="overflow-x-auto border-t border-slate-200 pt-3 dark:border-slate-800">
        <table className="w-full min-w-[400px] text-left text-xs">
          <thead>
            <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800 dark:text-slate-400">
              <th className="py-2 pr-3 font-semibold">Bowler</th>
              <th className="py-2 px-2 text-right font-semibold">O</th>
              <th className="py-2 px-2 text-right font-semibold">R</th>
              <th className="py-2 px-2 text-right font-semibold">W</th>
              <th className="py-2 pl-2 text-right font-semibold">ECON</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100 dark:divide-slate-800/70">
            {inn.bowlers.map((bw) => (
              <tr key={bw.playerId}>
                <td className="py-2 pr-3 font-medium text-slate-900 dark:text-slate-100">
                  {bw.name}
                  {bw.currentBowler ? ' •' : ''}
                </td>
                <td className="py-2 px-2 text-right tabular-nums">{bw.overs}</td>
                <td className="py-2 px-2 text-right tabular-nums">{bw.runs}</td>
                <td className="py-2 px-2 text-right font-bold tabular-nums">{bw.wickets}</td>
                <td className="py-2 pl-2 text-right tabular-nums">{bw.economy.toFixed(2)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
