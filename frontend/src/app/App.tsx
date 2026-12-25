import { ThemeToggle } from '@/components/ThemeToggle';
import { AskMatchPanel } from '@/features/ai/AskMatchPanel';
import { MatchAnalyticsView } from '@/features/analytics/MatchAnalyticsView';
import { AdminControls } from '@/features/auth/AdminControls';
import { AuthModal } from '@/features/auth/AuthModal';
import { ChatPanel } from '@/features/chat/ChatPanel';
import { LeaderboardPanel } from '@/features/leaderboard/LeaderboardPanel';
import { BallFeed } from '@/features/match/BallFeed';
import { ScoreboardCard } from '@/features/match/ScoreboardCard';
import { PredictionPanel } from '@/features/predictions/PredictionPanel';
import { ScorecardView } from '@/features/scorecard/ScorecardView';
import { useMatchRealtime } from '@/hooks/useMatchRealtime';
import { useAuthStore } from '@/stores/authStore';
import { BarChart3, ClipboardList, LogIn, LogOut, MessageSquare, Radio, Target } from 'lucide-react';
import { useState } from 'react';

type DesktopTab = 'commentary' | 'scorecard' | 'analytics';
type MobileTab = 'live' | 'scorecard' | 'predict' | 'fanzone';

export function App() {
  const { retry } = useMatchRealtime();
  const user = useAuthStore((s) => s.user);
  const logout = useAuthStore((s) => s.logout);

  const [authOpen, setAuthOpen] = useState(false);
  const [desktopTab, setDesktopTab] = useState<DesktopTab>('commentary');
  const [mobileTab, setMobileTab] = useState<MobileTab>('live');

  return (
    <div className="min-h-screen overflow-x-hidden pb-20 lg:pb-8">
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur dark:border-slate-800 dark:bg-navy-900/90">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 px-4 py-3">
          <div className="flex items-center gap-2.5">
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-500 text-sm font-black text-navy-950">
              KL
            </span>
            <div>
              <h1 className="text-sm font-extrabold tracking-tight text-slate-900 dark:text-white sm:text-base">
                Krikbuzz Live
              </h1>
              <p className="hidden text-[11px] text-slate-500 dark:text-slate-400 sm:block">
                Real-Time Match Centre · Simulated T20
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <AdminControls />
            <ThemeToggle />
            {user ? (
              <div className="flex items-center gap-2">
                <span className="hidden text-xs font-medium text-slate-700 dark:text-slate-300 sm:inline">
                  {user.name} ({user.role})
                </span>
                <button
                  type="button"
                  onClick={logout}
                  className="focus-ring inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-navy-800"
                >
                  <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Logout</span>
                </button>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => setAuthOpen(true)}
                className="focus-ring inline-flex items-center gap-1.5 rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500"
              >
                <LogIn className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Sign In</span>
              </button>
            )}
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 pt-4">
        {/* Desktop layout */}
        <div className="hidden gap-6 lg:grid lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-7">
            <ScoreboardCard onRetry={retry} />

            <div className="flex gap-2 border-b border-slate-200 pb-2 dark:border-slate-800" role="tablist">
              {(
                [
                  { id: 'commentary', label: 'Commentary', icon: Radio },
                  { id: 'scorecard', label: 'Scorecard', icon: ClipboardList },
                  { id: 'analytics', label: 'Analytics', icon: BarChart3 },
                ] as const
              ).map(({ id, label, icon: Icon }) => (
                <button
                  key={id}
                  type="button"
                  role="tab"
                  aria-selected={desktopTab === id}
                  onClick={() => setDesktopTab(id)}
                  className={`focus-ring inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
                    desktopTab === id
                      ? 'bg-emerald-500 text-white'
                      : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-navy-800'
                  }`}
                >
                  <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                  {label}
                </button>
              ))}
            </div>

            {desktopTab === 'commentary' && <BallFeed />}
            {desktopTab === 'scorecard' && <ScorecardView />}
            {desktopTab === 'analytics' && <MatchAnalyticsView />}
          </div>

          <div className="space-y-4 lg:col-span-5">
            <PredictionPanel onRequireAuth={() => setAuthOpen(true)} />
            <LeaderboardPanel />
            <ChatPanel onRequireAuth={() => setAuthOpen(true)} />
            <AskMatchPanel onRequireAuth={() => setAuthOpen(true)} />
          </div>
        </div>

        {/* Mobile / Tablet layout */}
        <div className="space-y-4 lg:hidden">
          <ScoreboardCard onRetry={retry} />
          {mobileTab === 'live' && <BallFeed />}
          {mobileTab === 'scorecard' && (
            <>
              <ScorecardView />
              <MatchAnalyticsView />
            </>
          )}
          {mobileTab === 'predict' && (
            <>
              <PredictionPanel onRequireAuth={() => setAuthOpen(true)} />
              <LeaderboardPanel />
            </>
          )}
          {mobileTab === 'fanzone' && (
            <>
              <ChatPanel onRequireAuth={() => setAuthOpen(true)} />
              <AskMatchPanel onRequireAuth={() => setAuthOpen(true)} />
            </>
          )}
        </div>
      </main>

      {/* Mobile bottom navigation */}
      <nav
        aria-label="Mobile match navigation"
        className="fixed bottom-0 left-0 right-0 z-30 border-t border-slate-200 bg-white/95 backdrop-blur dark:border-slate-800 dark:bg-navy-900/95 lg:hidden"
      >
        <div className="grid grid-cols-4">
          {(
            [
              { id: 'live', label: 'Live', icon: Radio },
              { id: 'scorecard', label: 'Scorecard', icon: ClipboardList },
              { id: 'predict', label: 'Predict', icon: Target },
              { id: 'fanzone', label: 'Fan Zone', icon: MessageSquare },
            ] as const
          ).map(({ id, label, icon: Icon }) => {
            const active = mobileTab === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setMobileTab(id)}
                className={`focus-ring flex flex-col items-center justify-center gap-0.5 py-2.5 text-[11px] font-semibold ${
                  active ? 'text-emerald-500' : 'text-slate-500 dark:text-slate-400'
                }`}
              >
                <Icon className="h-4 w-4" aria-hidden="true" />
                <span>{label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      <AuthModal open={authOpen} onClose={() => setAuthOpen(false)} />
    </div>
  );
}

export default App;
