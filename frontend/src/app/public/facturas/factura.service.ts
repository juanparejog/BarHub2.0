import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from 'src/environments/environment';

/** Una línea de la factura: lo que se vende, tal como se cobró. */
export interface LineaFactura {
  cantidad: number;
  descripcion: string;
  importe: number;
}

/** Factura simplificada (F2) o rectificativa (R5), con su QR de la AEAT (GET /facturas/...). */
export interface Factura {
  id: number;
  tipoFactura: 'F2' | 'R5';
  numSerie: string;
  fechaExpedicion: string;
  /** Hora del registro con su huso: 2026-12-15T21:30:05+01:00. */
  fechaHora: string;
  nombreEmisor: string;
  nifEmisor: string;
  lineas: LineaFactura[];
  baseImponible: number;
  tipoIva: number;
  cuotaIva: number;
  total: number;
  pedidoId: number | null;
  /** En una rectificativa, la factura que corrige. */
  rectificada: string | null;
  rectificadaFecha: string | null;
  anulada: boolean;
  /** Dirección del cotejo en la sede de la AEAT, para el código QR. */
  qr: string;
  leyenda: string;
  huella: string;
}

/** Una fila del libro de registros. */
export interface RegistroFactura {
  id: number;
  tipoRegistro: 'ALTA' | 'ANULACION';
  tipoFactura: 'F2' | 'R5' | null;
  numSerie: string;
  fechaExpedicion: string;
  total: number | null;
  pedidoId: number | null;
  rectificada: string | null;
  huella: string;
  estadoEnvio: EstadoEnvio;
  /** Alta que corrige otra de la misma factura que Hacienda rechazó o aceptó con errores. */
  subsanacion: boolean;
  codigoError: number | null;
  descripcionError: string | null;
  csv: string | null;
  enviadoEn: string | null;
  creadoEn: string;
}

export type EstadoEnvio = 'PENDIENTE' | 'ACEPTADO' | 'ACEPTADO_CON_ERRORES' | 'RECHAZADO';

/** Cómo va el envío a la AEAT (GET /facturas/envio, solo administrador). */
export interface EnvioAeat {
  activo: boolean;
  /** Por qué no se envía (falta el certificado, por ejemplo). */
  problema: string | null;
  entornoReal: boolean;
  destino: string;
  pendientes: number;
  porSubsanar: number;
  siguienteEnvio: string | null;
  fallosSeguidos: number;
  ultimoError: string | null;
  ultimoEnvio: string | null;
  ultimoCsv: string | null;
  caducidadCertificado: string | null;
}

export interface EstadoEnvioAeat {
  envio: EnvioAeat;
  porSubsanar: RegistroFactura[];
}

/** BarHub como sistema de facturación y los datos de su declaración responsable. */
export interface DeclaracionResponsable {
  nombreSistema: string;
  idSistema: string;
  version: string;
  fabricanteNombre: string;
  fabricanteNif: string;
  fabricanteDireccion: string;
  lugar: string;
  fecha: string;
  completa: boolean;
}

export interface LibroFacturas {
  registros: RegistroFactura[];
  hayMas: boolean;
}

export interface ComprobacionCadena {
  registros: number;
  correcta: boolean;
  error: string | null;
}

/** API de las facturas: el libro y la cadena para el personal, y las de un pedido para quien lo hizo. */
@Injectable({ providedIn: 'root' })
export class FacturaService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.urlBackendSpring}/facturas`;

  libro(pagina = 0): Observable<LibroFacturas> {
    return this.http.get<LibroFacturas>(this.url, { params: new HttpParams().set('pagina', pagina) });
  }

  factura(id: number): Observable<Factura> {
    return this.http.get<Factura>(`${this.url}/${id}`);
  }

  /** Las del pedido (la factura y, si se devolvió, su rectificativa). Sin sesión, con el token de su enlace. */
  delPedido(pedidoId: number, token?: string | null): Observable<Factura[]> {
    const params = token ? new HttpParams().set('t', token) : undefined;
    return this.http.get<Factura[]>(`${this.url}/pedido/${pedidoId}`, { params });
  }

  cadena(): Observable<ComprobacionCadena> {
    return this.http.get<ComprobacionCadena>(`${this.url}/cadena`);
  }

  envio(): Observable<EstadoEnvioAeat> {
    return this.http.get<EstadoEnvioAeat>(`${this.url}/envio`);
  }

  /** Corrige un registro rechazado (o aceptado con errores) con otro nuevo, que se envía solo. */
  subsanar(id: number): Observable<RegistroFactura> {
    return this.http.post<RegistroFactura>(`${this.url}/${id}/subsanar`, {});
  }

  sistema(): Observable<DeclaracionResponsable> {
    return this.http.get<DeclaracionResponsable>(`${this.url}/sistema`);
  }
}
