import { Component, ElementRef, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Detection, DocumentService, PersonalDataType } from '../document';
import { PERSONAL_DATA_TYPES } from '../personal-data-types';

@Component({
  selector: 'app-review-page',
  imports: [RouterLink],
  templateUrl: './review-page.html',
  styleUrl: './review-page.css',
})
export class ReviewPage {
  private readonly documents = inject(DocumentService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly document = this.documents.current;
  protected readonly types = PERSONAL_DATA_TYPES;

  /** The Detection last picked in the list or on a page, outlined in both places. */
  protected readonly highlightedId = signal<string | null>(null);

  /** Detections in reading order: by page, then top to bottom, then left to right. */
  protected readonly detections = computed(() =>
    [...(this.document()?.detections ?? [])].sort(
      (a, b) => a.pageNumber - b.pageNumber || a.box.y - b.box.y || a.box.x - b.box.x,
    ),
  );

  private readonly detectionsByPage = computed(() => {
    const byPage = new Map<number, Detection[]>();
    for (const detection of this.detections()) {
      byPage.set(detection.pageNumber, [...(byPage.get(detection.pageNumber) ?? []), detection]);
    }
    return byPage;
  });

  protected readonly countsByType = computed(() => {
    const counts = new Map<PersonalDataType, number>();
    for (const detection of this.detections()) {
      counts.set(detection.type, (counts.get(detection.type) ?? 0) + 1);
    }
    return [...counts].map(([type, count]) => ({ type, count }));
  });

  protected readonly dismissedCount = computed(
    () => this.detections().filter((detection) => this.isDismissed(detection.id)).length,
  );

  protected readonly retainedCount = computed(
    () => this.detections().length - this.dismissedCount(),
  );

  protected detectionsOn(pageNumber: number): Detection[] {
    return this.detectionsByPage().get(pageNumber) ?? [];
  }

  protected isDismissed(detectionId: string): boolean {
    return this.documents.dismissedIds().has(detectionId);
  }

  protected toggle(detection: Detection): void {
    this.documents.toggleDismissed(detection.id);
    this.highlightedId.set(detection.id);
  }

  /** From a frame: toggles the Detection and brings its row into view inside the panel. */
  protected toggleFromFrame(detection: Detection): void {
    this.toggle(detection);
    this.host.nativeElement
      .querySelector(`.row[data-detection-id="${detection.id}"]`)
      ?.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
  }

  /** Scrolls to the Detection's frame on its page and highlights it. */
  protected locate(detection: Detection): void {
    this.highlightedId.set(detection.id);
    this.host.nativeElement
      .querySelector(`.frame[data-detection-id="${detection.id}"]`)
      ?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }
}
