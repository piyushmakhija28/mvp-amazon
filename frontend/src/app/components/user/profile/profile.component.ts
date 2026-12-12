import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { SkeletonComponent } from '../../shared/ui-primitives.component';
import type {
  AddressDto,
  OrderNotificationDto,
  SupportTicketCategory,
  SupportTicketDto,
  SupportTicketPriority,
  SupportTicketStatus,
} from '../../../dto/shared';
import type { AddressCreateForm } from '../../../forms/user/address.form';
import type { UserProfileUpdateForm } from '../../../forms/shared/auth.form';
import { AddressService } from '../../../services/user/address.service';
import { AuthService } from '../../../services/user/auth.service';
import { OrderService } from '../../../services/user/order.service';
import { SupportTicketService } from '../../../services/user/support-ticket.service';
import { ToastService } from '../../../services/shared/toast.service';

/** Account profile settings backed by GET/PUT /api/v1/users/me. */
@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [FormsModule, DatePipe, RouterLink, SkeletonComponent],
  templateUrl: './profile.component.html',
  styleUrl: './profile.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProfileComponent implements OnInit {
  private readonly ticketCategoryLabels: Record<SupportTicketCategory, string> =
    {
      ORDER_ISSUE: 'Order issue',
      PAYMENT_ISSUE: 'Payment issue',
      DELIVERY_DELAY: 'Delivery delay',
      PRODUCT_QUESTION: 'Product question',
      GENERAL: 'General support',
    };
  private readonly ticketPriorityLabels: Record<SupportTicketPriority, string> =
    {
      LOW: 'Low priority',
      MEDIUM: 'Normal priority',
      HIGH: 'High priority',
      URGENT: 'Urgent',
    };
  private readonly ticketStatusLabels: Record<SupportTicketStatus, string> = {
    OPEN: 'Open',
    IN_PROGRESS: 'In progress',
    WAITING_ON_CUSTOMER: 'Waiting for your reply',
    RESOLVED: 'Resolved',
    CLOSED: 'Closed',
  };

  protected readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  protected readonly loading = signal(true);
  protected readonly saving = signal(false);
  protected readonly profileError = signal<string | null>(null);
  protected readonly profileSaveError = signal<string | null>(null);
  protected readonly passwordSaving = signal(false);
  protected readonly passwordError = signal<string | null>(null);
  protected readonly passwordSuccess = signal<string | null>(null);
  protected readonly addresses = signal<readonly AddressDto[]>([]);
  protected readonly addressesLoading = signal(true);
  protected readonly addressesError = signal<string | null>(null);
  protected readonly addressActionError = signal<string | null>(null);
  protected readonly addressSaving = signal(false);
  protected readonly addressFormVisible = signal(false);
  protected readonly editingAddressId = signal<number | null>(null);
  protected readonly notifications = signal<readonly OrderNotificationDto[]>(
    [],
  );
  protected readonly notificationsLoading = signal(false);
  protected readonly notificationsError = signal<string | null>(null);
  protected readonly tickets = signal<readonly SupportTicketDto[]>([]);
  protected readonly ticketsLoading = signal(false);
  protected readonly ticketsError = signal<string | null>(null);
  protected readonly selectedTicket = signal<SupportTicketDto | null>(null);
  protected readonly ticketFormVisible = signal(false);
  protected ticketCategory: SupportTicketCategory = 'ORDER_ISSUE';
  protected ticketPriority: SupportTicketPriority = 'MEDIUM';
  protected ticketSubject = '';
  protected ticketMessage = '';
  protected ticketReplyMessage = '';
  protected fullName = '';
  protected phone = '';
  protected twoFactorEnabled = true;
  protected currentPassword = '';
  protected changeCurrentPassword = '';
  protected changeNewPassword = '';
  protected changeConfirmPassword = '';
  protected addressForm: AddressCreateForm = this.emptyAddressForm(false);
  private readonly addressService = inject(AddressService);
  private readonly orderService = inject(OrderService);
  private readonly supportTicketService = inject(SupportTicketService);

  ngOnInit(): void {
    this.loadAddresses();
    this.loadProfile();
    this.loadNotifications();
    this.loadSupportTickets();
  }

  /**
   * Loads the customer's support and helpdesk tickets.
   */
  protected loadSupportTickets(): void {
    this.ticketsError.set(null);
    this.ticketsLoading.set(true);
    this.supportTicketService.listMyTickets(0, 20).subscribe({
      next: (page) => {
        this.tickets.set(page.content);
        this.ticketsLoading.set(false);
      },
      error: (error: Error) => {
        this.ticketsLoading.set(false);
        this.ticketsError.set(
          error.message || 'Support tickets could not load. Try again.',
        );
      },
    });
  }

  protected ticketCategoryLabel(category: SupportTicketCategory): string {
    return this.ticketCategoryLabels[category];
  }

  protected ticketPriorityLabel(priority: SupportTicketPriority): string {
    return this.ticketPriorityLabels[priority];
  }

  protected ticketStatusLabel(status: SupportTicketStatus): string {
    return this.ticketStatusLabels[status];
  }

  /**
   * Submits a new customer support ticket and opens its conversation thread.
   */
  protected submitSupportTicket(): void {
    if (!this.ticketSubject.trim() || !this.ticketMessage.trim()) {
      this.toast.showError('Please enter a ticket subject and message.');
      return;
    }
    this.supportTicketService
      .createTicket({
        category: this.ticketCategory,
        priority: this.ticketPriority,
        subject: this.ticketSubject.trim(),
        message: this.ticketMessage.trim(),
      })
      .subscribe({
        next: (created) => {
          this.ticketSubject = '';
          this.ticketMessage = '';
          this.ticketFormVisible.set(false);
          this.selectedTicket.set(created);
          this.loadSupportTickets();
          this.toast.showSuccess(
            `Support ticket ${created.ticketNumber} submitted.`,
          );
        },
        error: (err: Error) => this.toast.showError(err.message),
      });
  }

  /**
   * Loads a single support ticket with its full message thread.
   */
  protected selectSupportTicket(ticketId: number): void {
    this.supportTicketService.getMyTicket(ticketId).subscribe({
      next: (ticket) => this.selectedTicket.set(ticket),
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  /**
   * Posts a customer follow-up message on the selected support ticket.
   */
  protected replySupportTicket(ticketId: number): void {
    const message = this.ticketReplyMessage.trim();
    if (!message) {
      this.toast.showError('Enter a reply message.');
      return;
    }
    this.supportTicketService.replyToMyTicket(ticketId, { message }).subscribe({
      next: (updated) => {
        this.ticketReplyMessage = '';
        this.selectedTicket.set(updated);
        this.loadSupportTickets();
        this.toast.showSuccess('Reply sent.');
      },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  /**
   * Closes an open or resolved customer support ticket.
   */
  protected closeSupportTicket(ticketId: number): void {
    this.supportTicketService.closeMyTicket(ticketId).subscribe({
      next: (closed) => {
        this.selectedTicket.set(closed);
        this.loadSupportTickets();
        this.toast.showInfo(`Ticket ${closed.ticketNumber} closed.`);
      },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  /**
   * Loads the customer's transactional order and shipment notifications.
   */
  protected loadNotifications(): void {
    this.notificationsError.set(null);
    this.notificationsLoading.set(true);
    this.orderService.listMyNotifications(0, 10).subscribe({
      next: (page) => {
        this.notifications.set(page.content);
        this.notificationsLoading.set(false);
      },
      error: (error: Error) => {
        this.notificationsLoading.set(false);
        this.notificationsError.set(
          error.message || 'Notifications could not load. Try again.',
        );
      },
    });
  }

  /**
   * Validates and submits an authenticated password change request.
   */
  protected submitChangePassword(): void {
    this.passwordError.set(null);
    this.passwordSuccess.set(null);
    if (!this.changeCurrentPassword) {
      this.passwordError.set('Enter your current password.');
      return;
    }
    if (this.changeNewPassword.length < 8) {
      this.passwordError.set(
        'New password must be at least 8 characters long.',
      );
      return;
    }
    if (this.changeNewPassword !== this.changeConfirmPassword) {
      this.passwordError.set('New password and confirmation do not match.');
      return;
    }
    if (this.changeCurrentPassword === this.changeNewPassword) {
      this.passwordError.set(
        'New password must be different from your current password.',
      );
      return;
    }

    this.passwordSaving.set(true);
    this.auth
      .changePassword({
        currentPassword: this.changeCurrentPassword,
        newPassword: this.changeNewPassword,
      })
      .subscribe({
        next: () => {
          this.passwordSaving.set(false);
          this.changeCurrentPassword = '';
          this.changeNewPassword = '';
          this.changeConfirmPassword = '';
          this.passwordSuccess.set('Password updated successfully.');
          this.toast.showSuccess('Password updated successfully.');
        },
        error: (error: Error) => {
          this.passwordSaving.set(false);
          this.passwordError.set(
            error.message || 'We could not update your password.',
          );
        },
      });
  }

  protected loadProfile(): void {
    this.profileError.set(null);
    this.loading.set(true);
    this.auth.loadCurrentUser().subscribe({
      next: (user) => {
        this.fullName = user.fullName;
        this.phone = user.phone ?? '';
        this.twoFactorEnabled = user.twoFactorEnabled;
        this.loading.set(false);
      },
      error: (error: Error) => {
        this.loading.set(false);
        this.profileError.set(
          error.message || 'We could not load your account settings.',
        );
      },
    });
  }

  protected openNewAddress(): void {
    this.addressActionError.set(null);
    this.editingAddressId.set(null);
    this.addressForm = this.emptyAddressForm(this.addresses().length === 0);
    this.addressFormVisible.set(true);
  }

  protected editAddress(address: AddressDto): void {
    this.addressActionError.set(null);
    this.editingAddressId.set(address.id);
    this.addressForm = {
      fullName: address.fullName,
      phone: address.phone,
      line1: address.line1,
      line2: address.line2 ?? '',
      landmark: address.landmark ?? '',
      city: address.city,
      state: address.state,
      postalCode: address.postalCode,
      country: address.country,
      isDefault: address.isDefault,
    };
    this.addressFormVisible.set(true);
  }

  protected saveAddress(): void {
    this.addressActionError.set(null);
    const editingId = this.editingAddressId();
    const form = {
      ...this.addressForm,
      fullName: this.addressForm.fullName.trim(),
      phone: this.addressForm.phone.trim(),
      line1: this.addressForm.line1.trim(),
      line2: this.addressForm.line2?.trim(),
      landmark: this.addressForm.landmark?.trim(),
      city: this.addressForm.city.trim(),
      state: this.addressForm.state.trim(),
      postalCode: this.addressForm.postalCode.trim(),
      country: this.addressForm.country.trim(),
    };
    if (
      [
        form.fullName,
        form.phone,
        form.line1,
        form.city,
        form.state,
        form.postalCode,
        form.country,
      ].some((value) => !value)
    ) {
      this.addressActionError.set(
        'Fill in each required address field. Spaces alone do not count as a value.',
      );
      return;
    }
    if (!/^\+?[0-9]{7,15}$/.test(form.phone)) {
      this.addressActionError.set(
        'Enter a phone number with 7–15 digits and an optional leading +.',
      );
      return;
    }
    if (!/^[1-9][0-9]{5}$/.test(form.postalCode)) {
      this.addressActionError.set('Enter a valid 6-digit Indian PIN code.');
      return;
    }
    const request =
      editingId === null
        ? this.addressService.createAddress(form)
        : this.addressService.updateAddress(editingId, form);
    this.addressSaving.set(true);
    request.subscribe({
      next: () => {
        this.addressSaving.set(false);
        this.addressFormVisible.set(false);
        this.editingAddressId.set(null);
        this.loadAddresses();
        this.toast.showSuccess(
          editingId === null ? 'Address saved.' : 'Address updated.',
        );
      },
      error: (error: Error) => {
        this.addressSaving.set(false);
        this.addressActionError.set(
          error.message ||
            'We could not save this address. Check the details and try again.',
        );
      },
    });
  }

  protected setDefaultAddress(addressId: number): void {
    this.addressSaving.set(true);
    this.addressActionError.set(null);
    this.addressService.setDefaultAddress(addressId).subscribe({
      next: () => {
        this.addressSaving.set(false);
        this.loadAddresses();
        this.toast.showSuccess('Default address updated.');
      },
      error: (error: Error) => {
        this.addressSaving.set(false);
        this.addressActionError.set(
          error.message || 'We could not change the default address.',
        );
      },
    });
  }

  protected deleteAddress(address: AddressDto): void {
    if (!window.confirm(`Delete the saved address for ${address.fullName}?`)) {
      return;
    }
    this.addressSaving.set(true);
    this.addressActionError.set(null);
    this.addressService.deleteAddress(address.id).subscribe({
      next: () => {
        this.addressSaving.set(false);
        this.loadAddresses();
        this.toast.showInfo('Address deleted.');
      },
      error: (error: Error) => {
        this.addressSaving.set(false);
        this.addressActionError.set(
          error.message || 'We could not delete this address.',
        );
      },
    });
  }

  protected cancelAddressEdit(): void {
    this.addressFormVisible.set(false);
    this.editingAddressId.set(null);
    this.addressActionError.set(null);
  }

  protected loadAddresses(): void {
    this.addressesError.set(null);
    this.addressesLoading.set(true);
    this.addressService.listAddresses().subscribe({
      next: (addresses) => {
        this.addresses.set(addresses);
        this.addressesLoading.set(false);
      },
      error: (error: Error) => {
        this.addressesLoading.set(false);
        this.addressesError.set(
          error.message || 'We could not load your saved addresses.',
        );
      },
    });
  }

  private emptyAddressForm(isDefault: boolean): AddressCreateForm {
    return {
      fullName: '',
      phone: '',
      line1: '',
      line2: '',
      landmark: '',
      city: '',
      state: '',
      postalCode: '',
      country: 'India',
      isDefault,
    };
  }

  protected save(): void {
    this.profileSaveError.set(null);
    const name = this.fullName.trim();
    const normalizedPhone = this.phone.trim();
    if (name.length < 2 || name.length > 100) {
      this.profileSaveError.set('Enter a name between 2 and 100 characters.');
      return;
    }
    if (normalizedPhone && !/^\+?[0-9]{7,15}$/.test(normalizedPhone)) {
      this.profileSaveError.set(
        'Enter a phone number with 7–15 digits and an optional leading +.',
      );
      return;
    }
    if (
      this.auth.currentUser()?.twoFactorEnabled &&
      !this.twoFactorEnabled &&
      !this.currentPassword
    ) {
      this.profileSaveError.set(
        'Enter your current password to turn off sign-in verification.',
      );
      return;
    }
    const payload: UserProfileUpdateForm = {
      fullName: name,
      phone: normalizedPhone,
      twoFactorEnabled: this.twoFactorEnabled,
      ...(this.auth.currentUser()?.twoFactorEnabled && !this.twoFactorEnabled
        ? { currentPassword: this.currentPassword }
        : {}),
    };
    this.saving.set(true);
    this.auth.updateCurrentUserProfile(payload).subscribe({
      next: () => {
        this.saving.set(false);
        this.currentPassword = '';
        this.toast.showSuccess('Account settings saved.');
      },
      error: (error: Error) => {
        this.saving.set(false);
        this.profileSaveError.set(
          error.message ||
            'We could not save your account settings. Try again.',
        );
      },
    });
  }
}
