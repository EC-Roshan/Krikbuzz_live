import { api, ApiClientError } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { useMatchStore } from '@/stores/matchStore';
import { Play } from 'lucide-react';
import { useState } from 'react';

export function AdminControls() {
  const user = useAuthStore((s) => s.user);
  const applyBall = useMatchStore((s) => s.applyBall);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (user?.role !== 'ADMIN') {
    return null;
  }

  async function handleSimulate() {
    setBusy(true);
    setError(null);
    try {
      const { ball } = await api.simulateBall('demo');
      applyBall(ball);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Simulation failed');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="flex items-center gap-2">
      <button
        type="button"
        disabled={busy}
        onClick={handleSimulate}
        className="focus-ring inline-flex items-center gap-1.5 rounded-lg bg-amber-500 px-3 py-1.5 text-xs font-bold text-slate-950 hover:bg-amber-400 disabled:opacity-50"
      >
        <Play className="h-3.5 w-3.5" aria-hidden="true" />
        {busy ? 'Simulating...' : 'Simulate Ball'}
      </button>
      {error && <span className="text-xs text-rose-400">{error}</span>}
    </div>
  );
}
