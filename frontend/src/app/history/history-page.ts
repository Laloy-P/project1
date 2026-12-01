import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PersonalDataType } from '../document';
import { PERSONAL_DATA_TYPES } from '../personal-data-types';

/** One line of the history, as listed by `GET /api/reports`. */
interface ReportSummary {
  id: string;
  createdAt: string;
  originalFileName: string;
  pageCount: number;
  /** Every Detection of the report by type, Dismissed ones included. */
  countsByType: Partial<Record<PersonalDataType, number>>;
  dismissedCount: number;
}

/** One Detection as recorded in a Redaction Report: never its full value (ADR 0001). */
interface ReportDetection {
  type: PersonalDataType;
  pageNumber: number;
  validated: boolean;
  partiallyMaskedValue: string;
  status: 'REDACTED' | 'DISMISSED';
}

interface ReportDetail {
  id: string;
  detections: ReportDetection[];
}

const DATE_FORMAT = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'long', timeStyle: 'short' });

/** Read-only history of Redaction Reports; a report's Detections unfold under its row. */
@Component({
  selector: 'app-history-page',
  imports: [RouterLink],
  templateUrl: './history-page.html',
  styleUrl: './history-page.css',
})
export class HistoryPage {
  private readonly http = inject(HttpClient);

  protected readonly types = PERSONAL_DATA_TYPES;

  /** `null` while loading. */
  protected readonly reports = signal<ReportSummary[] | null>(null);
  protected readonly loadError = signal(false);

  protected readonly openId = signal<string | null>(null);
  /** Detail of the open report; `null` while it loads. */
  protected readonly openDetail = signal<ReportDetail | null>(null);
  protected readonly detailError = signal(false);

  constructor() {
    this.http.get<ReportSummary[]>('/api/reports').subscribe({
      next: (reports) => this.reports.set(reports),
      error: () => this.loadError.set(true),
    });
  }

  protected formatDate(iso: string): string {
    return DATE_FORMAT.format(new Date(iso));
  }

  protected counts(report: ReportSummary): { type: PersonalDataType; count: number }[] {
    return (Object.keys(this.types) as PersonalDataType[])
      .filter((type) => report.countsByType[type])
      .map((type) => ({ type, count: report.countsByType[type]! }));
  }

  protected toggle(report: ReportSummary): void {
    if (this.openId() === report.id) {
      this.openId.set(null);
      return;
    }
    this.openId.set(report.id);
    this.openDetail.set(null);
    this.detailError.set(false);
    this.http.get<ReportDetail>(`/api/reports/${report.id}`).subscribe({
      next: (detail) => {
        if (this.openId() === detail.id) {
          this.openDetail.set(detail);
        }
      },
      error: () => this.detailError.set(true),
    });
  }
}
