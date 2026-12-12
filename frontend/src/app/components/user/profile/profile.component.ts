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
  imports: [FormsModule, DatePipe, RouterLink],
  template: `
    <div class="container-app profile-page">
      <header class="profile-page-heading">
        <h1>Personal details</h1>
        <p>
          Manage your profile, delivery addresses, security, and support in one
          place.
        </p>
      </header>
      <nav class="account-nav" aria-label="Account sections">
        <a href="#profile-settings" aria-current="page">Profile</a>
        <a href="#addresses">Addresses</a>
        <a href="#support">Support tickets</a>
        <a routerLink="/cart" [queryParams]="{ tab: 'wishlist' }">Saved items</a>
        <a routerLink="/orders">Orders</a>
      </nav>
      <main class="account-content">
        <section
          id="profile-settings"
          class="card profile-card"
          aria-labelledby="profile-title"
        >
          <h2 id="profile-title">Your account settings</h2>
          <p>
            Update your name, contact number, and sign-in verification
            preference.
          </p>
          @if (loading()) {
            <p role="status" aria-live="polite"></p>
          } @else if (profileError()) {
            <div class="inline-error" role="alert">
              <p>{{ profileError() }}</p>
              <button
                class="btn btn-secondary"
                type="button"
                (click)="loadProfile()"
              >
                Try again
              </button>
            </div>
          } @else {
            <form (ngSubmit)="save()">
              @if (profileSaveError()) {
                <div class="inline-error" role="alert">
                  {{ profileSaveError() }}
                </div>
              }
              <div class="form-field">
                <label for="profile-name">Full name</label>
                <input
                  id="profile-name"
                  name="fullName"
                  autocomplete="name"
                  [(ngModel)]="fullName"
                  minlength="2"
                  maxlength="100"
                  required
                />
              </div>
              <div class="form-field">
                <label for="profile-email">Email</label>
                <input
                  id="profile-email"
                  name="email"
                  type="email"
                  autocomplete="email"
                  [value]="auth.currentUser()?.email ?? ''"
                  disabled
                />
                <small
                  >Email changes require a verified account recovery
                  flow.</small
                >
              </div>
              <div class="form-field">
                <label for="profile-phone">Phone (optional)</label>
                <input
                  id="profile-phone"
                  name="phone"
                  type="tel"
                  autocomplete="tel"
                  inputmode="tel"
                  [(ngModel)]="phone"
                  maxlength="20"
                  pattern="^\\+?[0-9]{7,15}$"
                />
                <small>Enter 7–15 digits, with an optional leading +.</small>
              </div>
              <label class="profile-security-option">
                <input
                  type="checkbox"
                  name="twoFactorEnabled"
                  [(ngModel)]="twoFactorEnabled"
                />
                Require a verification code when signing in
              </label>
              @if (auth.currentUser()?.twoFactorEnabled && !twoFactorEnabled) {
                <div class="form-field">
                  <label for="profile-password">Current password</label>
                  <input
                    id="profile-password"
                    name="currentPassword"
                    type="password"
                    [(ngModel)]="currentPassword"
                    autocomplete="current-password"
                    required
                  />
                  <small>Required to turn off two-step verification.</small>
                </div>
              }
              <button
                class="btn btn-primary"
                type="submit"
                [disabled]="saving()"
                [attr.aria-busy]="saving()"
              >
                {{ saving() ? 'Saving…' : 'Save account settings' }}
              </button>
              @if (saving()) {
                <p role="status" aria-live="polite">
                  Saving your account settings…
                </p>
              }
            </form>
          }
        </section>

        <section
          class="card profile-card"
          aria-labelledby="change-password-title"
        >
          <h2 id="change-password-title">Change password</h2>
          <p>
            Update your account password. Active sessions on other devices will
            be signed out.
          </p>
          <form (ngSubmit)="submitChangePassword()">
            @if (passwordError()) {
              <div class="inline-error" role="alert">{{ passwordError() }}</div>
            }
            @if (passwordSuccess()) {
              <div class="inline-success" role="status">
                {{ passwordSuccess() }}
              </div>
            }
            <div class="form-field">
              <label for="change-current-password">Current password</label>
              <input
                id="change-current-password"
                name="changeCurrentPassword"
                type="password"
                [(ngModel)]="changeCurrentPassword"
                autocomplete="current-password"
                required
              />
            </div>
            <div class="grid-2">
              <div class="form-field">
                <label for="change-new-password"
                  >New password (min 8 characters)</label
                >
                <input
                  id="change-new-password"
                  name="changeNewPassword"
                  type="password"
                  [(ngModel)]="changeNewPassword"
                  autocomplete="new-password"
                  minlength="8"
                  maxlength="72"
                  required
                />
              </div>
              <div class="form-field">
                <label for="change-confirm-password"
                  >Confirm new password</label
                >
                <input
                  id="change-confirm-password"
                  name="changeConfirmPassword"
                  type="password"
                  [(ngModel)]="changeConfirmPassword"
                  autocomplete="new-password"
                  minlength="8"
                  maxlength="72"
                  required
                />
              </div>
            </div>
            <button
              class="btn btn-secondary"
              type="submit"
              [disabled]="passwordSaving()"
              [attr.aria-busy]="passwordSaving()"
            >
              {{ passwordSaving() ? 'Updating password…' : 'Update password' }}
            </button>
          </form>
        </section>

        <section
          id="addresses"
          class="card address-card"
          aria-labelledby="addresses-title"
        >
          <div class="address-heading">
            <div>
              <h2 id="addresses-title">Your saved addresses</h2>
              <p>Manage delivery addresses used during checkout.</p>
            </div>
            @if (!addressFormVisible()) {
              <button
                class="btn btn-secondary"
                type="button"
                (click)="openNewAddress()"
              >
                Add address
              </button>
            }
          </div>

          @if (addressesLoading()) {
            <p role="status" aria-live="polite">Loading saved addresses…</p>
          } @else if (addressesError()) {
            <div class="inline-error" role="alert">
              <p>{{ addressesError() }}</p>
              <button
                class="btn btn-secondary"
                type="button"
                (click)="loadAddresses()"
              >
                Try again
              </button>
            </div>
          } @else if (addresses().length === 0 && !addressFormVisible()) {
            <div class="address-empty">
              <p>No saved addresses yet.</p>
              <p>Add a delivery address to make checkout faster.</p>
              <button
                class="btn btn-primary"
                type="button"
                (click)="openNewAddress()"
              >
                Add your first address
              </button>
            </div>
          }
          @if (addressActionError() && !addressFormVisible()) {
            <div class="inline-error" role="alert">
              {{ addressActionError() }}
            </div>
          }

          @if (addressFormVisible()) {
            <form class="address-form" (ngSubmit)="saveAddress()">
              <h3>
                {{
                  editingAddressId() === null
                    ? 'Add delivery address'
                    : 'Edit delivery address'
                }}
              </h3>
              @if (addressActionError()) {
                <div class="inline-error" role="alert">
                  {{ addressActionError() }}
                </div>
              }
              <div class="grid-2">
                <div class="form-field">
                  <label for="saved-addr-name">Full Name</label>
                  <input
                    id="saved-addr-name"
                    autocomplete="name"
                    [(ngModel)]="addressForm.fullName"
                    name="addressFullName"
                    minlength="2"
                    maxlength="100"
                    required
                  />
                </div>
                <div class="form-field">
                  <label for="saved-addr-phone">Phone</label>
                  <input
                    id="saved-addr-phone"
                    type="tel"
                    autocomplete="tel"
                    inputmode="tel"
                    [(ngModel)]="addressForm.phone"
                    name="addressPhone"
                    maxlength="20"
                    pattern="^\\+?[0-9]{7,15}$"
                    required
                  />
                </div>
              </div>
              <div class="form-field">
                <label for="saved-addr-line1">Address Line 1</label>
                <input
                  id="saved-addr-line1"
                  autocomplete="address-line1"
                  [(ngModel)]="addressForm.line1"
                  name="addressLine1"
                  minlength="2"
                  maxlength="255"
                  required
                />
              </div>
              <div class="grid-2">
                <div class="form-field">
                  <label for="saved-addr-line2">Address Line 2</label>
                  <input
                    id="saved-addr-line2"
                    autocomplete="address-line2"
                    [(ngModel)]="addressForm.line2"
                    name="addressLine2"
                    maxlength="255"
                  />
                </div>
                <div class="form-field">
                  <label for="saved-addr-landmark">Landmark</label>
                  <input
                    id="saved-addr-landmark"
                    [(ngModel)]="addressForm.landmark"
                    name="addressLandmark"
                    maxlength="255"
                  />
                </div>
              </div>
              <div class="grid-3">
                <div class="form-field">
                  <label for="saved-addr-city">City</label>
                  <input
                    id="saved-addr-city"
                    autocomplete="address-level2"
                    [(ngModel)]="addressForm.city"
                    name="addressCity"
                    minlength="2"
                    maxlength="100"
                    required
                  />
                </div>
                <div class="form-field">
                  <label for="saved-addr-state">State</label>
                  <input
                    id="saved-addr-state"
                    autocomplete="address-level1"
                    [(ngModel)]="addressForm.state"
                    name="addressState"
                    minlength="2"
                    maxlength="100"
                    required
                  />
                </div>
                <div class="form-field">
                  <label for="saved-addr-pin">Postal Code</label>
                  <input
                    id="saved-addr-pin"
                    autocomplete="postal-code"
                    [(ngModel)]="addressForm.postalCode"
                    name="addressPostalCode"
                    inputmode="numeric"
                    pattern="^[1-9][0-9]{5}$"
                    maxlength="6"
                    required
                  />
                </div>
              </div>
              <div class="grid-2">
                <div class="form-field">
                  <label for="saved-addr-country">Country</label>
                  <input
                    id="saved-addr-country"
                    autocomplete="country-name"
                    [(ngModel)]="addressForm.country"
                    name="addressCountry"
                    maxlength="100"
                    required
                  />
                </div>
                <label class="default-address-option">
                  <input
                    type="checkbox"
                    [(ngModel)]="addressForm.isDefault"
                    name="addressIsDefault"
                  />
                  Set as default delivery address
                </label>
              </div>
              <div class="address-actions">
                <button
                  class="btn btn-primary"
                  type="submit"
                  [disabled]="addressSaving()"
                  [attr.aria-busy]="addressSaving()"
                >
                  {{
                    addressSaving()
                      ? 'Saving…'
                      : editingAddressId() === null
                        ? 'Save address'
                        : 'Save address changes'
                  }}
                </button>
                <button
                  class="btn btn-secondary"
                  type="button"
                  (click)="cancelAddressEdit()"
                >
                  Cancel
                </button>
              </div>
            </form>
          }

          @if (addresses().length > 0) {
            <div class="saved-address-list">
              @for (address of addresses(); track address.id) {
                <article
                  class="saved-address"
                  [attr.data-address-id]="address.id"
                >
                  <div>
                    <strong>{{ address.fullName }}</strong>
                    @if (address.isDefault) {
                      <span class="badge badge-info">Default</span>
                    }
                    <p>
                      {{ address.line1 }}
                      @if (address.line2) {
                        , {{ address.line2 }}
                      }
                    </p>
                    @if (address.landmark) {
                      <p>{{ address.landmark }}</p>
                    }
                    <p>
                      {{ address.city }}, {{ address.state }}
                      {{ address.postalCode }}, {{ address.country }}
                    </p>
                    <p>Phone: {{ address.phone }}</p>
                  </div>
                  <div class="address-actions">
                    @if (!address.isDefault) {
                      <button
                        class="btn btn-secondary"
                        type="button"
                        [disabled]="addressSaving()"
                        (click)="setDefaultAddress(address.id)"
                      >
                        Make default
                      </button>
                    }
                    <button
                      class="btn btn-secondary"
                      type="button"
                      [disabled]="addressSaving()"
                      (click)="editAddress(address)"
                    >
                      Edit
                    </button>
                    <button
                      class="btn btn-danger"
                      type="button"
                      [disabled]="addressSaving()"
                      (click)="deleteAddress(address)"
                    >
                      Delete
                    </button>
                  </div>
                </article>
              }
            </div>
          }
        </section>

        <section
          class="card address-card"
          aria-labelledby="notifications-title"
        >
          <div class="address-heading">
            <div>
              <h2 id="notifications-title">Order notifications</h2>
              <p>
                Recent updates for your placed, shipped, and delivered orders.
              </p>
            </div>
            <button
              class="btn btn-secondary"
              type="button"
              [disabled]="notificationsLoading()"
              (click)="loadNotifications()"
            >
              Refresh
            </button>
          </div>
          @if (notificationsLoading()) {
            <p role="status" aria-live="polite">Loading notifications…</p>
          } @else if (notificationsError()) {
            <div class="inline-error" role="alert">
              <p>{{ notificationsError() }}</p>
              <button
                class="btn btn-secondary"
                type="button"
                (click)="loadNotifications()"
              >
                Try again
              </button>
            </div>
          } @else if (notifications().length === 0) {
            <p>No order notifications yet.</p>
          } @else {
            <div class="saved-address-list">
              @for (item of notifications(); track item.id) {
                <article class="saved-address">
                  <div>
                    <strong>{{ item.subject }}</strong>
                    <span class="badge badge-info">{{ item.eventType }}</span>
                    <p>{{ item.message }}</p>
                    <small>{{ item.createdAt | date: 'medium' }}</small>
                  </div>
                </article>
              }
            </div>
          }
        </section>

        <section
          id="support"
          class="card address-card"
          aria-labelledby="support-tickets-title"
        >
          <div class="address-heading">
            <div>
              <h2 id="support-tickets-title">Support &amp; helpdesk tickets</h2>
              <p>
                Open a support ticket for order, payment, or delivery
                assistance.
              </p>
            </div>
            @if (!ticketFormVisible()) {
              <button
                class="btn btn-secondary"
                type="button"
                (click)="ticketFormVisible.set(true)"
              >
                New support ticket
              </button>
            }
          </div>

          @if (ticketFormVisible()) {
            <form class="address-form" (ngSubmit)="submitSupportTicket()">
              <h3>Open support ticket</h3>
              <div class="grid-2">
                <div class="form-field">
                  <label for="ticket-category">Ticket category</label>
                  <select
                    id="ticket-category"
                    name="ticketCategory"
                    [(ngModel)]="ticketCategory"
                    required
                  >
                    <option value="ORDER_ISSUE">Order issue</option>
                    <option value="PAYMENT_ISSUE">Payment issue</option>
                    <option value="DELIVERY_DELAY">Delivery delay</option>
                    <option value="PRODUCT_QUESTION">Product question</option>
                    <option value="GENERAL">General support</option>
                  </select>
                </div>
                <div class="form-field">
                  <label for="ticket-priority">Ticket priority</label>
                  <select
                    id="ticket-priority"
                    name="ticketPriority"
                    [(ngModel)]="ticketPriority"
                  >
                    <option value="LOW">Low</option>
                    <option value="MEDIUM">Normal</option>
                    <option value="HIGH">High</option>
                    <option value="URGENT">Urgent</option>
                  </select>
                </div>
              </div>
              <div class="form-field">
                <label for="ticket-subject">Ticket subject</label>
                <input
                  id="ticket-subject"
                  name="ticketSubject"
                  [(ngModel)]="ticketSubject"
                  maxlength="150"
                  required
                  placeholder="Brief summary of your issue"
                />
              </div>
              <div class="form-field">
                <label for="ticket-message">Ticket message</label>
                <textarea
                  id="ticket-message"
                  name="ticketMessage"
                  rows="3"
                  [(ngModel)]="ticketMessage"
                  maxlength="2000"
                  required
                  placeholder="Describe how our team can help"
                ></textarea>
              </div>
              <div class="address-actions">
                <button class="btn btn-primary" type="submit">
                  Submit support ticket
                </button>
                <button
                  class="btn btn-secondary"
                  type="button"
                  (click)="ticketFormVisible.set(false)"
                >
                  Cancel
                </button>
              </div>
            </form>
          }

          @if (ticketsLoading()) {
            <p role="status" aria-live="polite">Loading support tickets…</p>
          } @else if (ticketsError()) {
            <div class="inline-error" role="alert">
              <p>{{ ticketsError() }}</p>
              <button
                class="btn btn-secondary"
                type="button"
                (click)="loadSupportTickets()"
              >
                Try again
              </button>
            </div>
          } @else if (tickets().length === 0) {
            <p>No support tickets opened yet.</p>
          } @else {
            <div class="saved-address-list">
              @for (ticket of tickets(); track ticket.id) {
                <article class="saved-address">
                  <div>
                    <p>
                      <strong>{{ ticket.ticketNumber }}</strong> —
                      {{ ticket.subject }}
                    </p>
                    <p>
                      {{ ticketCategoryLabel(ticket.category) }} ·
                      {{ ticketPriorityLabel(ticket.priority) }} ·
                      <strong>{{ ticketStatusLabel(ticket.status) }}</strong>
                    </p>
                    @if (ticket.resolutionNote) {
                      <p>
                        <small>Resolution: {{ ticket.resolutionNote }}</small>
                      </p>
                    }
                  </div>
                  <div class="address-actions">
                    <button
                      class="btn btn-secondary"
                      type="button"
                      (click)="selectSupportTicket(ticket.id)"
                    >
                      View thread
                    </button>
                  </div>
                </article>
              }
            </div>
          }

          @if (selectedTicket(); as active) {
            <div
              class="address-form"
              aria-label="Selected support ticket thread"
            >
              <div class="address-heading">
                <div>
                  <h3>{{ active.ticketNumber }} — {{ active.subject }}</h3>
                  <p>
                    Status:
                    <strong>{{ ticketStatusLabel(active.status) }}</strong> ·
                    Priority: {{ ticketPriorityLabel(active.priority) }}
                  </p>
                </div>
                @if (active.status !== 'CLOSED') {
                  <button
                    class="btn btn-secondary"
                    type="button"
                    (click)="closeSupportTicket(active.id)"
                  >
                    Close ticket
                  </button>
                }
              </div>
              <div class="saved-address-list">
                @for (msg of active.messages ?? []; track msg.id) {
                  <div class="saved-address">
                    <div>
                      <p>
                        <strong
                          >{{ msg.senderName }} ({{ msg.senderRole }})</strong
                        >
                        · <small>{{ msg.createdAt | date: 'short' }}</small>
                      </p>
                      <p>{{ msg.message }}</p>
                    </div>
                  </div>
                }
              </div>
              @if (active.status !== 'CLOSED') {
                <form (ngSubmit)="replySupportTicket(active.id)">
                  <div class="form-field">
                    <label for="ticket-reply">Reply message</label>
                    <textarea
                      id="ticket-reply"
                      name="ticketReplyMessage"
                      rows="2"
                      [(ngModel)]="ticketReplyMessage"
                      maxlength="2000"
                      required
                      placeholder="Write a follow-up message"
                    ></textarea>
                  </div>
                  <button class="btn btn-primary" type="submit">
                    Send reply
                  </button>
                </form>
              }
            </div>
          }
        </section>
      </main>
    </div>
  `,
  styles: [
    `
      .profile-page {
        display: grid;
        gap: var(--space-4);
        padding-block: var(--space-5) var(--space-8);
      }
      .profile-card,
      .address-card {
        width: 100%;
        max-width: 56rem;
        margin: 0 auto;
        padding: var(--space-5);
      }
      .profile-card h2 {
        margin-top: 0;
      }
      .profile-card form {
        display: grid;
        gap: var(--space-3);
        margin-top: var(--space-4);
      }
      .profile-card input:not([type='checkbox']) {
        width: 100%;
      }
      .profile-card input:not([type='checkbox']),
      .address-form input {
        min-height: 44px;
      }
      .profile-security-option,
      .default-address-option {
        display: flex;
        align-items: center;
        gap: var(--space-2);
      }
      .profile-security-option input,
      .default-address-option input {
        width: 20px;
        height: 20px;
        flex: 0 0 auto;
      }
      .address-heading,
      .saved-address,
      .address-actions {
        display: flex;
        align-items: center;
        justify-content: space-between;
        gap: var(--space-3);
      }
      .address-heading {
        margin-bottom: var(--space-4);
      }
      .address-heading h2,
      .address-heading p,
      .saved-address p {
        margin: var(--space-1) 0;
      }
      .address-form {
        display: grid;
        gap: var(--space-3);
        padding: var(--space-4);
        border: 1px solid var(--brand-border);
        border-radius: var(--radius-md);
        margin-block: var(--space-4);
        background: var(--brand-surface-muted);
      }
      .default-address-option {
        padding-top: var(--space-4);
      }
      .saved-address-list {
        display: grid;
        gap: var(--space-3);
        margin-top: var(--space-4);
      }
      .saved-address {
        align-items: flex-start;
        padding: var(--space-4);
        border: 1px solid var(--brand-border);
        border-radius: var(--radius-md);
        background: var(--brand-surface);
        transition:
          border-color 0.16s ease,
          box-shadow 0.16s ease;
      }
      .saved-address:hover {
        border-color: var(--brand-accent);
        box-shadow: var(--shadow-card);
      }
      .address-empty {
        padding: var(--space-5);
        border: 1px dashed var(--brand-border);
        border-radius: var(--radius-md);
        text-align: center;
      }
      .address-empty p:first-child {
        margin-top: 0;
        font-weight: 700;
      }
      .inline-error {
        padding: var(--space-3);
        border: 1px solid var(--color-error);
        border-radius: var(--radius-sm);
        color: var(--color-error);
        background: var(--color-error-bg);
      }
      .inline-success {
        padding: var(--space-3);
        border: 1px solid var(--color-success, #067647);
        border-radius: var(--radius-sm);
        color: var(--color-success, #067647);
        background: var(--color-success-bg, #ecfdf3);
      }
      .inline-error p {
        margin: 0 0 var(--space-2);
      }
      .profile-page button {
        min-height: 44px;
      }
      .profile-card,
      .address-card {
        border-radius: var(--radius-lg);
        box-shadow: var(--shadow-card);
      }
      .profile-card h2,
      .address-heading h2 {
        color: var(--brand-ink);
      }
      .profile-page :is(input, textarea, select, button):focus-visible {
        outline: 2px solid var(--brand-accent);
        outline-offset: 2px;
        box-shadow: var(--focus-ring);
      }
      .profile-page button {
        touch-action: manipulation;
      }
      .profile-page {
        max-width: 960px;
      }
      .profile-page-heading {
        max-width: 56rem;
        width: 100%;
        margin: 0 auto;
      }
      .profile-page-heading h1 {
        margin: 0;
        color: var(--brand-ink);
        font-family: var(--font-display);
        font-size: var(--text-2xl);
        letter-spacing: -0.03em;
      }
      .profile-page-heading > p:last-child {
        margin: var(--space-2) 0 0;
        color: var(--brand-text-muted);
      }
      .profile-card,
      .address-card {
        border-color: var(--brand-border);
      }
      .profile-card h2,
      .address-heading h2 {
        font-family: var(--font-display);
      }
      .profile-card > p,
      .address-heading p {
        color: var(--brand-text-muted);
      }
      .saved-address {
        border-radius: var(--radius-md);
        box-shadow: none;
      }
      .saved-address:hover {
        box-shadow: var(--shadow-raised);
      }
      .profile-page :is(input:not([type='checkbox']), textarea, select) {
        border-radius: var(--radius-sm);
      }
      .profile-page {
        max-width: 1280px;
        grid-template-columns: 200px minmax(0, 1fr);
        align-items: start;
        gap: var(--space-6);
      }
      .profile-page-heading {
        grid-column: 1 / -1;
        max-width: none;
      }
      .profile-card,
      .address-card {
        max-width: none;
        margin: 0;
      }
      .account-nav {
        position: sticky;
        top: 112px;
        grid-column: 1;
        display: grid;
        align-content: start;
        gap: var(--space-1);
      }
      .account-nav a {
        display: flex;
        align-items: center;
        min-height: 44px;
        padding: 0 var(--space-3);
        border-radius: var(--radius-sm);
        color: var(--brand-text-muted);
        font-size: var(--text-sm);
        font-weight: 600;
        text-decoration: none;
      }
      .account-nav a:hover,
      .account-nav a[aria-current='page'] {
        background: var(--brand-accent-soft);
        color: var(--brand-accent-strong);
      }
      .account-content {
        grid-column: 2;
        display: grid;
        min-width: 0;
        gap: var(--space-6);
      }
      .profile-card,
      .address-card {
        padding: 0 0 var(--space-6);
        border: 0;
        border-bottom: 1px solid var(--brand-border);
        border-radius: 0;
        box-shadow: none;
        background: transparent;
      }
      .profile-card > h2 {
        color: var(--brand-ink);
        font: 700 var(--text-lg) / 1.3 var(--font-display);
      }
      .address-heading {
        align-items: flex-start;
      }
      .address-card:nth-of-type(3),
      .address-card:nth-of-type(4),
      .address-card:nth-of-type(5) {
        grid-column: auto;
      }
      @media (max-width: 640px) {
        .profile-page {
          grid-template-columns: minmax(0, 1fr);
          gap: var(--space-4);
        }
        .profile-page-heading,
        .account-nav,
        .account-content {
          grid-column: 1;
        }
        .account-nav {
          position: static;
          display: flex;
          flex-wrap: nowrap;
          gap: var(--space-2);
          overflow-x: auto;
          border-bottom: 1px solid var(--brand-border);
          padding-bottom: var(--space-2);
        }
        .account-nav a {
          flex: 0 0 auto;
          white-space: nowrap;
        }
        .account-nav a {
          padding-inline: var(--space-2);
        }
        .account-content {
          gap: var(--space-5);
        }
        .profile-card,
        .address-card {
          padding: var(--space-4);
        }
        .address-heading,
        .saved-address {
          align-items: stretch;
          flex-direction: column;
        }
        .address-actions {
          flex-wrap: wrap;
        }
        .address-actions > button {
          flex: 1 1 calc(50% - var(--space-2));
        }
      }
    `,
  ],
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
