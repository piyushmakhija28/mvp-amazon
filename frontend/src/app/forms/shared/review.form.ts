/**
 * Inbound form payload for creating a customer product review.
 */
export interface ReviewCreateForm {
  readonly rating: number;
  readonly title: string;
  readonly comment: string;
}

/**
 * Inbound form payload for updating an existing product review.
 */
export interface ReviewUpdateForm {
  readonly rating?: number;
  readonly title?: string;
  readonly comment?: string;
}
