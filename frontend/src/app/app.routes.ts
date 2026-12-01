import { Routes } from '@angular/router';
import { ComparisonPage } from './comparison/comparison-page';
import { HistoryPage } from './history/history-page';
import { ReviewPage } from './review/review-page';
import { RoadmapPage } from './roadmap/roadmap-page';
import { UploadPage } from './upload/upload-page';

export const routes: Routes = [
  { path: '', component: UploadPage, title: 'Caviardage RGPD' },
  { path: 'revue', component: ReviewPage, title: 'Revue — Caviardage RGPD' },
  { path: 'comparaison', component: ComparisonPage, title: 'Comparaison — Caviardage RGPD' },
  { path: 'historique', component: HistoryPage, title: 'Historique — Caviardage RGPD' },
  { path: 'feuille-de-route', component: RoadmapPage, title: 'Feuille de route — Caviardage RGPD' },
  { path: '**', redirectTo: '' },
];
