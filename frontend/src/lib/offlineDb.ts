import type { MatchSummaryDto, ScorecardResponse } from '@/types/api';

export interface OfflineMatchSnapshot {
  matchId: string;
  summary: MatchSummaryDto;
  scorecard: ScorecardResponse | null;
  lastAppliedSeq: number;
  savedAt: string;
}

const DB_NAME = 'krikbuzz-offline';
const STORE_NAME = 'snapshots';

function openDb(): Promise<IDBDatabase | null> {
  if (typeof indexedDB === 'undefined') {
    return Promise.resolve(null);
  }
  return new Promise((resolve) => {
    const req = indexedDB.open(DB_NAME, 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE_NAME)) {
        db.createObjectStore(STORE_NAME, { keyPath: 'matchId' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => resolve(null);
  });
}

export async function saveOfflineSnapshot(snapshot: OfflineMatchSnapshot): Promise<void> {
  const db = await openDb();
  if (!db) return;
  await new Promise<void>((resolve) => {
    const tx = db.transaction(STORE_NAME, 'readwrite');
    tx.objectStore(STORE_NAME).put(snapshot);
    tx.oncomplete = () => resolve();
    tx.onerror = () => resolve();
  });
}

export async function loadOfflineSnapshot(matchId: string): Promise<OfflineMatchSnapshot | null> {
  const db = await openDb();
  if (!db) return null;
  return new Promise((resolve) => {
    const tx = db.transaction(STORE_NAME, 'readonly');
    const req = tx.objectStore(STORE_NAME).get(matchId);
    req.onsuccess = () => resolve((req.result as OfflineMatchSnapshot | undefined) ?? null);
    req.onerror = () => resolve(null);
  });
}
