import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DOCUMENT_EXPIRED_MESSAGE, DocumentService, isDocumentExpired } from '../document';

/** Comparison: the original and the Redacted Document side by side, page by page, then the download. */
@Component({
  selector: 'app-comparison-page',
  imports: [RouterLink],
  templateUrl: './comparison-page.html',
  styleUrl: './comparison-page.css',
})
export class ComparisonPage {
  private readonly documents = inject(DocumentService);

  protected readonly document = this.documents.current;
  protected readonly redaction = this.documents.redaction;

  /** Where the download stands; once it is done or expired, the server holds nothing for the document. */
  protected readonly download = signal<'idle' | 'running' | 'done' | 'expired' | 'failed'>('idle');
  protected readonly expiredMessage = DOCUMENT_EXPIRED_MESSAGE;

  /** Each original page next to its redacted counterpart. */
  protected readonly pairs = computed(() => {
    const original = this.document()?.pages ?? [];
    const redacted = this.redaction()?.pages ?? [];
    return original.map((page) => ({
      original: page,
      redacted: redacted.find((candidate) => candidate.number === page.number),
    }));
  });

  protected downloadRedacted(documentId: string): void {
    this.download.set('running');
    this.documents.downloadRedacted(documentId).subscribe({
      next: () => this.download.set('done'),
      error: (response: HttpErrorResponse) =>
        this.download.set(isDocumentExpired(response) ? 'expired' : 'failed'),
    });
  }
}
