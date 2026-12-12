import { AfterViewChecked, Directive, ElementRef, inject } from '@angular/core';

/** Adds readable field labels to data cells for the stacked mobile table view. */
@Directive({ selector: 'table.data-table', standalone: true })
export class AdminMobileTableLabelsDirective implements AfterViewChecked {
  private readonly table = inject(ElementRef).nativeElement as HTMLTableElement;

  ngAfterViewChecked(): void {
    const labels = Array.from(this.table.querySelectorAll('thead th') as NodeListOf<HTMLTableCellElement>).map((cell) => cell.textContent?.trim() ?? '');
    Array.from(this.table.querySelectorAll('tbody tr') as NodeListOf<HTMLTableRowElement>).forEach((row) => {
      Array.from(row.querySelectorAll('td') as NodeListOf<HTMLTableCellElement>).forEach((cell, index) => {
        const label = labels[index];
        if (label && cell.getAttribute('data-label') !== label) cell.setAttribute('data-label', label);
      });
    });
  }
}
