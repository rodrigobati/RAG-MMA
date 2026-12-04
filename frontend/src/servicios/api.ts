import {
  RespuestaCarga,
  RespuestaConsulta,
  RespuestaErrorApi,
  SolicitudConsulta,
} from '../tipos';

const URL_BASE_API = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
).replace(/\/+$/, '');

export class ErrorSolicitudApi extends Error {
  constructor(
    mensaje: string,
    public readonly estado: number,
    public readonly codigo: string,
    public readonly ruta?: string
  ) {
    super(mensaje);
    this.name = 'ErrorSolicitudApi';
  }
}

const lanzarErrorApi = async (respuesta: Response): Promise<never> => {
  let error: Partial<RespuestaErrorApi> = {};

  try {
    error = await respuesta.json();
  } catch {
    // La API puede no devolver JSON si falla antes de llegar a Spring.
  }

  throw new ErrorSolicitudApi(
    error.mensaje || 'La API respondió con estado ' + respuesta.status,
    respuesta.status,
    error.codigo || 'ERROR_HTTP',
    error.ruta
  );
};

const solicitarApi = async (
  ruta: string,
  opciones?: RequestInit
): Promise<Response> => {
  try {
    return await fetch(URL_BASE_API + ruta, opciones);
  } catch (error) {
    throw new ErrorSolicitudApi(
      error instanceof Error && error.message
        ? 'No se pudo conectar con la API: ' + error.message
        : 'No se pudo conectar con la API',
      0,
      'ERROR_RED',
      ruta
    );
  }
};

const interpretarRespuestaJson = async <T>(
  respuesta: Response
): Promise<T> => {
  if (!respuesta.ok) {
    return lanzarErrorApi(respuesta);
  }
  return respuesta.json() as Promise<T>;
};

export const inicializarColeccion = async (): Promise<string> => {
  const respuesta = await solicitarApi('/inicializar', {
    method: 'POST',
  });
  if (!respuesta.ok) {
    return lanzarErrorApi(respuesta);
  }
  return respuesta.text();
};

export const subirPdf = async (
  archivo: File,
  idDocumento: string
): Promise<RespuestaCarga> => {
  const datosFormulario = new FormData();
  datosFormulario.append('archivo', archivo);
  datosFormulario.append('idDocumento', idDocumento);

  const respuesta = await solicitarApi('/subir-pdf', {
    method: 'POST',
    body: datosFormulario,
  });

  return interpretarRespuestaJson<RespuestaCarga>(respuesta);
};

export const consultar = async (
  solicitud: SolicitudConsulta,
  senial?: AbortSignal
): Promise<RespuestaConsulta> => {
  const respuesta = await solicitarApi('/consultar', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
    },
    body: JSON.stringify(solicitud),
    signal: senial,
  });

  return interpretarRespuestaJson<RespuestaConsulta>(respuesta);
};

export const incorporarCve = async (identificador: string): Promise<RespuestaCarga> => {
  const respuesta = await solicitarApi('/incorporar-cve', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json; charset=utf-8' },
    body: JSON.stringify({ identificador }),
  });
  return interpretarRespuestaJson<RespuestaCarga>(respuesta);
};

export const obtenerUrlBaseApi = (): string => URL_BASE_API;

export const obtenerMensajeErrorApi = (
  error: unknown,
  mensajeAlternativo: string
): string => {
  if (error instanceof ErrorSolicitudApi) {
    if (error.codigo === 'ERROR_RED') {
      return 'No se pudo conectar con la API. Verificá que el servidor esté iniciado.';
    }
    if (error.estado === 503) {
      return (
        error.message +
        ' Verificá que Qdrant, el proveedor de lenguaje y el servicio de vectores estén disponibles.'
      );
    }
    return error.message;
  }

  return error instanceof Error && error.message
    ? error.message
    : mensajeAlternativo;
};
