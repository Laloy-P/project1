import { expect, test } from '@playwright/test';

/** A one-page PDF with no text at all, as a scanned page looks to the app. */
function blankPdf(): Buffer {
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] >>',
  ];
  let pdf = '%PDF-1.4\n';
  const offsets = objects.map((body, i) => {
    const offset = pdf.length;
    pdf += `${i + 1} 0 obj\n${body}\nendobj\n`;
    return offset;
  });
  const xref = pdf.length;
  pdf += `xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`;
  pdf += offsets.map((offset) => `${String(offset).padStart(10, '0')} 00000 n \n`).join('');
  pdf += `trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
  return Buffer.from(pdf, 'latin1');
}

test('the roadmap page lists what is planned, without calling the API', async ({ page }) => {
  const apiCalls: string[] = [];
  page.on('request', (request) => {
    if (new URL(request.url()).pathname.startsWith('/api/')) apiCalls.push(request.url());
  });

  await page.goto('/');
  await page.getByRole('link', { name: 'Feuille de route' }).click();

  await expect(page.getByRole('heading', { level: 1, name: 'Feuille de route' })).toBeVisible();
  await expect(page.getByRole('heading', { level: 2 }).first()).toHaveText('Sélection libre pendant la revue');
  await expect(page.getByRole('heading', { name: 'OCR des documents scannés' })).toBeVisible();
  expect(apiCalls).toEqual([]);
});

test('a scanned document is refused with a link to the roadmap', async ({ page }) => {
  await page.goto('/');
  await page
    .getByLabel(/Choisir un fichier/)
    .setInputFiles({ name: 'scan.pdf', mimeType: 'application/pdf', buffer: blankPdf() });

  const refusal = page.getByRole('alert');
  await expect(refusal).toContainText('La page 1 ne contient presque pas de texte');
  await refusal.getByRole('link', { name: 'Voir la feuille de route (OCR prévu)' }).click();
  await expect(page).toHaveURL(/\/feuille-de-route$/);
});
