import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, map, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import type { ApiResponseDto } from '../../dto/shared';

/**
 * Query parameter value types supported by the API client.
 */
export type QueryParamValue = string | number | boolean | undefined | null;

/**
 * Typed HTTP client wrapper that unwraps {@link ApiResponseDto} envelopes and normalizes errors.
 */
@Injectable({ providedIn: 'root' })
export class ApiClientService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = environment.apiBaseUrl;

  /**
   * Executes an HTTP GET request and unwraps the {@link ApiResponseDto} payload.
   *
   * @param path - Endpoint path relative to the API base URL
   * @param query - Optional query parameter map
   * @returns Observable emitting the unwrapped response data
   */
  get<T>(path: string, query?: Record<string, QueryParamValue>): Observable<T> {
    const params = this.buildParams(query);
    return this.http
      .get<ApiResponseDto<T>>(`${this.baseUrl}${path}`, { params })
      .pipe(
        map((res) => this.unwrap(res)),
        catchError((err: unknown) => this.handleError(err))
      );
  }

  /**
   * Executes an HTTP GET request for binary Blob responses such as PDF invoices.
   *
   * @param path - Endpoint path relative to the API base URL
   * @returns Observable emitting the binary Blob
   */
  getBlob(path: string, query?: Record<string, QueryParamValue>): Observable<Blob> {
    return this.http
      .get(`${this.baseUrl}${path}`, { responseType: 'blob', params: this.buildParams(query) })
      .pipe(catchError((err: unknown) => this.handleError(err)));
  }

  /**
   * Executes an HTTP POST request and unwraps the {@link ApiResponseDto} payload.
   *
   * @param path - Endpoint path relative to the API base URL
   * @param body - Request body payload
   * @returns Observable emitting the unwrapped response data
   */
  post<T, TBody = unknown>(path: string, body: TBody): Observable<T> {
    return this.http
      .post<ApiResponseDto<T>>(`${this.baseUrl}${path}`, body)
      .pipe(
        map((res) => this.unwrap(res)),
        catchError((err: unknown) => this.handleError(err))
      );
  }

  /**
   * Executes an HTTP PUT request and unwraps the {@link ApiResponseDto} payload.
   *
   * @param path - Endpoint path relative to the API base URL
   * @param body - Request body payload
   * @returns Observable emitting the unwrapped response data
   */
  put<T, TBody = unknown>(path: string, body: TBody): Observable<T> {
    return this.http
      .put<ApiResponseDto<T>>(`${this.baseUrl}${path}`, body)
      .pipe(
        map((res) => this.unwrap(res)),
        catchError((err: unknown) => this.handleError(err))
      );
  }

  /**
   * Executes an HTTP PATCH request and unwraps the {@link ApiResponseDto} payload.
   *
   * @param path - Endpoint path relative to the API base URL
   * @param body - Optional request body payload
   * @returns Observable emitting the unwrapped response data
   */
  patch<T, TBody = unknown>(path: string, body?: TBody): Observable<T> {
    return this.http
      .patch<ApiResponseDto<T>>(`${this.baseUrl}${path}`, body ?? {})
      .pipe(
        map((res) => this.unwrap(res)),
        catchError((err: unknown) => this.handleError(err))
      );
  }

  /**
   * Executes an HTTP DELETE request and unwraps the {@link ApiResponseDto} payload.
   *
   * @param path - Endpoint path relative to the API base URL
   * @returns Observable emitting the unwrapped response data
   */
  delete<T>(path: string): Observable<T> {
    return this.http
      .delete<ApiResponseDto<T>>(`${this.baseUrl}${path}`)
      .pipe(
        map((res) => this.unwrap(res)),
        catchError((err: unknown) => this.handleError(err))
      );
  }

  private buildParams(query?: Record<string, QueryParamValue>): HttpParams {
    let params = new HttpParams();
    if (!query) {
      return params;
    }
    for (const [key, value] of Object.entries(query)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return params;
  }

  private unwrap<T>(res: ApiResponseDto<T>): T {
    if (!res.success) {
      throw new Error(res.message || 'API request failed');
    }
    return res.data as T;
  }

  private handleError(err: unknown): Observable<never> {
    if (err instanceof HttpErrorResponse) {
      const body = err.error as Partial<ApiResponseDto<unknown>> | null;
      const message = body?.message ?? err.message ?? 'Network error occurred';
      return throwError(() => Object.assign(new Error(message), { status: err.status }));
    }
    if (err instanceof Error) {
      return throwError(() => err);
    }
    return throwError(() => new Error('Unexpected error occurred'));
  }
}
