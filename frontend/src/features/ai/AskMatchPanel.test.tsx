import { AskMatchPanel } from '@/features/ai/AskMatchPanel';
import { api } from '@/services/apiClient';
import { useAuthStore } from '@/stores/authStore';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

describe('AskMatchPanel Voice & Fallback', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    useAuthStore.setState({ token: null, user: null });
    delete (window as unknown as { SpeechRecognition?: unknown }).SpeechRecognition;
    delete (window as unknown as { webkitSpeechRecognition?: unknown }).webkitSpeechRecognition;
  });

  it('shows unsupported voice message when SpeechRecognition is unavailable and allows typed fallback', async () => {
    useAuthStore.setState({
      token: 'jwt',
      user: { id: 'u1', email: 'fan@krikbuzz.live', name: 'Fan', role: 'FAN' },
    });
    const askSpy = vi.spyOn(api, 'askMatch').mockResolvedValue({ answer: 'Aarav Nair has 29 runs.' });

    render(<AskMatchPanel onRequireAuth={vi.fn()} />);

    expect(screen.getByText(/Voice input unavailable in this browser/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Voice input unsupported/i })).toBeDisabled();

    fireEvent.change(screen.getByLabelText('Ask a match question'), {
      target: { value: 'Who is the top scorer?' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Ask question' }));

    await waitFor(() => {
      expect(askSpy).toHaveBeenCalledWith('demo', 'Who is the top scorer?');
      expect(screen.getByText('Aarav Nair has 29 runs.')).toBeInTheDocument();
    });
  });

  it('converts spoken transcript to text and submits via grounded Ask API', async () => {
    useAuthStore.setState({
      token: 'jwt',
      user: { id: 'u1', email: 'fan@krikbuzz.live', name: 'Fan', role: 'FAN' },
    });
    const askSpy = vi.spyOn(api, 'askMatch').mockResolvedValue({ answer: 'Current run rate is 8.50.' });

    class MockSpeechRecognition {
      lang = 'en-IN';
      interimResults = false;
      maxAlternatives = 1;
      onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null = null;
      onerror: ((e: { error: string }) => void) | null = null;
      onend: (() => void) | null = null;
      start() {
        this.onresult?.({
          results: [[{ transcript: 'What is the current run rate?' }]],
        });
        this.onend?.();
      }
      stop() {
        this.onend?.();
      }
    }

    (window as unknown as { SpeechRecognition?: unknown }).SpeechRecognition = MockSpeechRecognition;

    render(<AskMatchPanel onRequireAuth={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: 'Ask by voice' }));

    await waitFor(() => {
      expect(askSpy).toHaveBeenCalledWith('demo', 'What is the current run rate?');
      expect(screen.getByText('Current run rate is 8.50.')).toBeInTheDocument();
    });
  });
});
