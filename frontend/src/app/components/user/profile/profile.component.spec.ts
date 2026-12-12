import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { provideRouter } from '@angular/router';
import type { AddressDto, UserDto } from '../../../dto/shared';
import { ProfileComponent } from './profile.component';
import { AddressService } from '../../../services/user/address.service';
import { AuthService } from '../../../services/user/auth.service';
import { OrderService } from '../../../services/user/order.service';
import { SupportTicketService } from '../../../services/user/support-ticket.service';
import { ToastService } from '../../../services/shared/toast.service';

describe('ProfileComponent account and address states', () => {
  const user: UserDto = {
    id: 5,
    fullName: 'Alex Buyer',
    email: 'alex@example.test',
    phone: '+919876543210',
    role: 'CUSTOMER',
    twoFactorEnabled: true,
    enabled: true,
    createdAt: '2026-12-10T00:00:00Z'
  };
  const savedAddress: AddressDto = {
    id: 9,
    fullName: 'Alex Buyer',
    phone: '+919876543210',
    line1: '12 Market Road',
    city: 'Pune',
    state: 'Maharashtra',
    postalCode: '411001',
    country: 'India',
    isDefault: true
  };
  const authApi = jasmine.createSpyObj<AuthService>('AuthService', ['loadCurrentUser', 'updateCurrentUserProfile', 'changePassword']);
  const addressApi = jasmine.createSpyObj<AddressService>('AddressService', ['listAddresses', 'createAddress', 'updateAddress', 'setDefaultAddress', 'deleteAddress']);
  const orderApi = jasmine.createSpyObj<OrderService>('OrderService', ['listMyNotifications']);
  const supportTicketApi = jasmine.createSpyObj<SupportTicketService>('SupportTicketService', ['listMyTickets', 'createTicket', 'getMyTicket', 'replyToMyTicket', 'closeMyTicket']);
  const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showSuccess', 'showInfo', 'showError']);

  beforeEach(async () => {
    authApi.loadCurrentUser.calls.reset();
    authApi.updateCurrentUserProfile.calls.reset();
    authApi.changePassword.calls.reset();
    addressApi.listAddresses.calls.reset();
    addressApi.createAddress.calls.reset();
    addressApi.updateAddress.calls.reset();
    addressApi.setDefaultAddress.calls.reset();
    addressApi.deleteAddress.calls.reset();
    orderApi.listMyNotifications.calls.reset();
    toast.showSuccess.calls.reset();
    toast.showInfo.calls.reset();
    toast.showError.calls.reset();
    authApi.loadCurrentUser.and.returnValue(of(user));
    authApi.updateCurrentUserProfile.and.returnValue(of(user));
    authApi.changePassword.and.returnValue(of(void 0));
    addressApi.listAddresses.and.returnValue(of([savedAddress]));
    addressApi.createAddress.and.returnValue(of(savedAddress));
    addressApi.updateAddress.and.returnValue(of(savedAddress));
    addressApi.setDefaultAddress.and.returnValue(of(savedAddress));
    addressApi.deleteAddress.and.returnValue(of(void 0));
    orderApi.listMyNotifications.and.returnValue(of({
      content: [],
      pagination: { page: 0, size: 10, totalElements: 0, totalPages: 0, first: true, last: true }
    }));
    supportTicketApi.listMyTickets.calls.reset();
    supportTicketApi.listMyTickets.and.returnValue(of({
      content: [],
      pagination: { page: 0, size: 20, totalElements: 0, totalPages: 0, first: true, last: true }
    }));
    await TestBed.configureTestingModule({
      imports: [ProfileComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { ...authApi, currentUser: () => user } },
        { provide: AddressService, useValue: addressApi },
        { provide: OrderService, useValue: orderApi },
        { provide: SupportTicketService, useValue: supportTicketApi },
        { provide: ToastService, useValue: toast }
      ]
    }).compileComponents();
  });

  afterEach(() => TestBed.resetTestingModule());

  it('shows retryable load errors instead of a false empty-address state', () => {
    authApi.loadCurrentUser.and.returnValues(throwError(() => new Error('Profile unavailable')), of(user));
    addressApi.listAddresses.and.returnValues(throwError(() => new Error('Address service unavailable')), of([]));
    const fixture = TestBed.createComponent(ProfileComponent);
    fixture.detectChanges();
    let root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('.profile-card [role="alert"]')?.textContent).toContain('Profile unavailable');
    expect(root.querySelector('.address-card [role="alert"]')?.textContent).toContain('Address service unavailable');
    expect(root.querySelector('.address-empty')).toBeNull();

    (root.querySelector('.profile-card [role="alert"] button') as HTMLButtonElement).click();
    (root.querySelector('.address-card [role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('.profile-card [role="alert"]')).toBeNull();
    expect(root.querySelector('.address-card [role="alert"]')).toBeNull();
    expect(root.querySelector('.address-empty')?.textContent).toContain('Add your first address');
    expect(authApi.loadCurrentUser.calls.count()).toBe(2);
    expect(addressApi.listAddresses.calls.count()).toBe(2);
  });

  it('prevents whitespace-only names and displays field-specific guidance', () => {
    const fixture = TestBed.createComponent(ProfileComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const component = fixture.componentInstance as unknown as { fullName: string; save: () => void };
    component.fullName = '   ';
    component.save();
    fixture.detectChanges();

    expect(root.querySelector('.profile-card .inline-error')?.textContent).toContain('Enter a name');
    expect(authApi.updateCurrentUserProfile).not.toHaveBeenCalled();
  });
});
