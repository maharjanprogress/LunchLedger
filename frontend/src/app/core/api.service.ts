import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Colleague, ColleagueLedger, ColleagueRequest, Dashboard, FoodItem, FoodItemRequest, Friend, FriendRequests, Handover, HandoverRequest,
  LunchDetail, LunchRequest, LunchSummary, Payment, PaymentRequest, Period, Report, RestaurantDetail,
  RestaurantRequest, RestaurantSummary, TabDetail, TabsResponse, UserSearchResult,
} from './models';

function params(obj: Record<string, string | number | boolean | null | undefined>): HttpParams {
  let p = new HttpParams();
  for (const [k, v] of Object.entries(obj)) {
    if (v !== null && v !== undefined && v !== '') p = p.set(k, String(v));
  }
  return p;
}

@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);

  // Dashboard & reports
  dashboard(): Observable<Dashboard> { return this.http.get<Dashboard>('/api/dashboard'); }
  report(period: Period, from?: string | null, to?: string | null): Observable<Report> {
    return this.http.get<Report>('/api/reports/expenses', { params: params({ period, from, to }) });
  }

  // Colleagues
  colleagues(includeArchived = false): Observable<Colleague[]> {
    return this.http.get<Colleague[]>('/api/colleagues', { params: params({ includeArchived }) });
  }
  colleague(id: number): Observable<ColleagueLedger> { return this.http.get<ColleagueLedger>(`/api/colleagues/${id}`); }
  createColleague(body: ColleagueRequest): Observable<Colleague> { return this.http.post<Colleague>('/api/colleagues', body); }
  updateColleague(id: number, body: ColleagueRequest): Observable<Colleague> { return this.http.put<Colleague>(`/api/colleagues/${id}`, body); }
  archiveColleague(id: number): Observable<Colleague> { return this.http.delete<Colleague>(`/api/colleagues/${id}`); }
  restoreColleague(id: number): Observable<Colleague> { return this.http.post<Colleague>(`/api/colleagues/${id}/restore`, {}); }
  linkColleague(id: number, userId: number): Observable<Colleague> { return this.http.put<Colleague>(`/api/colleagues/${id}/link`, { userId }); }
  unlinkColleague(id: number): Observable<Colleague> { return this.http.delete<Colleague>(`/api/colleagues/${id}/link`); }

  // Restaurants
  restaurants(): Observable<RestaurantSummary[]> { return this.http.get<RestaurantSummary[]>('/api/restaurants'); }
  restaurant(id: number): Observable<RestaurantDetail> { return this.http.get<RestaurantDetail>(`/api/restaurants/${id}`); }
  createRestaurant(body: RestaurantRequest): Observable<RestaurantDetail> { return this.http.post<RestaurantDetail>('/api/restaurants', body); }
  updateRestaurant(id: number, body: RestaurantRequest): Observable<RestaurantDetail> { return this.http.put<RestaurantDetail>(`/api/restaurants/${id}`, body); }
  removeRestaurant(id: number): Observable<void> { return this.http.delete<void>(`/api/restaurants/${id}`); }
  addItem(restaurantId: number, body: FoodItemRequest): Observable<FoodItem> { return this.http.post<FoodItem>(`/api/restaurants/${restaurantId}/items`, body); }
  updateItem(restaurantId: number, itemId: number, body: FoodItemRequest): Observable<FoodItem> {
    return this.http.put<FoodItem>(`/api/restaurants/${restaurantId}/items/${itemId}`, body);
  }
  deleteItem(restaurantId: number, itemId: number): Observable<void> { return this.http.delete<void>(`/api/restaurants/${restaurantId}/items/${itemId}`); }

  // Lunches
  lunches(from?: string | null, to?: string | null, restaurantId?: number | null): Observable<LunchSummary[]> {
    return this.http.get<LunchSummary[]>('/api/lunches', { params: params({ from, to, restaurantId }) });
  }
  lunch(id: number): Observable<LunchDetail> { return this.http.get<LunchDetail>(`/api/lunches/${id}`); }
  createLunch(body: LunchRequest): Observable<LunchDetail> { return this.http.post<LunchDetail>('/api/lunches', body); }
  updateLunch(id: number, body: LunchRequest): Observable<LunchDetail> { return this.http.put<LunchDetail>(`/api/lunches/${id}`, body); }
  deleteLunch(id: number): Observable<void> { return this.http.delete<void>(`/api/lunches/${id}`); }

  // Payments
  payments(from?: string | null, to?: string | null, colleagueId?: number | null): Observable<Payment[]> {
    return this.http.get<Payment[]>('/api/payments', { params: params({ from, to, colleagueId }) });
  }
  createPayment(body: PaymentRequest): Observable<Payment> { return this.http.post<Payment>('/api/payments', body); }
  updatePayment(id: number, body: PaymentRequest): Observable<Payment> { return this.http.put<Payment>(`/api/payments/${id}`, body); }
  deletePayment(id: number): Observable<void> { return this.http.delete<void>(`/api/payments/${id}`); }

  // Friends
  searchUsers(q: string): Observable<UserSearchResult[]> { return this.http.get<UserSearchResult[]>('/api/users/search', { params: params({ q }) }); }
  friends(): Observable<Friend[]> { return this.http.get<Friend[]>('/api/friends'); }
  friendRequests(): Observable<FriendRequests> { return this.http.get<FriendRequests>('/api/friends/requests'); }
  sendFriendRequest(userId: number): Observable<void> { return this.http.post<void>('/api/friends/requests', { userId }); }
  acceptFriendRequest(id: number): Observable<void> { return this.http.post<void>(`/api/friends/requests/${id}/accept`, {}); }
  removeFriendRequest(id: number): Observable<void> { return this.http.delete<void>(`/api/friends/requests/${id}`); }
  unfriend(userId: number): Observable<void> { return this.http.delete<void>(`/api/friends/${userId}`); }

  // Handovers (colleagues taking over part of someone's tab)
  handover(id: number): Observable<Handover> { return this.http.get<Handover>(`/api/handovers/${id}`); }
  createHandover(body: HandoverRequest): Observable<Handover> { return this.http.post<Handover>('/api/handovers', body); }
  updateHandover(id: number, body: HandoverRequest): Observable<Handover> { return this.http.put<Handover>(`/api/handovers/${id}`, body); }
  deleteHandover(id: number): Observable<void> { return this.http.delete<void>(`/api/handovers/${id}`); }

  // Tabs (what I owe others)
  tabs(): Observable<TabsResponse> { return this.http.get<TabsResponse>('/api/tabs'); }
  tab(id: number): Observable<TabDetail> { return this.http.get<TabDetail>(`/api/tabs/${id}`); }
}
