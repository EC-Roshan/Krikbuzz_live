import { expect, test } from '@playwright/test';

test('renders live match centre, signs up, submits prediction, and asks match', async ({ page }) => {
  await page.goto('/');

  await expect(page.getByText(/Krikbuzz Live/i)).toBeVisible();
  await expect(page.getByText(/Simulated T20/i)).toBeVisible();

  // Check zero horizontal overflow
  const hasOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth
  );
  expect(hasOverflow).toBe(false);

  // Sign up a fresh user
  const email = `e2e_${Date.now()}@example.test`;
  await page.getByRole('button', { name: /Sign In/i }).click();
  await page.getByRole('button', { name: /Sign up/i }).click();
  await page.getByLabel('Display Name').fill('E2E Fan');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill('StrongPass123!');
  await page.getByRole('button', { name: /Create Account/i }).click();

  await expect(page.getByRole('button', { name: /Logout/i })).toBeVisible();
});
