import { provideHttpClient } from '@angular/common/http';

import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';

import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';

import { PatientHome } from './patient-home';

import {
  Auth,
} from '../../../../core/auth/auth';

import {
  CancellationReason,
} from '../../../../core/services/cancellation-policy';

import {
  PatientAppointment,
} from '../../../../shared/models/appointment';

import {
  environment,
} from '../../../../../environments/environment';

describe('PatientHome: cancelación configurable', () => {
  const policyUrl =
    `${environment.apiUrl}/api/cancellation-policy`;

  const cancellationUrl =
    `${environment.apiUrl}/api/appointments/1/status`;

  const reasons: CancellationReason[] = [
    'VIAJE',
    'SALUD',
    'TRABAJO',
    'OTRO',
  ];

  let component: PatientHome;
  let http: HttpTestingController;

  function buildAppointment(): PatientAppointment {
    return {
      id: 1,
      patientId: 1,
      patientName: 'Paciente de prueba',
      doctorId: 1,
      doctorName: 'Profesional de prueba',
      date: '2026-12-03',
      time: '16:00:00',
      status: 'PROGRAMADA',
      notes: '',
    };
  }

  beforeEach(() => {
    vi.useFakeTimers();

    // 2 de diciembre, 10:00 de Colombia.
    vi.setSystemTime(
      new Date('2026-12-02T15:00:00Z')
    );

    TestBed.configureTestingModule({
      imports: [PatientHome],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: Auth,
          useValue: {},
        },
      ],
    });

    component = TestBed
      .createComponent(PatientHome)
      .componentInstance;

    http = TestBed.inject(HttpTestingController);

    component.cancellationPolicy = {
      minimumHours: 24,
      reasons: [...reasons],
    };
  });

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('aplica las horas configuradas y la zona horaria de la clínica', () => {
    const appointment = buildAppointment();

    // La cita está a 30 horas de la hora fijada.
    expect(component.canCancel(appointment)).toBe(true);

    component.cancellationPolicy!.minimumHours = 48;

    expect(component.canCancel(appointment)).toBe(false);

    expect(
      component.cancellationWindowMessage
    ).toContain('48');

    component.cancellationPolicy = null;

    expect(component.canCancel(appointment)).toBe(false);
  });

  it('requiere una descripción únicamente cuando se elige Otro', () => {
    expect(
      component.validCancellationReason
    ).toBe(false);

    component.cancellationCategory = 'VIAJE';

    expect(
      component.validCancellationReason
    ).toBe(true);

    component.cancellationCategory = 'OTRO';
    component.cancellationReason = '   ';

    expect(
      component.validCancellationReason
    ).toBe(false);

    component.cancellationReason = 'Motivo personal';

    expect(
      component.validCancellationReason
    ).toBe(true);
  });

  it('no envía solicitudes cuando Otro no tiene descripción', () => {
    component.cancellingAppointment = buildAppointment();
    component.cancellationCategory = 'OTRO';
    component.cancellationReason = '   ';

    component.confirmCancellation();

    http.expectNone(policyUrl);
    http.expectNone(cancellationUrl);

    expect(component.cancelling).toBe(false);
  });

  it('consulta la política vigente y envía el motivo Viaje', () => {
    component.cancellingAppointment = buildAppointment();
    component.cancellationCategory = 'VIAJE';

    component.confirmCancellation();

    http.expectOne(policyUrl).flush({
      minimumHours: 12,
      reasons,
    });

    const request = http.expectOne(cancellationUrl);

    expect(request.request.method).toBe('PUT');

    expect(request.request.body).toEqual({
      status: 'CANCELADA',
      notes: '',
      cancellationReason: 'VIAJE',
    });

    request.flush({
      id: 1,
      statusAnterior: 'PROGRAMADA',
      statusNuevo: 'CANCELADA',
      status: 'CANCELADA',
      mensaje: 'Cita cancelada',
    });

    expect(
      component.cancellationPolicy?.minimumHours
    ).toBe(12);

    expect(component.cancellingAppointment).toBeNull();
    expect(component.cancelling).toBe(false);
  });

  it('envía la descripción de Otro sin espacios sobrantes', () => {
    component.cancellingAppointment = buildAppointment();
    component.cancellationCategory = 'OTRO';
    component.cancellationReason = '  Motivo personal  ';

    component.confirmCancellation();

    http.expectOne(policyUrl).flush({
      minimumHours: 24,
      reasons,
    });

    const request = http.expectOne(cancellationUrl);

    expect(request.request.body).toEqual({
      status: 'CANCELADA',
      notes: 'Motivo personal',
      cancellationReason: 'OTRO',
    });

    request.flush({
      id: 1,
      statusAnterior: 'PROGRAMADA',
      statusNuevo: 'CANCELADA',
      status: 'CANCELADA',
      mensaje: 'Cita cancelada',
    });

    expect(component.cancellingAppointment).toBeNull();
  });

  it('muestra el rechazo del backend y actualiza el plazo vigente', () => {
    const appointment = buildAppointment();

    component.cancellingAppointment = appointment;
    component.cancellationCategory = 'SALUD';

    component.confirmCancellation();

    http.expectOne(policyUrl).flush({
      minimumHours: 48,
      reasons,
    });

    http.expectOne(cancellationUrl).flush(
      {
        message:
          'La cita solo puede cancelarse con al menos 48 horas de anticipación.',
      },
      {
        status: 400,
        statusText: 'Bad Request',
      }
    );

    // Después del rechazo se vuelve a consultar la política.
    http.expectOne(policyUrl).flush({
      minimumHours: 48,
      reasons,
    });

    expect(component.cancellationError).toContain('48 horas');
    expect(component.cancelling).toBe(false);

    // El formulario permanece abierto para informar el error.
    expect(component.cancellingAppointment).toBe(appointment);

    expect(component.canCancel(appointment)).toBe(false);
  });
});