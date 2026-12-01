import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Detection, DocumentService } from '../document';

@Component({
  selector: 'app-review-page',
  imports: [RouterLink],
  templateUrl: './review-page.html',
  styleUrl: './review-page.css',
})
export class ReviewPage {
  protected readonly document = inject(DocumentService).current;

  private readonly detectionsByPage = computed(() => {
    const byPage = new Map<number, Detection[]>();
    for (const detection of this.document()?.detections ?? []) {
      byPage.set(detection.pageNumber, [...(byPage.get(detection.pageNumber) ?? []), detection]);
    }
    return byPage;
  });

  protected detectionsOn(pageNumber: number): Detection[] {
    return this.detectionsByPage().get(pageNumber) ?? [];
  }
}
