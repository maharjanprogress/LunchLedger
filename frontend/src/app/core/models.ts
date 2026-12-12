// Mirrors the backend DTOs. Money arrives as JSON numbers with 2 decimals.

export interface UserSummary { id: number; username: string; fullName: string; avatarUrl?: string; }

export interface Me {
  id: number; username: string; email: string; fullName: string; avatarUrl?: string;
  roles: string[]; hasPassword: boolean; linkedProviders: string[];
  /** Email me when a friend records a lunch, payment or handover that involves me. */
  activityEmails: boolean;
}
export interface AuthResponse { token: string; user: Me; }
/** A 6-digit code was emailed (for a password reset: maybe; `email` is then left out). */
export interface CodeSent { email?: string; expiresInSeconds: number; resendInSeconds: number; }

export type ShareStatus = 'PENDING' | 'PARTIAL' | 'PAID' | 'SELF';
export type LunchStatus = 'SETTLED' | 'PARTIAL' | 'PENDING';
export type PaymentMethod = 'CASH' | 'WALLET' | 'BANK_TRANSFER' | 'OTHER';
export type Period = 'DAILY' | 'WEEKLY' | 'MONTHLY';

/**
 * totalOwed is what they ate; takenOver is parts of others' tabs they took on; handedOver is parts of their tab
 * others took on. balance = totalOwed + takenOver - totalPaid - handedOver.
 */
export interface Totals {
  totalOwed: number; takenOver: number; totalPaid: number; handedOver: number; balance: number;
  unpaidCount: number; lastLunchDate?: string;
}

export interface Colleague {
  id: number; name: string; notes?: string; regular: boolean; self: boolean; archived: boolean;
  linkedUser?: UserSummary; totals: Totals;
}
export interface ColleagueRequest { name: string; notes?: string | null; regular?: boolean; }

export interface LedgerItem { name: string; quantity: number; unitPrice: number; lineTotal: number; }
/** One taker of a handover; `self` is the khata owner ("Me"). */
export interface HandoverParty { colleagueId: number; name: string; self: boolean; amount: number; }
/** A charge on the giver's tab that a handover paid off. */
export interface CoveredEntry { date: string; title: string; amount: number; items: LedgerItem[]; }
/** `fromSelf`: the giver is the khata owner. `lunchId`: made on that lunch, so only the lunch editor changes it. */
export interface HandoverInfo {
  handoverId: number; fromColleagueId: number; fromName: string; fromSelf: boolean; lunchId?: number | null; total: number;
  parties: HandoverParty[]; covers: CoveredEntry[];
}
/** HANDOVER_IN: took on part of someone's tab (a charge). HANDOVER_OUT: others took on part of this tab (a credit). */
export type EntryType = 'LUNCH' | 'PAYMENT' | 'HANDOVER_IN' | 'HANDOVER_OUT';
export interface LedgerEntry {
  type: EntryType; refId: number; date: string; title: string; note?: string; items: LedgerItem[];
  charge?: number; covered?: number; status?: ShareStatus; payment?: number; method?: PaymentMethod; balanceAfter: number;
  handover?: HandoverInfo;
}
export interface Ledger { totals: Totals; entries: LedgerEntry[]; }
export interface ColleagueLedger { colleague: Colleague; ledger: Ledger; }

export interface FoodItem { id: number; name: string; price: number; archived: boolean; }
export interface RestaurantSummary { id: number; name: string; location?: string; phone?: string; archived: boolean; itemCount: number; }
export interface RestaurantDetail { id: number; name: string; location?: string; phone?: string; notes?: string; archived: boolean; items: FoodItem[]; }
export interface RestaurantRequest {
  name: string; location?: string | null; phone?: string | null; notes?: string | null; archived?: boolean;
  items?: { name: string; price: number }[];
}
export interface FoodItemRequest { name: string; price: number; archived?: boolean; }

export interface LunchSummary {
  id: number; lunchDate: string; restaurantId: number; restaurantName: string; note?: string;
  total: number; outstanding: number; itemCount: number; participantCount: number; status: LunchStatus;
}
export interface LunchLine { id?: number; foodItemId?: number | null; itemName: string; unitPrice: number; quantity: number; lineTotal: number; }
/** `handedOver`: how much of `amount` others took over on this lunch; `paidAmount` includes it. */
export interface Participant {
  colleagueId: number; name: string; self: boolean; archived: boolean;
  amount: number; handedOver: number; paidAmount: number; status: ShareStatus; items: LunchLine[];
}
export interface LunchTaker {
  colleagueId: number; name: string; self: boolean; archived: boolean; amount: number; paidAmount: number; status: ShareStatus;
}
/** Part of one person's share of a lunch that others took over on that lunch. */
export interface LunchHandover { id: number; fromColleagueId: number; fromName: string; fromSelf: boolean; total: number; parts: LunchTaker[]; }
export interface LunchDetail {
  id: number; lunchDate: string; restaurantId: number; restaurantName: string; note?: string;
  total: number; outstanding: number; status: LunchStatus; participants: Participant[]; handovers: LunchHandover[];
}
export interface LunchLineRequest { colleagueId: number; foodItemId?: number | null; itemName?: string; unitPrice?: number; quantity: number; }
export interface LunchHandoverRequest { fromColleagueId: number; parts: { colleagueId: number; amount: number }[]; }
export interface LunchRequest {
  restaurantId: number; lunchDate: string; note?: string | null; items: LunchLineRequest[]; handovers?: LunchHandoverRequest[];
}

export type PaymentSource = 'MANUAL' | 'GMAIL';
export interface Payment {
  id: number; colleagueId: number; colleagueName: string; amount: number; paidOn: string;
  method: PaymentMethod; note?: string; source: PaymentSource; createdAt: string;
}
export interface PaymentRequest { colleagueId: number; amount: number; paidOn?: string; method?: PaymentMethod; note?: string | null; }

export interface HandoverPart { colleagueId: number; name: string; self: boolean; archived: boolean; amount: number; }
export interface Handover {
  id: number; fromColleagueId: number; fromName: string; handedOn: string; note?: string; total: number; parts: HandoverPart[];
  lunchId?: number | null;
}
export interface HandoverRequest {
  fromColleagueId: number; handedOn?: string; note?: string | null; parts: { colleagueId: number; amount: number }[];
}

export type Relation = 'NONE' | 'FRIENDS' | 'REQUEST_SENT' | 'REQUEST_RECEIVED';
export interface UserSearchResult { user: UserSummary; relation: Relation; requestId?: number; }
export interface FriendRequest { id: number; user: UserSummary; createdAt: string; }
export interface FriendRequests { incoming: FriendRequest[]; outgoing: FriendRequest[]; }
export interface Friend { user: UserSummary; friendsSince?: string; myColleague?: { id: number; name: string }; tagsMe: boolean; }

export interface TabSummary { tabId: number; owner: UserSummary; listedAs: string; totals: Totals; }
export interface TabsResponse { totalOwed: number; tabs: TabSummary[]; }
/** How to pay a tab's owner: their QR codes, and (if they track payments by email) what to write in the remarks. */
export interface PayTo { qrCodes: QrCode[]; remarkHint?: string; canCheck: boolean; checkAvailableAt?: string; }
export interface TabDetail { tab: TabSummary; ledger: Ledger; payTo: PayTo; }
export type PayerCheckOutcome = 'RECORDED' | 'PENDING_REVIEW' | 'NOT_FOUND';
export interface PayerCheckResponse { outcome: PayerCheckOutcome; amount?: number; checkAvailableAt?: string; }

// Payment QR codes
export interface QrCode { id: number; label: string; details?: string; contentType: string; sizeBytes: number; createdAt: string; }
export interface QrCodeRequest { label: string; details?: string | null; }

// Gmail payment tracking
export type GmailStatus = 'DISCONNECTED' | 'ACTIVE' | 'NEEDS_RECONNECT';
export interface GmailSender { address: string; method: PaymentMethod; includesRemarks: boolean; }
export interface GmailSettings {
  available: boolean; status: GmailStatus; monitoring: boolean; gmailAddress?: string;
  connectedAt?: string; monitoringSince?: string; lastSyncAt?: string; lastSuccessAt?: string; nextSyncAt?: string;
  lastError?: string; lastRunCredited?: number; lastRunReview?: number;
  keywords: string[]; senders: GmailSender[]; intervalMinutes: number; intervalOptions: number[];
  maxAutoAmount: number; checkAvailableAt?: string; reviewCount: number;
}
export interface GmailSettingsRequest { keywords: string[]; senders: GmailSender[]; intervalMinutes: number; }
export type MessageOutcome = 'CREDITED' | 'REVIEW' | 'RECORDED' | 'DISMISSED' | 'IGNORED';
export interface GmailMessage {
  id: number; receivedAt: string; sender: string; subject?: string; outcome: MessageOutcome; reason?: string; detail?: string;
  amount?: number; username?: string; colleagueId?: number; colleagueName?: string; paymentId?: number;
  method?: PaymentMethod; gmailUrl?: string;
}
export interface GmailActivity { review: GmailMessage[]; recent: GmailMessage[]; }

export interface OutstandingColleague {
  colleagueId: number; name: string; linkedUser?: UserSummary; balance: number; unpaidCount: number; lastLunchDate?: string;
}
export interface Dashboard {
  today: string; weekStart: string; monthStart: string;
  totalExpenses: number; totalCollected: number; totalOutstanding: number; totalCredit: number;
  pendingPayments: number; colleaguesOwing: number;
  todayTotal: number; weekTotal: number; monthTotal: number;
  outstanding: OutstandingColleague[]; recentLunches: LunchSummary[];
}
export interface Bucket { start: string; end: string; label: string; total: number; ownShare: number; lunchCount: number; collected: number; }
/** total = eaten + takenOver - handedOver, with handovers counted on their own date. */
export interface ColleagueSpend {
  colleagueId: number; name: string; self: boolean; total: number;
  eaten: number; takenOver: number; handedOver: number; lunchCount: number;
}
export interface Report {
  period: Period; from: string; to: string; buckets: Bucket[];
  totals: { total: number; ownShare: number; collected: number; lunchCount: number };
  byColleague: ColleagueSpend[];
}

export interface ApiError { status: number; message: string; fieldErrors?: Record<string, string>; }
