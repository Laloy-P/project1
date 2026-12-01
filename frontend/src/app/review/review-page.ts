import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DocumentService } from '../document';

@Component({
  selector: 'app-review-page',
  imports: [RouterLink],
  templateUrl: './review-page.html',
  styleUrl: './review-page.css',
})
export class ReviewPage {
  protected readonly document = inject(DocumentService).current;
}
