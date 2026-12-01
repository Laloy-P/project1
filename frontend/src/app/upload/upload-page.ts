import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { DocumentService } from '../document';

@Component({
  selector: 'app-upload-page',
  templateUrl: './upload-page.html',
  styleUrl: './upload-page.css',
})
export class UploadPage {
  private readonly documents = inject(DocumentService);
  private readonly router = inject(Router);

  protected readonly uploading = signal(false);
  protected readonly dragging = signal(false);
  protected readonly error = signal<string | null>(null);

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
    this.uploading.set(true);
    this.documents.upload(file).subscribe({
      next: () => this.router.navigate(['/revue']),
      error: (response: HttpErrorResponse) => {
        this.uploading.set(false);
        this.error.set(response.error?.message ?? "Le document n'a pas pu être analysé. Réessayez.");
      },
    });
  }
}
