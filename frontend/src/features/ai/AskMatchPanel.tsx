import { api, ApiClientError } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { Bot, Mic, MicOff, Send } from 'lucide-react';
import { FormEvent, useEffect, useRef, useState } from 'react';

interface SpeechRecognitionInstance {
  lang: string;
  interimResults: boolean;
  maxAlternatives: number;
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null;
  onerror: ((event: { error: string }) => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

type SpeechRecognitionCtor = new () => SpeechRecognitionInstance;

function getSpeechRecognitionCtor(): SpeechRecognitionCtor | null {
  if (typeof window === 'undefined') return null;
  const win = window as unknown as {
    SpeechRecognition?: SpeechRecognitionCtor;
    webkitSpeechRecognition?: SpeechRecognitionCtor;
  };
  return win.SpeechRecognition ?? win.webkitSpeechRecognition ?? null;
}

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
  const [listening, setListening] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const recognitionRef = useRef<SpeechRecognitionInstance | null>(null);
  const voiceSupported = getSpeechRecognitionCtor() !== null;

  useEffect(() => {
    return () => {
      recognitionRef.current?.stop();
    };
  }, []);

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

  function handleVoiceToggle() {
    if (!user) {
      onRequireAuth();
      return;
    }
    if (listening) {
      recognitionRef.current?.stop();
      setListening(false);
      return;
    }
    const Ctor = getSpeechRecognitionCtor();
    if (!Ctor) {
      setError('Voice input is not supported in this browser. Use typed input instead.');
      return;
    }
    setError(null);
    try {
      const recognition = new Ctor();
      recognition.lang = 'en-IN';
      recognition.interimResults = false;
      recognition.maxAlternatives = 1;
      recognition.onresult = (event) => {
        const transcript = event.results?.[0]?.[0]?.transcript?.trim() ?? '';
        if (transcript) {
          setQuestion(transcript);
          void submitQuestion(transcript);
        }
      };
      recognition.onerror = (event) => {
        setListening(false);
        if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
          setError('Microphone permission denied. Allow mic access or type your question.');
        } else {
          setError('Voice capture failed. Please type your question.');
        }
      };
      recognition.onend = () => {
        setListening(false);
      };
      recognitionRef.current = recognition;
      setListening(true);
      recognition.start();
    } catch {
      setListening(false);
      setError('Unable to start microphone capture.');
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
          type="button"
          onClick={handleVoiceToggle}
          disabled={!voiceSupported || loading}
          aria-label={
            !voiceSupported
              ? 'Voice input unsupported'
              : listening
                ? 'Stop voice input'
                : 'Ask by voice'
          }
          title={
            !voiceSupported
              ? 'Voice input is not supported in this browser'
              : listening
                ? 'Stop listening'
                : 'Ask by voice'
          }
          className={`focus-ring inline-flex items-center justify-center rounded-xl border px-3 py-2 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-45 ${
            listening
              ? 'border-rose-500 bg-rose-500/15 text-rose-500'
              : 'border-slate-300 bg-slate-50 text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-navy-800 dark:text-slate-200 dark:hover:bg-navy-700'
          }`}
        >
          {listening ? <MicOff className="h-4 w-4" aria-hidden="true" /> : <Mic className="h-4 w-4" aria-hidden="true" />}
        </button>
        <button
          type="submit"
          disabled={loading}
          aria-label="Ask question"
          className="focus-ring inline-flex items-center justify-center rounded-xl bg-sky-600 px-3 py-2 text-xs font-semibold text-white hover:bg-sky-500 disabled:opacity-50"
        >
          <Send className="h-4 w-4" aria-hidden="true" />
        </button>
      </form>

      {!voiceSupported && (
        <p className="mt-1.5 text-[11px] text-slate-500 dark:text-slate-400">
          Voice input unavailable in this browser — typed questions are supported.
        </p>
      )}
      {listening && (
        <p role="status" className="mt-2 text-xs font-medium text-emerald-500">
          Listening for your cricket question...
        </p>
      )}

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
