import { describe, expect, it, vi } from 'vitest';
import { fireEvent, render, screen } from '@testing-library/react';
import { PredictionPanel } from './PredictionPanel';
import { useMatchStore } from '@/stores/matchStore';
import { useAuthStore } from '@/stores/authStore';

describe('PredictionPanel', () => {
  it('prompts auth when guest clicks predict and renders buckets', async () => {
    useAuthStore.setState({ token: null, user: null });
    useMatchStore.setState({
      matchSummary: {
        id: 'demo',
        title: 'Demo',
        status: 'LIVE',
        cycleId: 'c1',
        cycleNumber: 1,
        innings: 1,
        homeTeam: { id: 't1', name: 'Indigo Strikers', shortName: 'IND', color: '#2563EB' },
        awayTeam: { id: 't2', name: 'Crimson Falcons', shortName: 'CRF', color: '#DC2626' },
        battingTeam: { id: 't1', name: 'Indigo Strikers', shortName: 'IND', color: '#2563EB' },
        bowlingTeam: { id: 't2', name: 'Crimson Falcons', shortName: 'CRF', color: '#DC2626' },
        score: { runs: 10, wickets: 0, legalBalls: 6, overs: '1.0', runRate: 10, target: null, requiredRunRate: null },
        lastSeq: 6,
        nextPrediction: { innings: 1, over: 2, status: 'OPEN' },
      },
    });

    const onRequireAuth = vi.fn();
    render(<PredictionPanel onRequireAuth={onRequireAuth} />);

    expect(screen.getByText(/0–5 runs/i)).toBeInTheDocument();
    expect(screen.getByText(/6–10 runs/i)).toBeInTheDocument();
    expect(screen.getByText(/11\+ runs/i)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Sign in to Predict/i }));
    expect(onRequireAuth).toHaveBeenCalledTimes(1);
  });
});
