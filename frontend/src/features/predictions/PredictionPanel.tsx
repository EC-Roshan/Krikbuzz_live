import { api, ApiClientError } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { useMatchStore } from '@/stores/matchStore';
import type { PredictionBucketCode, PredictionResponse } from '@/types/api';
import { CheckCircle2, Lock, Target } from 'lucide-react';
import { useState } from 'react';

const BUCKETS: { code: PredictionBucketCode; label: string; hint: string }[] = [
  { code: '0-5', label: '0–5 runs', hint: 'Tight over' },
  { code: '6-10', label: '6–10 runs', hint: 'Balanced' },
  { code: '11+', label: '11+ runs', hint: 'Big over' },
];

interface Props {
  onRequireAuth: () => void;
}

export function PredictionPanel({ onRequireAuth }: Props) {
  const user = useAuthStore((s) => s.user);
  const summary = useMatchStore((s) => s.matchSummary);
  const [selected, setSelected] = useState<PredictionBucketCode>('6-10');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitted, setSubmitted] = useState<PredictionResponse | null>(null);

  const nextPred = summary?.nextPrediction;
  const alreadyPredictedThisOver =
    submitted &&
    summary &&
    submitted.cycleId === summary.cycleId &&
    nextPred &&
    submitted.innings === nextPred.innings &&
    submitted.over === nextPred.over;

  async function handleSubmit() {
    if (!user) {
      onRequireAuth();
      return;
    }
    if (!summary || !nextPred) return;
    setSubmitting(true);
    setError(null);
    try {
      const res = await api.submitPrediction(summary.id, {
        innings: nextPred.innings,
        over: nextPred.over,
        bucket: selected,
        cycleId: summary.cycleId,
      });
      setSubmitted(res);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Unable to submit prediction. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section
      aria-label="Over predictions"
      className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between gap-2">
        <h3 className="inline-flex items-center gap-1.5 text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          <Target className="h-4 w-4 text-emerald-500" aria-hidden="true" />
          Over Prediction
        </h3>
        {nextPred && (
          <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-xs font-semibold text-emerald-600 dark:text-emerald-400">
            Inn {nextPred.innings} · Over {nextPred.over} · {nextPred.status}
          </span>
        )}
      </div>

      {!nextPred ? (
        <p className="mt-3 flex items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
          <Lock className="h-4 w-4" aria-hidden="true" />
          No open prediction window right now. Waiting for next over or innings.
        </p>
      ) : (
        <>
          <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
            Predict total runs (including extras) for Over {nextPred.over}. Exact = 10 pts, adjacent = 3 pts.
          </p>

          <div className="mt-3 grid grid-cols-3 gap-2" role="radiogroup" aria-label="Runs bucket">
            {BUCKETS.map((b) => {
              const active = selected === b.code;
              return (
                <button
                  key={b.code}
                  type="button"
                  role="radio"
                  aria-checked={active}
                  onClick={() => setSelected(b.code)}
                  className={`focus-ring rounded-xl border px-2 py-2.5 text-center transition ${
                    active
                      ? 'border-emerald-500 bg-emerald-500/15 text-emerald-700 dark:text-emerald-300'
                      : 'border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-navy-800 dark:text-slate-300 dark:hover:bg-navy-700'
                  }`}
                >
                  <div className="text-sm font-bold">{b.label}</div>
                  <div className="text-[10px] opacity-75">{b.hint}</div>
                </button>
              );
            })}
          </div>

          {error && (
            <p role="alert" className="mt-2.5 rounded-lg bg-rose-500/10 px-3 py-2 text-xs text-rose-600 dark:text-rose-400">
              {error}
            </p>
          )}

          {alreadyPredictedThisOver && submitted && (
            <p
              role="status"
              className="mt-2.5 flex items-center gap-1.5 rounded-lg bg-emerald-500/10 px-3 py-2 text-xs text-emerald-700 dark:text-emerald-300"
            >
              <CheckCircle2 className="h-4 w-4 shrink-0" aria-hidden="true" />
              Submitted: {submitted.bucket} for Over {submitted.over} ({submitted.status})
            </p>
          )}

          <button
            type="button"
            disabled={submitting || Boolean(alreadyPredictedThisOver)}
            onClick={handleSubmit}
            className="focus-ring mt-3 w-full rounded-xl bg-emerald-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-emerald-500 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {!user
              ? 'Sign in to Predict'
              : submitting
                ? 'Submitting...'
                : alreadyPredictedThisOver
                  ? 'Prediction Locked for Over'
                  : `Lock Prediction (${selected})`}
          </button>
        </>
      )}
    </section>
  );
}
