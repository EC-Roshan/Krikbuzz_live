import { expect, test } from '@playwright/test';

test.describe('Krikbuzz Live E2E', () => {
  test('live match centre, auth, prediction, ask, chat, and responsive layouts', async ({ page }) => {
    const consoleErrors: string[] = [];
    page.on('console', (msg) => {
      if (msg.type() === 'error') {
        consoleErrors.push(msg.text());
      }
    });
    page.on('pageerror', (err) => {
      consoleErrors.push(err.message);
    });

    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto('/');

    // 1. Live match centre loads real backend data
    await expect(page.getByText(/Krikbuzz Live/i)).toBeVisible();
    await expect(page.getByText(/Simulated T20/i).first()).toBeVisible();
    await expect(page.getByText('LIVE', { exact: true }).first()).toBeVisible({ timeout: 10000 });

    // Capture 1440px desktop screenshot
    await page.screenshot({ path: '../docs/screenshots/desktop-1440.png', fullPage: true });

    // 2. Check Scorecard & Analytics tabs on desktop
    await page.getByRole('tab', { name: /Scorecard/i }).click();
    await expect(page.getByRole('region', { name: /Match scorecard/i })).toBeVisible();

    await page.getByRole('tab', { name: /Analytics/i }).click();
    await expect(page.getByRole('region', { name: /Match analytics/i })).toBeVisible();

    await page.getByRole('tab', { name: /Commentary/i }).click();

    // 3. Signup & Login
    const email = `e2e_${Date.now()}@example.test`;
    await page.getByRole('button', { name: 'Sign In', exact: true }).click();
    await page.getByRole('button', { name: /Sign up/i }).click();
    await page.getByLabel('Display Name').fill('E2E Fan');
    await page.getByLabel('Email').fill(email);
    await page.getByLabel('Password').fill('StrongPass123!');
    await page.getByRole('button', { name: /Create Account/i }).click();
    await expect(page.getByRole('button', { name: /Logout/i })).toBeVisible({ timeout: 10000 });

    // 4. Submit a prediction
    const predictBtn = page.getByRole('button', { name: /Lock Prediction/i });
    if (await predictBtn.isVisible()) {
      await predictBtn.click();
      await expect(page.getByText(/Submitted:|already/i)).toBeVisible({ timeout: 10000 });
    }

    // 5. Ask the Match (grounded answer even via deterministic fallback)
    await page.getByLabel('Ask a match question').fill('What is the current score?');
    await page.getByRole('button', { name: /Ask question/i }).click();
    await expect(page.getByRole('region', { name: /Ask the Match AI/i }).getByRole('status')).toBeVisible({ timeout: 10000 });

    // 6. Logout
    await page.getByRole('button', { name: /Logout/i }).click();
    await expect(page.getByRole('button', { name: 'Sign In', exact: true })).toBeVisible();

    // 7. Responsive checks & screenshots at 768px, 390px, 320px
    for (const vp of [
      { width: 768, height: 1024, file: '../docs/screenshots/tablet-768.png' },
      { width: 390, height: 844, file: '../docs/screenshots/mobile-390.png' },
      { width: 320, height: 640, file: '../docs/screenshots/mobile-320.png' },
    ]) {
      await page.setViewportSize({ width: vp.width, height: vp.height });
      await page.waitForTimeout(250);
      const overflow = await page.evaluate(
        () => document.documentElement.scrollWidth > document.documentElement.clientWidth
      );
      expect(overflow, `Horizontal overflow at ${vp.width}px`).toBe(false);
      await page.screenshot({ path: vp.file, fullPage: true });
    }

    expect(consoleErrors).toEqual([]);
  });
});
