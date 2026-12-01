import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';

export interface Page {
  number: number;
  /** Width in PDF points. */
  width: number;
  /** Height in PDF points. */
  height: number;
  imageUrl: string;
}

/** Names match the backend enum; only IBAN is detected so far (the others arrive with #4 and #5). */
export type PersonalDataType = 'IBAN' | 'NIR' | 'CARD' | 'SIRET' | 'EMAIL' | 'PHONE';

/** Position on the page as fractions (0 to 1) of its width and height, from the top-left corner. */
export interface Box {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface Detection {
  id: string;
  type: PersonalDataType;
  pageNumber: number;
  box: Box;
  partiallyMaskedValue: string;
  validated: boolean;
}

export interface UploadedDocument {
  id: string;
  originalFileName: string;
  expiresAt: string;
  pages: Page[];
  detections: Detection[];
}

/** The outcome of the Redaction: its Redaction Report and the Redacted Document's page renders. */
export interface Redaction {
  reportId: string;
  pages: Page[];
}

/** Talks to the documents API and keeps the document currently being processed. */
@Injectable({ providedIn: 'root' })
export class DocumentService {
  private readonly http = inject(HttpClient);

  readonly current = signal<UploadedDocument | null>(null);

  /** Ids of the current document's Dismissed Detections; every other Detection is Retained. */
  readonly dismissedIds = signal<ReadonlySet<string>>(new Set());

  /** The current document's Redaction, once it has been performed. */
  readonly redaction = signal<Redaction | null>(null);

  upload(file: File): Observable<UploadedDocument> {
    const form = new FormData();
    form.append('file', file);
    return this.http.post<UploadedDocument>('/api/documents', form).pipe(
      tap((document) => {
        this.current.set(document);
        this.dismissedIds.set(new Set());
        this.redaction.set(null);
      }),
    );
  }

  /** Redacts every Retained Detection of the current document; the Dismissed ones are left untouched. */
  redact(documentId: string): Observable<Redaction> {
    return this.http
      .post<Redaction>(`/api/documents/${documentId}/redaction`, {
        dismissedDetectionIds: [...this.dismissedIds()],
      })
      .pipe(tap((redaction) => this.redaction.set(redaction)));
  }

  /** Dismisses a Retained Detection, or restores a Dismissed one. */
  toggleDismissed(detectionId: string): void {
    this.dismissedIds.update((ids) => {
      const next = new Set(ids);
      if (!next.delete(detectionId)) {
        next.add(detectionId);
      }
      return next;
    });
  }
}
