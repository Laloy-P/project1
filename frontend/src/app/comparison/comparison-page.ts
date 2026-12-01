import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DocumentService } from '../document';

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

  /** Each original page next to its redacted counterpart. */
  protected readonly pairs = computed(() => {
    const original = this.document()?.pages ?? [];
    const redacted = this.redaction()?.pages ?? [];
    return original.map((page) => ({
      original: page,
      redacted: redacted.find((candidate) => candidate.number === page.number),
    }));
  });
}
