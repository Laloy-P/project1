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

export type PersonalDataType = 'IBAN';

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

/** Talks to the documents API and keeps the document currently being processed. */
@Injectable({ providedIn: 'root' })
export class DocumentService {
  private readonly http = inject(HttpClient);

  readonly current = signal<UploadedDocument | null>(null);

  upload(file: File): Observable<UploadedDocument> {
    const form = new FormData();
    form.append('file', file);
    return this.http
      .post<UploadedDocument>('/api/documents', form)
      .pipe(tap((document) => this.current.set(document)));
  }
}
