import path from 'node:path';
import { expect, test } from '@playwright/test';

const PAYSLIP = path.join(__dirname, '..', '..', 'samples', 'bulletin_de_paie.pdf');

test('a payslip is reviewed, redacted, downloaded and recorded in the history', async ({ page }) => {
  await test.step('upload the sample payslip', async () => {
    await page.goto('/');
    await page.getByLabel(/Choisir un fichier/).setInputFiles(PAYSLIP);
    await expect(page.getByRole('heading', { name: 'bulletin_de_paie.pdf' })).toBeVisible();
  });

  const detections = page.getByRole('complementary', { name: 'Détections' });

  await test.step('review: every Personal Data Type of the payslip is found', async () => {
    for (const label of ['IBAN', 'NIR', 'SIRET', 'E-mail', 'Téléphone']) {
      await expect(detections.getByRole('listitem').filter({ hasText: label }).first()).toBeVisible();
    }
  });

  await test.step("dismiss the employer's SIRET, a company identifier rather than personal data", async () => {
    const siret = detections.getByRole('checkbox', { name: /^Caviarder SIRET/ });
    await siret.uncheck();
    await expect(siret).not.toBeChecked();
    await expect(detections.getByRole('listitem').filter({ hasText: 'Écartées' })).toContainText('1');
  });

  await test.step('redact, then compare original and redacted pages', async () => {
    await page.getByRole('button', { name: 'Caviarder', exact: true }).click();
    await expect(page).toHaveURL(/\/comparaison$/);
    for (const name of ['Page 1, original', 'Page 1, caviardée']) {
      const image = page.getByRole('img', { name });
      await expect(image).toBeVisible();
      await expect.poll(() => image.evaluate((img: HTMLImageElement) => img.naturalWidth)).toBeGreaterThan(0);
    }
  });

  await test.step('download the Redacted Document', async () => {
    const downloading = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Télécharger le document caviardé' }).click();
    const download = await downloading;
    expect(download.suggestedFilename()).toMatch(/_caviarde\.pdf$/);
    await expect(page.getByRole('status')).toContainText('Document téléchargé');
  });

  await test.step('find the Redaction Report at the top of the history', async () => {
    await page.getByRole('link', { name: 'Historique' }).click();
    const newest = page.getByRole('table').first().getByRole('row').nth(1);
    await expect(newest).toContainText('bulletin_de_paie.pdf');

    await newest.getByRole('button').click();
    // Rows of the report's Detections: type, page, Partially Masked Value, check, status.
    await expect(page.getByRole('row', { name: /^SIRET / })).toContainText('Écartée');
    await expect(page.getByRole('row', { name: /^IBAN / })).toContainText('Caviardée');
  });
});
