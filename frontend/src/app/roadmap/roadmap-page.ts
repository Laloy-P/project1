import { NgTemplateOutlet } from '@angular/common';
import { Component } from '@angular/core';
// The repository's ROADMAP.md, inlined as text by the build: the page makes no network call.
import roadmap from '../../../../ROADMAP.md';
import { parseMarkdown } from './markdown';

@Component({
  selector: 'app-roadmap-page',
  imports: [NgTemplateOutlet],
  templateUrl: './roadmap-page.html',
  styleUrl: './roadmap-page.css',
})
export class RoadmapPage {
  protected readonly blocks = parseMarkdown(roadmap);
}
