import { api, ApiClientError } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { useMatchStore } from '@/stores/matchStore';
import { MessageSquare, Send } from 'lucide-react';
import { FormEvent, useState } from 'react';

interface Props {
  onRequireAuth: () => void;
}

export function ChatPanel({ onRequireAuth }: Props) {
  const user = useAuthStore((s) => s.user);
  const messages = useMatchStore((s) => s.chatMessages);
  const connectionStatus = useMatchStore((s) => s.connectionStatus);
  const appendChatMessage = useMatchStore((s) => s.appendChatMessage);

  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!user) {
      onRequireAuth();
      return;
    }
    const trimmed = text.trim();
    if (!trimmed) return;

    setSending(true);
    setError(null);
    try {
      const saved = await api.postChat('demo', trimmed);
      appendChatMessage(saved);
      setText('');
    } catch (err) {
      if (err instanceof ApiClientError) {
        if (err.status === 422) {
          setError('Message blocked by AI moderation policy.');
        } else if (err.status === 429) {
          setError(
            err.retryAfter
              ? `Rate limit reached (5 per 10s). Retry in ${err.retryAfter}s.`
              : 'Rate limit reached (5 per 10s). Please wait.'
          );
        } else if (err.status === 503) {
          setError('Moderation service temporarily unavailable. Please retry shortly.');
        } else {
          setError(err.message);
        }
      } else {
        setError('Unable to send message.');
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <section
      aria-label="Fan chat"
      className="flex flex-col rounded-2xl border border-slate-200 bg-white p-4 shadow-sm dark:border-slate-800 dark:bg-navy-850"
    >
      <div className="flex items-center justify-between">
        <h3 className="inline-flex items-center gap-1.5 text-sm font-bold uppercase tracking-wide text-slate-700 dark:text-slate-200">
          <MessageSquare className="h-4 w-4 text-emerald-500" aria-hidden="true" />
          Fan Chat
        </h3>
        <span className="text-[11px] text-slate-500 dark:text-slate-400">AI Moderated</span>
      </div>

      <div className="mt-3 max-h-60 min-h-[140px] space-y-2 overflow-y-auto pr-1">
        {messages.length === 0 ? (
          <p className="text-xs text-slate-500 dark:text-slate-400">
            No approved messages yet. Start the match conversation!
          </p>
        ) : (
          messages.map((m) => (
            <div key={m.id} className="rounded-lg bg-slate-50 px-3 py-2 text-xs dark:bg-navy-800/80">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold text-slate-900 dark:text-slate-100">{m.name}</span>
                <span className="text-[10px] text-slate-400">
                  {new Date(m.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                </span>
              </div>
              <p className="mt-0.5 break-words text-slate-700 dark:text-slate-200">{m.text}</p>
            </div>
          ))
        )}
      </div>

      {error && (
        <p role="alert" className="mt-2 rounded-lg bg-rose-500/10 px-3 py-1.5 text-xs text-rose-600 dark:text-rose-400">
          {error}
        </p>
      )}

      <form onSubmit={handleSubmit} className="mt-3 flex gap-2">
        <label htmlFor="chat-input" className="sr-only">
          Chat message
        </label>
        <input
          id="chat-input"
          type="text"
          maxLength={500}
          value={text}
          onChange={(e) => setText(e.target.value)}
          disabled={sending || connectionStatus === 'offline'}
          placeholder={user ? 'Say something nice (max 500 chars)...' : 'Sign in to join fan chat'}
          className="focus-ring min-w-0 flex-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-900 placeholder:text-slate-400 dark:border-slate-700 dark:bg-navy-800 dark:text-slate-100"
        />
        <button
          type="submit"
          disabled={sending || connectionStatus === 'offline'}
          aria-label="Send chat message"
          className="focus-ring inline-flex items-center justify-center rounded-xl bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-500 disabled:opacity-50"
        >
          <Send className="h-4 w-4" aria-hidden="true" />
        </button>
      </form>
    </section>
  );
}
