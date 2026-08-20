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
}

export interface RespuestaConsulta {
  respuesta: string;
  citas: Cita[];
}

export interface SolicitudConsulta {
  pregunta: string;
  k?: number;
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