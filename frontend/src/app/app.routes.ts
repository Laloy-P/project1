import { Routes } from '@angular/router';
import { ReviewPage } from './review/review-page';
import { UploadPage } from './upload/upload-page';

export const routes: Routes = [
  { path: '', component: UploadPage, title: 'Caviardage RGPD' },
  { path: 'revue', component: ReviewPage, title: 'Revue — Caviardage RGPD' },
  { path: '**', redirectTo: '' },
];
