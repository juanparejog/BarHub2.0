import { of } from 'rxjs';
import { vi } from 'vitest';
import { ChangeDetectorRef } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthService } from '../../auth/auth.service';
import { CodigoQrService } from '../../auth/dos-factores/codigo-qr.service';
import { AjustesService } from '../../services/ajustes.service';
import { AvisoService } from '../../shared/avisos/aviso.service';
import { FacturaService, type RegistroFactura } from './factura.service';
import { FacturasComponent, diasHasta, tipoDeRegistro } from './facturas.component';

describe('libro de facturas', () => {
  const registro = (cambios: Partial<RegistroFactura> = {}): RegistroFactura => ({
    id: 1, tipoRegistro: 'ALTA', tipoFactura: 'F2', numSerie: 'T2026-000001', fechaExpedicion: '2026-12-15', total: 5,
    pedidoId: 7, rectificada: null, huella: 'A', estadoEnvio: 'PENDIENTE', subsanacion: false,
    codigoError: null, descripcionError: null, csv: null, enviadoEn: null, creadoEn: '2026-12-15T20:30:05Z', ...cambios
  });
  let servicio: Record<'libro' | 'factura' | 'cadena' | 'envio' | 'subsanar', ReturnType<typeof vi.fn>>;
  const envio = (porSubsanar: RegistroFactura[] = []) => ({
    envio: {
      activo: true, problema: null, entornoReal: false, destino: 'https://prewww1.aeat.es', pendientes: 0,
      porSubsanar: porSubsanar.length, siguienteEnvio: null, fallosSeguidos: 0, ultimoError: null, ultimoEnvio: null,
      ultimoCsv: null, caducidadCertificado: null
    },
    porSubsanar
  });

  function crear(esAdmin: boolean): FacturasComponent {
    servicio = {
      libro: vi.fn().mockReturnValue(of({ registros: [registro()], hayMas: true })),
      factura: vi.fn().mockReturnValue(of({
        id: 1, tipoFactura: 'F2', numSerie: 'T2026-000001', fechaExpedicion: '2026-12-15', fechaHora: '2026-12-15T21:30:05+01:00',
        nombreEmisor: 'Bar Pepe SL', nifEmisor: 'B12345674', lineas: [], baseImponible: 4.55, tipoIva: 10, cuotaIva: 0.45,
        total: 5, pedidoId: 7, rectificada: null, rectificadaFecha: null, anulada: false,
        qr: 'https://prewww2.aeat.es/x', leyenda: 'VERI*FACTU', huella: 'A'
      })),
      cadena: vi.fn().mockReturnValue(of({ registros: 1, correcta: true, error: null })),
      envio: vi.fn().mockReturnValue(of(envio())),
      subsanar: vi.fn().mockReturnValue(of(registro({ id: 9, subsanacion: true })))
    };
    TestBed.configureTestingModule({
      providers: [
        { provide: FacturaService, useValue: servicio },
        { provide: CodigoQrService, useValue: { comoImagen: vi.fn().mockResolvedValue('data:image/png;base64,') } },
        { provide: AjustesService, useValue: { ajustes: () => null } },
        { provide: AvisoService, useValue: { flotante: vi.fn() } },
        { provide: AuthService, useValue: { hasRole: () => esAdmin } },
        { provide: ChangeDetectorRef, useValue: { markForCheck: vi.fn() } }
      ]
    });
    return TestBed.runInInjectionContext(() => new FacturasComponent());
  }

  it('dice qué es cada registro', () => {
    expect(tipoDeRegistro(registro())).toBe('Factura');
    expect(tipoDeRegistro(registro({ tipoFactura: 'R5' }))).toBe('Rectificativa');
    expect(tipoDeRegistro(registro({ tipoRegistro: 'ANULACION', tipoFactura: null }))).toBe('Anulación');
  });

  it('carga el libro y sigue por la página siguiente', () => {
    const componente = crear(false);
    componente.ngOnInit();
    expect(componente.registros).toHaveLength(1);
    expect(componente.hayMas).toBe(true);

    servicio.libro.mockReturnValue(of({ registros: [registro({ id: 2 })], hayMas: false }));
    componente.verMas();
    expect(servicio.libro).toHaveBeenLastCalledWith(1);
    expect(componente.registros.map(r => r.id)).toEqual([1, 2]);
    expect(componente.hayMas).toBe(false);
  });

  it('descarga la factura con su QR', async () => {
    const componente = crear(false);
    vi.spyOn(componente, 'guardarPdf').mockResolvedValue(undefined);
    await componente.descargar(registro());
    expect(servicio.factura).toHaveBeenCalledWith(1);
    expect(componente.guardarPdf).toHaveBeenCalledWith(expect.anything(), 'factura_T2026-000001.pdf');
    expect(componente.descargando).toBeNull();
  });

  it('el administrador comprueba la cadena', () => {
    const componente = crear(true);
    expect(componente.esAdmin).toBe(true);
    componente.comprobarCadena();
    expect(componente.comprobacion).toEqual({ registros: 1, correcta: true, error: null });
  });

  it('el administrador ve el envío a Hacienda y subsana lo rechazado', () => {
    const rechazado = registro({ estadoEnvio: 'RECHAZADO', codigoError: 1110, descripcionError: 'NIF no identificado' });
    const componente = crear(true);
    servicio.envio.mockReturnValue(of(envio([rechazado])));
    componente.ngOnInit();
    expect(componente.envio?.porSubsanar).toHaveLength(1);

    servicio.envio.mockReturnValue(of(envio()));
    componente.subsanar(rechazado);
    expect(servicio.subsanar).toHaveBeenCalledWith(1);
    expect(componente.envio?.porSubsanar).toHaveLength(0);
    expect(componente.subsanando).toBeNull();
  });

  it('un empleado no consulta el envío', () => {
    const componente = crear(false);
    componente.ngOnInit();
    expect(servicio.envio).not.toHaveBeenCalled();
  });

  it('cuenta los días que le quedan al certificado', () => {
    const ahora = Date.parse('2027-01-01T00:00:00Z');
    expect(diasHasta('2027-01-21T00:00:00Z', ahora)).toBe(20);
    expect(diasHasta('2026-12-31T00:00:00Z', ahora)).toBe(-1);
    expect(diasHasta(null, ahora)).toBeNull();
  });
});
