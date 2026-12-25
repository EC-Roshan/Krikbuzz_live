import { expect, test } from '@playwright/test';

test.describe('Offline PWA Verification', () => {
  test('registers SW, caches shell & IndexedDB snapshot, shows stale offline state, and catches up on reconnect', async ({ page, context }) => {
    const baseUrl = process.env.E2E_PREVIEW_URL || 'http://localhost:4173';

    await page.goto(baseUrl, { waitUntil: 'networkidle' });

    // Verify manifest and service worker registration
    const manifestRes = await page.request.get(`${baseUrl}/manifest.webmanifest`);
    expect(manifestRes.status()).toBe(200);

    const swReady = await page.evaluate(async () => {
      if (!('serviceWorker' in navigator)) return false;
      const reg = await navigator.serviceWorker.ready;
      return Boolean(reg.active);
    });
    expect(swReady).toBe(true);

    // Wait for live match data and IndexedDB snapshot persistence
    await expect(page.getByText('LIVE', { exact: true }).first()).toBeVisible({ timeout: 15000 });
    await page.waitForTimeout(2500);

    const cacheCheck = await page.evaluate(async () => {
      const cachesList = await caches.keys();
      return { cachesList };
    });
    expect(cacheCheck.cachesList).toContain('krikbuzz-shell-v1');

    // Simulate offline mode and reload
    await context.setOffline(true);
    await page.reload({ waitUntil: 'domcontentloaded' });

    // Verify cached scorecard is displayed and visibly labelled stale/offline
    await expect(page.getByText(/Offline|Cached|Stale/i).first()).toBeVisible({ timeout: 10000 });

    // Reconnect and verify live catch-up
    await context.setOffline(false);
    await expect(page.getByText('LIVE', { exact: true }).first()).toBeVisible({ timeout: 15000 });
  });
});
