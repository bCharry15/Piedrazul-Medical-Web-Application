import { provideHttpClient } from '@angular/common/http';

import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';

import { TestBed } from '@angular/core/testing';

import {
  environment,
} from '../../../../../environments/environment';

import {
  CancellationPolicyPanel,
} from './cancellation-policy-panel';

describe('CancellationPolicyPanel', () => {
  const url =
    `${environment.apiUrl}/api/cancellation-policy`;

  const reasons = [
    'VIAJE',
    'SALUD',
    'TRABAJO',
    'OTRO',
  ];

  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CancellationPolicyPanel],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });

    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  function createPanel() {
    const fixture =
      TestBed.createComponent(CancellationPolicyPanel);

    fixture.detectChanges();

    http.expectOne(url).flush({
      minimumHours: 48,
      reasons,
    });

    fixture.detectChanges();

    return fixture;
  }

  it('guarda las horas y muestra el valor confirmado por el servidor', () => {
    const fixture = createPanel();
    const component = fixture.componentInstance;

    component.hours.set(24);
    component.save();

    const request = http.expectOne(url);

    expect(request.request.method).toBe('PUT');

    expect(request.request.body).toEqual({
      minimumHours: 24,
    });

    request.flush({
      minimumHours: 24,
      reasons,
    });

    fixture.detectChanges();

    expect(component.savedHours()).toBe(24);

    expect(
      fixture.nativeElement.querySelector('[role="status"]')
    ).toBeTruthy();
  });

  it('no envía valores negativos, decimales ni vacíos', () => {
    const fixture = createPanel();
    const component = fixture.componentInstance;

    for (const value of [-1, 1.5, null]) {
      component.hours.set(value);
      component.save();

      http.expectNone(url);
    }
  });

  it('conserva el valor vigente si el servidor rechaza el cambio', () => {
    const fixture = createPanel();
    const component = fixture.componentInstance;

    component.hours.set(12);
    component.save();

    http.expectOne(url).flush(
      {},
      {
        status: 403,
        statusText: 'Forbidden',
      }
    );

    fixture.detectChanges();

    expect(component.savedHours()).toBe(48);

    expect(
      fixture.nativeElement.querySelector('[role="alert"]')
    ).toBeTruthy();

    expect(
      fixture.nativeElement.querySelector('[role="status"]')
    ).toBeNull();
  });
});