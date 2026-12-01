import { HttpClient, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, map, tap } from 'rxjs';

/**
 * The backend answers `DOCUMENT_EXPIRED` (410) once a document's temporary files are deleted:
 * after its Redacted Document was downloaded, or after 30 minutes without activity.
 */
export function isDocumentExpired(response: HttpErrorResponse): boolean {
  return response.status === 410;
}

export const DOCUMENT_EXPIRED_MESSAGE =
  'Ce document a expiré ou a déjà été téléchargé : déposez-le à nouveau.';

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

  /**
   * Downloads the Redacted Document and hands it to the browser as a file. The backend then deletes
   * everything held for the document. Fetched rather than linked so that a 410 can be shown as a message.
   */
  downloadRedacted(documentId: string): Observable<void> {
    return this.http
      .get(`/api/documents/${documentId}/redacted`, { observe: 'response', responseType: 'blob' })
      .pipe(map((response) => saveFile(response.body!, fileName(response))));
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

/** The name chosen by the backend (`contrat_caviarde.pdf`), from the Content-Disposition header. */
function fileName(response: HttpResponse<Blob>): string {
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
  if (encoded) {
    return decodeURIComponent(encoded[1]);
  }
  return /filename="([^"]+)"/i.exec(disposition)?.[1] ?? 'document_caviarde.pdf';
}

function saveFile(content: Blob, name: string): void {
  const url = URL.createObjectURL(content);
  const link = document.createElement('a');
  link.href = url;
  link.download = name;
  link.click();
  // Revoked on the next tick, once the browser has started the download.
  setTimeout(() => URL.revokeObjectURL(url));
}
