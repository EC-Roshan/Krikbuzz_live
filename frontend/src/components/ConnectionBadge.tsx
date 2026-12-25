import type { ConnectionStatus } from '@/stores/matchStore';
import { Wifi, WifiOff, RefreshCw, AlertTriangle } from 'lucide-react';

interface Props {
  status: ConnectionStatus;
  onRetry?: () => void;
}

export function ConnectionBadge({ status, onRetry }: Props) {
  if (status === 'live') {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-500/15 px-2.5 py-1 text-xs font-semibold text-emerald-600 dark:text-emerald-400">
        <span className="h-2 w-2 rounded-full bg-emerald-500" aria-hidden="true" />
        LIVE
      </span>
    );
  }
  if (status === 'reconnecting' || status === 'connecting') {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/15 px-2.5 py-1 text-xs font-semibold text-amber-600 dark:text-amber-400">
        <RefreshCw className="h-3 w-3 animate-spin" aria-hidden="true" />
        {status === 'reconnecting' ? 'RECONNECTING' : 'CONNECTING'}
      </span>
    );
  }
  if (status === 'offline') {
    return (
      <span className="inline-flex items-center gap-1.5 rounded-full bg-slate-500/20 px-2.5 py-1 text-xs font-semibold text-slate-600 dark:text-slate-300">
        <WifiOff className="h-3 w-3" aria-hidden="true" />
        OFFLINE
      </span>
    );
  }
  return (
    <button
      type="button"
      onClick={onRetry}
      className="focus-ring inline-flex items-center gap-1.5 rounded-full bg-rose-500/15 px-2.5 py-1 text-xs font-semibold text-rose-600 hover:bg-rose-500/25 dark:text-rose-400"
    >
      <AlertTriangle className="h-3 w-3" aria-hidden="true" />
      ERROR · RETRY
    </button>
  );
}

export function LiveWifiIcon({ status }: { status: ConnectionStatus }) {
  return status === 'offline' ? (
    <WifiOff className="h-4 w-4 text-slate-400" aria-hidden="true" />
  ) : (
    <Wifi className="h-4 w-4 text-emerald-400" aria-hidden="true" />
  );
}
