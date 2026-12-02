import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

import { environment } from '../../../environments/environment';

export type CancellationReason =
  | 'VIAJE'
  | 'SALUD'
  | 'TRABAJO'
  | 'OTRO';

export interface CancellationPolicy {
  minimumHours: number;
  reasons: CancellationReason[];
}

@Injectable({
  providedIn: 'root',
})
export class CancellationPolicyService {
  private readonly http = inject(HttpClient);

  private readonly url =
    `${environment.apiUrl}/api/cancellation-policy`;

  get() {
    return this.http.get<CancellationPolicy>(this.url);
  }

  update(minimumHours: number) {
    return this.http.put<CancellationPolicy>(
      this.url,
      { minimumHours }
    );
  }
}