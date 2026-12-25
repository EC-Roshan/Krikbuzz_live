import { api, ApiClientError } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { Bot, Send } from 'lucide-react';
import { FormEvent, useState } from 'react';

const SUGGESTED = [
  'Who is the top scorer?',
  'What is the current run rate?',
  'Who has taken the most wickets?',
  'How many runs are required to win?',
];

interface Props {
  onRequireAuth: () => void;
}

export function AskMatchPanel({ onRequireAuth }: Props) {
  const user = useAuthStore((s) => s.user);
  const [question, setQuestion] = useState('');
  const [answer, setAnswer] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submitQuestion(qText: string) {
    if (!user) {
      onRequireAuth();
      return;
    }
    const trimmed = qText.trim();
    if (!trimmed) return;

    setLoading(true);
    setError(null);
    try {
      const res = await api.askMatch('demo', trimmed);
      setAnswer(res.answer);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Unable to reach Ask the Match service.');
      }
    } finally {
      setLoading(false);
    }
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    void submitQuestion(question);
  }

  return (
    <section
      aria-label="Ask the Match AI"
      className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between">
        <h3 className="inline-flex items-center gap-1.5 text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          <Bot className="h-4 w-4 text-sky-400" aria-hidden="true" />
          Ask the Match
        </h3>
        <span className="text-[11px] text-slate-500 dark:text-slate-400">DB-Grounded</span>
      </div>

      <div className="mt-2.5 flex flex-wrap gap-1.5">
        {SUGGESTED.map((q) => (
          <button
            key={q}
            type="button"
            onClick={() => {
              setQuestion(q);
              void submitQuestion(q);
            }}
            className="focus-ring rounded-full border border-slate-200 bg-slate-50 px-2.5 py-1 text-[11px] text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-navy-800 dark:text-slate-300 dark:hover:bg-navy-700"
          >
            {q}
          </button>
        ))}
      </div>

      <form onSubmit={handleSubmit} className="mt-3 flex gap-2">
        <label htmlFor="ask-input" className="sr-only">
          Ask a match question
        </label>
        <input
          id="ask-input"
          type="text"
          maxLength={300}
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder={user ? 'Ask about verified match stats...' : 'Sign in to ask match questions'}
          className="focus-ring min-w-0 flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900 placeholder:text-slate-400 dark:border-slate-700 dark:bg-navy-800 dark:text-slate-100"
        />
        <button
          type="submit"
          disabled={loading}
          aria-label="Ask question"
          className="focus-ring inline-flex items-center justify-center rounded-xl bg-sky-600 px-3 py-2 text-xs font-semibold text-white hover:bg-sky-500 disabled:opacity-50"
        >
          <Send className="h-4 w-4" aria-hidden="true" />
        </button>
      </form>

      {loading && <p className="mt-2.5 text-xs text-slate-500 dark:text-slate-400">Checking verified match data...</p>}
      {error && (
        <p role="alert" className="mt-2.5 rounded-lg bg-rose-500/10 px-3 py-2 text-xs text-rose-600 dark:text-rose-400">
          {error}
        </p>
      )}
      {answer && !loading && (
        <div role="status" className="mt-2.5 rounded-xl border border-sky-500/25 bg-sky-500/10 px-3 py-2 text-xs text-slate-800 dark:text-slate-100">
          {answer}
        </div>
      )}
    </section>
  );
}
