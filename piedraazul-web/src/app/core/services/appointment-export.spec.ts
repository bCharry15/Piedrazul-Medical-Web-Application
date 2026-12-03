import { provideHttpClient } from '@angular/common/http';

import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';

import { TestBed } from '@angular/core/testing';

import { environment } from '../../../environments/environment';

import {
  AppointmentService,
  type AppointmentExportFormat,
} from './appointment';

describe('AppointmentService: exportación CR-02', () => {
  let service: AppointmentService;
  let http: HttpTestingController;

  const url = `${environment.apiUrl}/api/appointments/export`;
  const date = '2026-12-07';

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });

    service = TestBed.inject(AppointmentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  const formats: AppointmentExportFormat[] = [
    'csv',
    'xlsx',
    'pdf',
  ];

  for (const format of formats) {
    it(`solicita ${format} con el médico y la fecha seleccionados`, () => {
      const expected = new Blob([`archivo-${format}`]);
      let received: Blob | null = null;

      service.exportByDoctorAndDate(20, date, format)
        .subscribe((response) => {
          received = response.body;
        });

      const request = http.expectOne(
        (candidate) => candidate.url === url
      );

      expect(request.request.method).toBe('GET');
      expect(request.request.responseType).toBe('blob');
      expect(request.request.params.get('doctorId')).toBe('20');
      expect(request.request.params.get('date')).toBe(date);
      expect(request.request.params.get('format')).toBe(format);

      request.flush(expected);

      expect(received).toBe(expected);
    });
  }

  it('conserva CSV cuando no se proporciona el formato', () => {
    service.exportByDoctorAndDate(20, date).subscribe();

    const request = http.expectOne(
      (candidate) => candidate.url === url
    );

    expect(request.request.params.get('format')).toBe('csv');

    request.flush(new Blob(['archivo-csv']));
  });

  it('propaga un rechazo del servidor al componente', () => {
    let receivedStatus: number | undefined;

    service.exportByDoctorAndDate(20, date, 'pdf').subscribe({
      next: () => {
        throw new Error('No debía recibirse un archivo');
      },
      error: (error) => {
        receivedStatus = error.status;
      },
    });

    const request = http.expectOne(
      (candidate) => candidate.url === url
    );

    request.flush(
      new Blob(['Acceso denegado']),
      {
        status: 403,
        statusText: 'Forbidden',
      }
    );

    expect(receivedStatus).toBe(403);
  });
});