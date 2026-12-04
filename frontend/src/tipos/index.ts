export type TipoPuntuacion = 'SIMILITUD_COSENO' | 'VECTORIAL' | 'BM25' | 'RRF';

export type ModoRecuperacion = 'VECTORIAL' | 'LEXICA' | 'HIBRIDA';

export type TipoConsulta = 'SEMANTICA' | 'ESTRUCTURADA' | 'ESTRUCTURADA_SEMANTICA';

export interface Cita {
  id: string;
  localizador: string;
  id_punto: string;
  id_documento: string;
  nombre_fuente: string;
  pagina: number | null;
  indice_fragmento: number | null;
  caracter_inicio?: number | null;
  caracter_fin?: number | null;
  texto: string;
  puntuacion: number;
  tipo_puntuacion?: TipoPuntuacion;
}

export interface RespuestaConsulta {
  tipoConsulta?: TipoConsulta;
  respuesta: string;
  citas: Cita[];
  recuperacion?: {
    modo: ModoRecuperacion;
    degradada: boolean;
  };
}

export interface SolicitudConsulta {
  pregunta: string;
  k?: number;
  tipoConsulta?: TipoConsulta;
  modoRecuperacion?: ModoRecuperacion;
}

export interface RespuestaCarga {
  estado: 'ok' | 'error';
  mensaje: string;
  ruta?: string;
  dominio?: string;
  tipoDocumento?: string;
  idDocumento?: string;
}

export interface RespuestaErrorApi {
  marcaTiempo: string;
  estado: number;
  error: string;
  codigo: string;
  mensaje: string;
  ruta: string;
}
