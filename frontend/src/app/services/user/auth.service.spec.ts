import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import type { UserDto } from '../../dto/shared';
import { AuthService } from './auth.service';

describe('AuthService profile contract', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [AuthService, provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('updates the profile through /users/me and refreshes the local session profile', () => {
    const payload = {
      fullName: 'Alex Buyer',
      phone: '+919876543210',
      twoFactorEnabled: false,
      currentPassword: 'CurrentPassword#1'
    };
    const user = {
      id: 9,
      fullName: 'Alex Buyer',
      email: 'alex@example.test',
      phone: '+919876543210',
      role: 'CUSTOMER' as const,
      twoFactorEnabled: false,
      enabled: true,
      createdAt: '2026-12-10T00:00:00'
    };
    let result: UserDto | undefined;

    service.updateCurrentUserProfile(payload).subscribe((profile) => result = profile);

    const request = http.expectOne('/api/v1/users/me');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(payload);
    request.flush({ success: true, status: 200, message: 'updated', timestamp: '', data: user });

    expect(result).toEqual(user);
    expect(service.currentUser()).toEqual(user);
    expect(localStorage.getItem('amazon_mvp_user')).toContain('Alex Buyer');
  });

  it('preserves local profile state when the server rejects an invalid update', () => {
    let message = '';
    service.updateCurrentUserProfile({ phone: 'bad phone' }).subscribe({ error: (error: Error) => message = error.message });

    const request = http.expectOne('/api/v1/users/me');
    request.flush({ success: false, status: 400, message: 'Invalid phone', timestamp: '', data: null }, { status: 400, statusText: 'Bad Request' });

    expect(message).toContain('Invalid phone');
    expect(service.currentUser()).toBeNull();
  });
});
