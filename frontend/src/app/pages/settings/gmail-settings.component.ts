import { ChangeDetectionStrategy, Component, DestroyRef, InjectionToken, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { DOCUMENT, isPlatformBrowser } from '@angular/common';
import { COMMA, ENTER, SPACE } from '@angular/cdk/keycodes';
import { FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatChipInputEvent, MatChipsModule } from '@angular/material/chips';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { Api } from '../../core/api.service';
import { METHOD_SHORT, fmtTime, intervalLabel, isoFromDate, plural, relTime, rs } from '../../core/format';
import { GmailActivity, GmailMessage, GmailSender, GmailSettings, PaymentMethod } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { confirm } from '../../shared/confirm.dialog';
import { openPaymentDialog, paymentToast } from '../../shared/payment.dialog';
import { RsPipe } from '../../shared/pipes';

/** Sends the browser to Google's consent screen. A token so tests can stop the page from navigating away. */
export const BROWSER_REDIRECT = new InjectionToken<(url: string) => void>('BROWSER_REDIRECT', {
  providedIn: 'root',
  factory: () => {
    const doc = inject(DOCUMENT);
    return (url: string) => doc.location.assign(url);
  },
});

export const KEYWORD_PATTERN = /^[a-z0-9]{3,20}$/i;
const MAX_KEYWORDS = 5;
const MAX_SENDERS = 10;

type SenderForm = FormGroup<{ address: FormControl<string>; method: FormControl<PaymentMethod>; includesRemarks: FormControl<boolean> }>;
type Tone = 'ok' | 'warn' | 'danger' | 'plain';

@Component({
  selector: 'll-gmail-settings',
  standalone: true,
  imports: [ReactiveFormsModule, MatButtonModule, MatCheckboxModule, MatChipsModule, MatFormFieldModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, MatSelectModule, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (settings(); as s) {
      <section class="sheet">
        <div class="sheet-head"><h2>Automatic payment checks</h2><span class="small muted">Gmail</span></div>
        @if (!s.available) {
          <div class="sheet-body">
            <p class="muted">Automatic payment checks aren't set up on this server yet.</p>
          </div>
        } @else {
          <div class="sheet-body">
            <p [class]="'state tone-' + state().tone" data-testid="gmail-state">
              <mat-icon aria-hidden="true">{{ state().icon }}</mat-icon><b>{{ state().title }}</b>
            </p>
            @if (s.status === 'NEEDS_RECONNECT') {
              <p class="note" role="alert"><mat-icon aria-hidden="true">error</mat-icon>
                <span>{{ s.lastError || 'Gmail access stopped.' }} Emails that arrived in the meantime are caught up once you reconnect.</span></p>
            } @else if (s.monitoring && s.lastError) {
              <p class="note" role="status"><mat-icon aria-hidden="true">sync_problem</mat-icon>
                <span>The last check failed: {{ s.lastError }} It tries again on its own.</span></p>
            }
            <p class="lede">{{ state().text }}</p>

            @if (s.status === 'DISCONNECTED') {
              <ol class="how">
                <li>Connect the Gmail inbox that gets your bank or wallet alerts. LunchLedger only asks to <b>read</b> email; it never sends, changes or deletes any.</li>
                <li>List the alert senders below, such as your bank's alert address, and the kind of payment each one is.</li>
                <li>Friends write <b>“{{ keywords()[0] || 'lunchledger' }} their-username”</b> in the payment remarks. A matching alert is recorded on their tab; anything doubtful waits for you under Needs review.</li>
              </ol>
              <p class="small muted">Only emails received after you finish setting up are read, and only from the senders you list.</p>
            } @else {
              <dl class="facts">
                <div><dt>Gmail</dt><dd>{{ s.gmailAddress }}</dd></div>
                @if (s.monitoringSince) { <div><dt>Reading email since</dt><dd class="num">{{ fmtTime(s.monitoringSince) }}</dd></div> }
                @if (s.status === 'ACTIVE') {
                  <div><dt>Last check</dt><dd>{{ relTime(s.lastSyncAt, now()) }}@if (s.lastSyncAt && !s.lastError && s.lastRunCredited !== null && s.lastRunCredited !== undefined) { · {{ runSummary(s) }} }</dd></div>
                  <div><dt>Last successful check</dt><dd>{{ relTime(s.lastSuccessAt, now()) }}</dd></div>
                  @if (s.monitoring && s.nextSyncAt) { <div><dt>Next check</dt><dd>{{ relTime(s.nextSyncAt, now()) }}</dd></div> }
                }
              </dl>
            }

            <div class="actions">
              @if (s.status === 'DISCONNECTED') {
                <button mat-flat-button (click)="connect()" [disabled]="busy()"><mat-icon>mail</mat-icon>Connect Gmail</button>
              } @else if (s.status === 'NEEDS_RECONNECT') {
                <button mat-flat-button (click)="connect()" [disabled]="busy()"><mat-icon>link</mat-icon>Reconnect Gmail</button>
                <button mat-button (click)="disconnect()" [disabled]="busy()">Disconnect</button>
              } @else {
                @if (s.monitoring) {
                  <button mat-stroked-button (click)="checkNow()" [disabled]="busy() || coolingDown()"><mat-icon>refresh</mat-icon>Check now</button>
                }
                <button mat-button (click)="disconnect()" [disabled]="busy()">Disconnect</button>
                @if (coolingDown()) { <span class="small muted">Can check again {{ relTime(s.checkAvailableAt, now()) }}</span> }
              }
            </div>
          </div>

          <form class="sheet-body settings" [formGroup]="form" (ngSubmit)="save()">
            <h3>What to look for</h3>
            <mat-form-field class="full">
              <mat-label>Keywords</mat-label>
              <mat-chip-grid #kw aria-label="Keywords">
                @for (k of keywords(); track k) {
                  <mat-chip-row (removed)="removeKeyword(k)">{{ k }}
                    <button matChipRemove [attr.aria-label]="'Remove ' + k"><mat-icon>cancel</mat-icon></button>
                  </mat-chip-row>
                }
                <input placeholder="Add a keyword" [matChipInputFor]="kw" [matChipInputSeparatorKeyCodes]="separators"
                       [matChipInputAddOnBlur]="true" (matChipInputTokenEnd)="addKeyword($event)" maxlength="20" data-testid="keyword-input">
              </mat-chip-grid>
              <mat-hint>Remarks must have a keyword then the payer's LunchLedger username, like “{{ keywords()[0] || 'lunchledger' }} ram90”.</mat-hint>
            </mat-form-field>
            @if (keywordError()) { <p class="full err" role="alert">{{ keywordError() }}</p> }

            <h3>Alert senders</h3>
            <p class="small muted full">Only email from these addresses is read. Banks that leave the remarks out of their alerts can't be matched to a person: turn off “Alerts show remarks” and every credit from them waits in Needs review with its amount.</p>
            <div class="senders full" formArrayName="senders">
              @for (g of senders.controls; track g; let i = $index) {
                <div class="sender" [formGroupName]="i">
                  <mat-form-field>
                    <mat-label>Sender email</mat-label>
                    <input matInput formControlName="address" type="email" autocapitalize="none" placeholder="alerts@yourbank.com.np" maxlength="255">
                    @if (g.controls.address.invalid) { <mat-error>Enter the sender's email address</mat-error> }
                  </mat-form-field>
                  <mat-form-field class="method">
                    <mat-label>Record as</mat-label>
                    <mat-select formControlName="method">
                      @for (m of methods; track m) { <mat-option [value]="m">{{ methodLabel(m) }}</mat-option> }
                    </mat-select>
                  </mat-form-field>
                  <mat-checkbox formControlName="includesRemarks">Alerts show remarks</mat-checkbox>
                  <button type="button" mat-icon-button (click)="removeSender(i)" [attr.aria-label]="'Remove sender ' + (g.controls.address.value || (i + 1))">
                    <mat-icon>delete</mat-icon>
                  </button>
                </div>
              }
              @if (senders.length < maxSenders) {
                <button type="button" mat-button class="add" (click)="addSender()"><mat-icon>add</mat-icon>Add sender</button>
              }
            </div>

            <h3>How often</h3>
            <mat-form-field class="interval">
              <mat-label>Check Gmail</mat-label>
              <mat-select formControlName="intervalMinutes">
                @for (m of s.intervalOptions; track m) { <mat-option [value]="m">{{ intervalLabel(m) }}</mat-option> }
              </mat-select>
            </mat-form-field>
            <p class="small muted full">Credits over {{ s.maxAutoAmount | rs }}, and alerts that Gmail can't confirm came from the bank (DKIM/DMARC), always wait for your review.</p>

            <div class="row full">
              @if (s.status === 'DISCONNECTED') {
                <button mat-stroked-button type="submit" [disabled]="saving()">Save settings</button>
              } @else {
                <button mat-flat-button type="submit" [disabled]="saving()">Save settings</button>
              }
            </div>
          </form>
        }
      </section>

      @if (s.available && (s.status !== 'DISCONNECTED' || review().length || recent().length)) {
        <section class="sheet" aria-labelledby="review-h">
          <div class="sheet-head"><h2 id="review-h">Needs review</h2>@if (review().length) { <span class="small muted">{{ plural(review().length, 'email') }}</span> }</div>
          <div class="ruled">
          @for (m of review(); track m.id) {
            <div class="ruled-row msg" data-testid="review-row">
              <mat-icon class="lead" aria-hidden="true">mark_email_unread</mat-icon>
              <div class="who">
                <b>@if (m.amount) { <span class="amt">{{ m.amount | rs }}</span> } @else { Amount unclear }@if (m.colleagueName) { · {{ m.colleagueName }} } @else if (m.username) { · “{{ m.username }}” }</b>
                <span class="why">{{ m.detail }}</span>
                <span>{{ m.sender }} · {{ fmtTime(m.receivedAt) }}@if (m.subject) { · {{ m.subject }} }</span>
              </div>
              <div class="acts">
                <button mat-stroked-button (click)="record(m)">Record payment</button>
                <button mat-button (click)="dismiss(m)">Dismiss</button>
                @if (m.gmailUrl) {
                  <a mat-icon-button [href]="m.gmailUrl" target="_blank" rel="noopener noreferrer" aria-label="Open the email in Gmail"><mat-icon>open_in_new</mat-icon></a>
                }
              </div>
            </div>
          }
          </div>
          @if (!review().length) {
            <p class="sheet-body muted small">Nothing to review. Alerts that can't be matched safely show up here.</p>
          }
        </section>

        @if (recent().length) {
          <section class="sheet" aria-labelledby="recent-h">
            <div class="sheet-head"><h2 id="recent-h">Recorded from email</h2></div>
            <div class="ruled">
            @for (m of recent(); track m.id) {
              <div class="ruled-row rec">
                <mat-icon class="lead" aria-hidden="true">{{ m.outcome === 'CREDITED' ? 'bolt' : 'how_to_reg' }}</mat-icon>
                <div class="who">
                  <b>{{ m.colleagueName || m.username || 'Payment' }}</b>
                  <span>{{ m.outcome === 'CREDITED' ? 'Automatic' : 'Recorded after review' }} · {{ m.sender }} · {{ fmtTime(m.receivedAt) }}</span>
                </div>
                <span class="fig paid num">@if (m.amount) { {{ m.amount | rs }} }</span>
              </div>
            }
            </div>
          </section>
        }
      }
    } @else {
      <div class="loading"><mat-spinner diameter="32" /></div>
    }
  `,
  styles: `
    :host { display: grid; gap: 20px; }
    .state { display: flex; align-items: center; gap: 6px; font-size: var(--t-md); }
    .state > mat-icon { width: 20px; height: 20px; font-size: 20px; }
    .tone-ok { color: var(--ok); } .tone-warn { color: var(--warn); } .tone-danger { color: var(--danger); } .tone-plain { color: var(--ink-2); }
    .lede { color: var(--ink-2); margin-top: 6px; }
    .note { display: flex; gap: 8px; align-items: flex-start; margin-top: 10px; padding: 10px 12px; border-radius: 10px;
      background: var(--danger-bg); color: var(--danger); font-size: var(--t-sm); }
    .note > mat-icon { width: 20px; height: 20px; font-size: 20px; flex: none; }
    .how { margin: 12px 0 8px; padding-left: 20px; display: grid; gap: 6px; color: var(--ink-2); }
    .facts { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 12px 20px; margin: 14px 0 0; }
    .facts dt { font-size: var(--t-sm); color: var(--ink-2); }
    .facts dd { margin: 0; overflow-wrap: anywhere; }
    .actions { margin-top: 16px; }
    .settings { border-top: 1px solid var(--rule); display: grid; grid-template-columns: minmax(0, 1fr); gap: 8px; }
    .settings h3 { font-size: var(--t-md); font-weight: 600; margin: 12px 0 4px; }
    .settings h3:first-child { margin-top: 0; }
    .err { color: var(--danger); font-size: var(--t-sm); }
    /* Form fields reserve no hint space (subscriptSizing: dynamic), so rows need their own gaps. */
    .senders { display: grid; gap: 12px; margin-top: 8px; }
    .sender { display: grid; grid-template-columns: minmax(0, 1fr) 160px auto 40px; gap: 12px; align-items: center; }
    .add { justify-self: start; }
    .interval { max-width: 320px; }
    .row { display: flex; justify-content: flex-end; margin-top: 8px; }
    .lead { justify-self: center; color: var(--ink-3); }
    .msg { grid-template-columns: 32px minmax(0, 1fr) auto; }
    .msg .who > .why { white-space: normal; }
    .msg .acts { display: flex; gap: 4px; align-items: center; flex-wrap: wrap; justify-content: flex-end; }
    .rec { grid-template-columns: 32px minmax(0, 1fr) auto; }
    .paid { color: var(--ok); font-weight: 600; }
    @media (max-width: 720px) {
      .sender { grid-template-columns: minmax(0, 1fr) 40px; gap: 14px 12px; padding-bottom: 12px; border-bottom: 1px solid var(--rule-soft); }
      .sender > mat-form-field:first-child { grid-column: 1 / -1; }
      .sender > .method { grid-column: 1 / -1; }
      .msg { grid-template-columns: 32px minmax(0, 1fr); }
      .msg .who > .why { white-space: normal; }
    .msg .acts { grid-column: 2; justify-content: flex-start; }
      .interval { max-width: none; }
    }
  `,
})
export class GmailSettingsComponent {
  private api = inject(Api);
  private toast = inject(Toast);
  private dialog = inject(MatDialog);
  private refresh = inject(RefreshService);
  private redirect = inject(BROWSER_REDIRECT);
  private fb = inject(FormBuilder);

  protected readonly separators = [ENTER, COMMA, SPACE] as const;
  protected readonly methods: PaymentMethod[] = ['BANK_TRANSFER', 'WALLET', 'CASH', 'OTHER'];
  protected readonly maxSenders = MAX_SENDERS;
  protected readonly fmtTime = fmtTime;
  protected readonly relTime = relTime;
  protected readonly intervalLabel = intervalLabel;
  protected readonly plural = plural;

  protected settings = signal<GmailSettings | null>(null);
  protected activity = signal<GmailActivity | null>(null);
  protected review = computed(() => this.activity()?.review ?? []);
  protected recent = computed(() => this.activity()?.recent ?? []);
  protected busy = signal(false);
  protected saving = signal(false);
  protected keywords = signal<string[]>([]);
  protected keywordError = signal<string | null>(null);
  protected now = signal(Date.now());
  protected coolingDown = computed(() => {
    const at = this.settings()?.checkAvailableAt;
    return !!at && Date.parse(at) > this.now();
  });

  protected senders = this.fb.array<SenderForm>([]);
  protected form = this.fb.nonNullable.group({ senders: this.senders, intervalMinutes: [15] });

  protected state = computed<{ tone: Tone; icon: string; title: string; text: string }>(() => {
    const s = this.settings();
    if (!s || s.status === 'DISCONNECTED') {
      return { tone: 'plain', icon: 'mail', title: 'Off', text: 'Let LunchLedger read your bank alerts and record payments from friends for you.' };
    }
    if (s.status === 'NEEDS_RECONNECT') {
      return { tone: 'danger', icon: 'link_off', title: 'Stopped: reconnect Gmail', text: 'Nothing is being checked until you reconnect.' };
    }
    if (!s.monitoring) {
      return { tone: 'warn', icon: 'pending', title: 'Connected, not checking yet', text: 'Add at least one alert sender below and save to start.' };
    }
    if (s.lastError) {
      return { tone: 'warn', icon: 'sync_problem', title: 'Checking, with problems', text: `Checking ${intervalLabel(s.intervalMinutes).toLowerCase()}.` };
    }
    return {
      tone: 'ok', icon: 'mark_email_read', title: `Checking ${intervalLabel(s.intervalMinutes).toLowerCase()}`,
      text: 'Payments that carry your keyword and a linked friend\'s username are recorded on their tab automatically.',
    };
  });

  constructor() {
    this.load();
    if (isPlatformBrowser(inject(PLATFORM_ID))) {
      const timer = setInterval(() => this.now.set(Date.now()), 5000);
      inject(DestroyRef).onDestroy(() => clearInterval(timer));
    }
  }

  load(): void {
    this.api.gmail().subscribe({
      next: (s) => {
        this.apply(s);
        if (s.available) this.loadActivity();
      },
      error: (e) => this.toast.error(e),
    });
  }

  private loadActivity(): void {
    this.api.gmailActivity().subscribe({ next: (a) => this.activity.set(a), error: (e) => this.toast.error(e) });
  }

  private apply(s: GmailSettings): void {
    this.settings.set(s);
    this.now.set(Date.now());
    this.keywords.set([...(s.keywords ?? [])]);
    this.keywordError.set(null);
    this.senders.clear();
    for (const x of s.senders ?? []) this.senders.push(this.senderGroup(x));
    if (!this.senders.length) this.senders.push(this.senderGroup());
    this.form.controls.intervalMinutes.setValue(s.intervalMinutes);
    this.form.markAsPristine();
  }

  private senderGroup(s?: GmailSender): SenderForm {
    return this.fb.nonNullable.group({
      address: [s?.address ?? '', [Validators.required, Validators.email, Validators.maxLength(255)]],
      method: [s?.method ?? ('BANK_TRANSFER' as PaymentMethod)],
      includesRemarks: [s?.includesRemarks ?? true],
    });
  }

  protected methodLabel(m: PaymentMethod): string { return METHOD_SHORT[m]; }

  protected runSummary(s: GmailSettings): string {
    const credited = s.lastRunCredited ?? 0;
    const review = s.lastRunReview ?? 0;
    if (!credited && !review) return 'nothing new';
    const parts: string[] = [];
    if (credited) parts.push(`${plural(credited, 'payment')} recorded`);
    if (review) parts.push(`${review} to review`);
    return parts.join(', ');
  }

  addKeyword(e: MatChipInputEvent): void {
    const k = (e.value || '').trim().toLowerCase();
    e.chipInput.clear();
    if (!k) return;
    if (!KEYWORD_PATTERN.test(k)) { this.keywordError.set('Keywords are 3–20 letters or numbers, no spaces.'); return; }
    if (this.keywords().includes(k)) { this.keywordError.set(null); return; }
    if (this.keywords().length >= MAX_KEYWORDS) { this.keywordError.set(`Use at most ${MAX_KEYWORDS} keywords.`); return; }
    this.keywords.update((list) => [...list, k]);
    this.keywordError.set(null);
  }

  removeKeyword(k: string): void {
    this.keywords.update((list) => list.filter((x) => x !== k));
  }

  addSender(): void {
    if (this.senders.length < MAX_SENDERS) this.senders.push(this.senderGroup());
  }

  removeSender(i: number): void {
    this.senders.removeAt(i);
    if (!this.senders.length) this.senders.push(this.senderGroup());
  }

  save(): void {
    if (!this.keywords().length) { this.keywordError.set('Add at least one keyword.'); return; }
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    const before = this.settings();
    this.saving.set(true);
    this.api.saveGmailSettings({
      keywords: this.keywords(),
      senders: v.senders.map((x) => ({ address: x.address.trim(), method: x.method, includesRemarks: x.includesRemarks })),
      intervalMinutes: v.intervalMinutes,
    }).subscribe({
      next: (s) => {
        this.saving.set(false);
        this.apply(s);
        this.toast.ok(!before?.monitoring && s.monitoring
          ? 'Saved. Payment alerts received from now on will be checked.'
          : 'Settings saved.');
      },
      error: (e) => { this.saving.set(false); this.toast.error(e); },
    });
  }

  connect(): void {
    this.busy.set(true);
    this.api.connectGmail().subscribe({
      next: (r) => this.redirect(r.authorizationUrl),
      error: (e) => { this.busy.set(false); this.toast.error(e); },
    });
  }

  disconnect(): void {
    confirm(this.dialog, {
      title: 'Disconnect Gmail?',
      message: 'LunchLedger stops checking and gives up its access to your Gmail. Your senders and keywords are kept. If you connect again, only email received after that is read.',
      confirm: 'Disconnect', danger: true,
    }).subscribe((ok) => {
      if (!ok) return;
      this.busy.set(true);
      this.api.disconnectGmail().subscribe({
        next: (s) => { this.busy.set(false); this.apply(s); this.toast.ok('Gmail disconnected.'); },
        error: (e) => { this.busy.set(false); this.toast.error(e); },
      });
    });
  }

  checkNow(): void {
    this.busy.set(true);
    this.api.syncGmail().subscribe({
      next: (s) => {
        this.busy.set(false);
        this.apply(s);
        this.loadActivity();
        this.refresh.bump();
        this.toast.ok(s.lastError ? `The check didn't finish: ${s.lastError}` : `Checked: ${this.runSummary(s)}.`);
      },
      error: (e) => { this.busy.set(false); this.toast.error(e); this.load(); },
    });
  }

  record(m: GmailMessage): void {
    openPaymentDialog(this.dialog, {
      colleagueId: m.colleagueId,
      context: `From ${m.sender}, received ${fmtTime(m.receivedAt)}. ${m.detail ?? ''}`.trim(),
      prefill: { amount: m.amount, paidOn: isoFromDate(new Date(m.receivedAt)), method: m.method, note: `From a ${m.sender} alert` },
      submit: (body) => this.api.recordReviewed(m.id, body),
    }).subscribe((p) => {
      if (!p) return;
      this.toast.ok(paymentToast(p));
      this.afterReview();
    });
  }

  dismiss(m: GmailMessage): void {
    this.api.dismissReviewed(m.id).subscribe({
      next: () => {
        this.toast.ok(`Dismissed${m.amount ? ' the ' + rs(m.amount) + ' alert' : ''}.`);
        this.afterReview();
      },
      error: (e) => { this.toast.error(e); this.loadActivity(); },
    });
  }

  private afterReview(): void {
    this.loadActivity();
    this.refresh.bump();
  }

  /** For the page: a message to show after Google sends the user back. */
  static callbackMessage(connected: string | null, error: string | null): { ok: boolean; text: string } | null {
    if (connected) return { ok: true, text: 'Gmail connected. Add your alert senders if you haven\'t, then save.' };
    if (error) return { ok: false, text: error };
    return null;
  }
}
