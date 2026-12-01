import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DocumentService } from '../document';

@Component({
  selector: 'app-upload-page',
  imports: [RouterLink],
  templateUrl: './upload-page.html',
  styleUrl: './upload-page.css',
})
export class UploadPage {
  private readonly documents = inject(DocumentService);
  private readonly router = inject(Router);

  protected readonly uploading = signal(false);
  protected readonly dragging = signal(false);
  protected readonly error = signal<string | null>(null);
  /** A scanned page was refused: OCR is on the roadmap, so the message points there. */
  protected readonly scanRefused = signal(false);

  protected onDragOver(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(true);
  }

  protected onDragLeave(): void {
    this.dragging.set(false);
  }

  protected onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragging.set(false);
    const file = event.dataTransfer?.files.item(0);
    if (file) {
      this.upload(file);
    }
  }

  protected onFileSelected(input: HTMLInputElement): void {
    const file = input.files?.item(0);
    input.value = '';
    if (file) {
      this.upload(file);
    }
  }

  private upload(file: File): void {
    this.error.set(null);
    this.scanRefused.set(false);
    this.uploading.set(true);
    this.documents.upload(file).subscribe({
      next: () => this.router.navigate(['/revue']),
      error: (response: HttpErrorResponse) => {
        this.uploading.set(false);
        // Refusals come with a French message from the API; only fall back when there is none.
        this.error.set(response.error?.message ?? fallbackMessage(response.status));
        this.scanRefused.set(response.error?.code === 'SCANNED_PAGE');
      },
    });
  }
}

/** Used when an error has no API message, e.g. a file so large that the web server refuses it first. */
function fallbackMessage(status: number): string {
  return status === 413
    ? 'Ce fichier dépasse la taille maximale de 10 Mo.'
    : "Le document n'a pas pu être analysé. Réessayez.";
}
