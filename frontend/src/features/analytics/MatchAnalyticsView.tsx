import { useMatchStore } from '@/stores/matchStore';
import { useMemo, useState } from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';

export function MatchAnalyticsView() {
  const recentBalls = useMatchStore((s) => s.recentBalls);
  const summary = useMatchStore((s) => s.matchSummary);
  const [showTable, setShowTable] = useState(false);

  const { overData, breakdown } = useMemo(() => {
    const activeInnings = summary?.innings ?? 1;
    const activeCycle = summary?.cycleId;
    const filtered = recentBalls.filter(
      (b) => b.innings === activeInnings && (!activeCycle || b.cycleId === activeCycle)
    );

    const byOver = new Map<number, { over: string; runs: number; cumulative: number; runRate: number }>();
    let fours = 0;
    let sixes = 0;
    let wides = 0;
    let noBalls = 0;
    let otherBalls = 0;

    for (const b of filtered) {
      const existing = byOver.get(b.over) ?? {
        over: `Ov ${b.over}`,
        runs: 0,
        cumulative: b.score.runs,
        runRate: b.score.runRate,
      };
      existing.runs += b.batRuns + b.extras;
      existing.cumulative = b.score.runs;
      existing.runRate = b.score.runRate;
      byOver.set(b.over, existing);

      if (b.batRuns === 4) fours++;
      else if (b.batRuns === 6) sixes++;
      else if (b.extraType === 'WIDE') wides++;
      else if (b.extraType === 'NO_BALL') noBalls++;
      else otherBalls++;
    }

    return {
      overData: Array.from(byOver.values()),
      breakdown: [
        { label: '4s', count: fours },
        { label: '6s', count: sixes },
        { label: 'Wides', count: wides },
        { label: 'No-balls', count: noBalls },
        { label: 'Other', count: otherBalls },
      ],
    };
  }, [recentBalls, summary]);

  if (overData.length === 0) {
    return (
      <section className="rounded-2xl border border-slate-200 bg-white p-4 text-sm text-slate-500 dark:border-slate-800 dark:bg-navy-850 dark:text-slate-400">
        Analytics charts will appear once deliveries are recorded for the active innings.
      </section>
    );
  }

  return (
    <section
      aria-label="Match analytics"
      className="space-y-5 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between">
        <h3 className="text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          Match Analytics (Innings {summary?.innings ?? 1})
        </h3>
        <button
          type="button"
          onClick={() => setShowTable((v) => !v)}
          className="focus-ring rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-navy-800"
        >
          {showTable ? 'Hide Data Table' : 'Show Data Table'}
        </button>
      </div>

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
        <div>
          <p className="mb-2 text-xs font-semibold text-slate-600 dark:text-slate-400">Runs per Over</p>
          <div className="h-48 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={overData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.3} />
                <XAxis dataKey="over" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip />
                <Bar dataKey="runs" fill="#10B981" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div>
          <p className="mb-2 text-xs font-semibold text-slate-600 dark:text-slate-400">
            Cumulative Runs & Run Rate
          </p>
          <div className="h-48 w-full">
            <ResponsiveContainer width="100%" height="100%">
              <LineChart data={overData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#334155" opacity={0.3} />
                <XAxis dataKey="over" tick={{ fontSize: 11 }} />
                <YAxis yAxisId="left" tick={{ fontSize: 11 }} />
                <YAxis yAxisId="right" orientation="right" tick={{ fontSize: 11 }} />
                <Tooltip />
                <Line yAxisId="left" type="monotone" dataKey="cumulative" stroke="#38BDF8" strokeWidth={2} dot={false} />
                <Line yAxisId="right" type="monotone" dataKey="runRate" stroke="#F59E0B" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </div>
      </div>

      <div>
        <p className="mb-2 text-xs font-semibold text-slate-600 dark:text-slate-400">
          Boundaries & Extras Distribution
        </p>
        <div className="grid grid-cols-5 gap-2 text-center text-xs">
          {breakdown.map((b) => (
            <div key={b.label} className="rounded-lg bg-slate-50 p-2 dark:bg-navy-800">
              <div className="font-bold tabular-nums text-slate-900 dark:text-white">{b.count}</div>
              <div className="text-[11px] text-slate-500 dark:text-slate-400">{b.label}</div>
            </div>
          ))}
        </div>
      </div>

      {showTable && (
        <div className="overflow-x-auto border-t border-slate-200 pt-3 dark:border-slate-800">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-200 text-slate-500 dark:border-slate-800 dark:text-slate-400">
                <th className="py-1.5">Over</th>
                <th className="py-1.5 text-right">Runs</th>
                <th className="py-1.5 text-right">Cumulative</th>
                <th className="py-1.5 text-right">Run Rate</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {overData.map((row) => (
                <tr key={row.over}>
                  <td className="py-1.5">{row.over}</td>
                  <td className="py-1.5 text-right tabular-nums">{row.runs}</td>
                  <td className="py-1.5 text-right tabular-nums">{row.cumulative}</td>
                  <td className="py-1.5 text-right tabular-nums">{row.runRate.toFixed(2)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
