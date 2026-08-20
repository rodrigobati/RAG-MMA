import { useRef, useState } from 'react';
import {
  AlertCircle,
  CheckCircle,
  Loader2,
  Upload,
} from 'lucide-react';
import {
  obtenerMensajeErrorApi,
  subirPdf,
} from '../servicios/api';

interface PropiedadesCargaPdf {
  alCompletarCarga: () => void;
  deshabilitada?: boolean;
}

const LIMITE_ID_DOCUMENTO = 100;

const sugerirIdDocumento = (nombreArchivo: string) =>
  nombreArchivo
    .replace(/\.pdf$/i, '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-|-$/g, '')
    .slice(0, LIMITE_ID_DOCUMENTO);

export const CargaPdf = ({
  alCompletarCarga,
  deshabilitada = false,
}: PropiedadesCargaPdf) => {
  const referenciaEntradaArchivo = useRef<HTMLInputElement>(null);
  const [archivo, establecerArchivo] = useState<File | null>(null);
  const [idDocumento, establecerIdDocumento] = useState('');
  const [cargando, establecerCargando] = useState(false);
  const [mensaje, establecerMensaje] = useState<{
    tipo: 'exito' | 'error';
    texto: string;
  } | null>(null);

  const cambiarArchivo = (
    evento: React.ChangeEvent<HTMLInputElement>
  ) => {
    const archivoSeleccionado = evento.target.files?.[0];
    if (!archivoSeleccionado) {
      return;
    }

    const esPdf =
      archivoSeleccionado.name.toLowerCase().endsWith('.pdf') ||
      archivoSeleccionado.type === 'application/pdf';
    if (!esPdf) {
      establecerMensaje({
        tipo: 'error',
        texto:
          'Seleccioná un PDF válido con el perfil de un luchador de MMA/UFC',
      });
      establecerArchivo(null);
      evento.target.value = '';
      return;
    }

    establecerArchivo(archivoSeleccionado);
    establecerMensaje(null);

    if (!idDocumento) {
      establecerIdDocumento(
        sugerirIdDocumento(archivoSeleccionado.name)
      );
    }
  };

  const cargarArchivo = async (evento: React.FormEvent) => {
    evento.preventDefault();

    const idNormalizado = idDocumento.trim();

    if (!archivo || !idNormalizado) {
      establecerMensaje({
        tipo: 'error',
        texto:
          'Seleccioná el perfil PDF de un luchador y proporcioná un ID',
      });
      return;
    }
    if (idNormalizado.length > LIMITE_ID_DOCUMENTO) {
      establecerMensaje({
        tipo: 'error',
        texto: 'El ID no puede superar los 100 caracteres',
      });
      return;
    }

    establecerCargando(true);
    establecerMensaje(null);

    try {
      const resultado = await subirPdf(archivo, idNormalizado);

      if (resultado.estado === 'ok') {
        establecerMensaje({
          tipo: 'exito',
          texto: resultado.mensaje,
        });
        establecerArchivo(null);
        establecerIdDocumento('');
        if (referenciaEntradaArchivo.current) {
          referenciaEntradaArchivo.current.value = '';
        }
        alCompletarCarga();
      } else {
        establecerMensaje({
          tipo: 'error',
          texto: resultado.mensaje,
        });
      }
    } catch (error) {
      establecerMensaje({
        tipo: 'error',
        texto: obtenerMensajeErrorApi(
          error,
          'No se pudo subir el perfil'
        ),
      });
    } finally {
      establecerCargando(false);
    }
  };

  return (
    <div className="bg-white rounded-lg shadow-sm border border-gray-200 p-6">
      <div className="flex items-center gap-2 mb-4">
        <Upload className="w-5 h-5 text-blue-600" />
        <h2 className="text-lg font-semibold text-gray-900">
          Subir perfil de luchador
        </h2>
      </div>
      <p className="text-sm text-gray-600 mb-4">
        El archivo debe contener un perfil técnico o competitivo de un
        luchador de MMA/UFC.
      </p>

      <form onSubmit={cargarArchivo} className="space-y-4" noValidate>
        <div>
          <label
            htmlFor="entrada-pdf"
            className="block text-sm font-medium text-gray-700 mb-2"
          >
            Perfil del luchador en PDF
          </label>
          <input
            ref={referenciaEntradaArchivo}
            id="entrada-pdf"
            type="file"
            accept=".pdf"
            onChange={cambiarArchivo}
            disabled={cargando || deshabilitada}
            className="block w-full text-sm text-gray-600 file:mr-4 file:py-2 file:px-4 file:rounded-md file:border-0 file:text-sm file:font-medium file:bg-blue-50 file:text-blue-700 hover:file:bg-blue-100 disabled:opacity-50 disabled:cursor-not-allowed"
          />
          {archivo && (
            <p className="mt-2 text-xs text-gray-600">
              Seleccionado:{' '}
              <span className="font-medium">{archivo.name}</span>{' '}
              ({(archivo.size / 1024).toFixed(1)} KB)
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="id-documento"
            className="block text-sm font-medium text-gray-700 mb-2"
          >
            ID del perfil
          </label>
          <input
            id="id-documento"
            type="text"
            value={idDocumento}
            onChange={(evento) => {
              establecerIdDocumento(evento.target.value);
              if (mensaje?.tipo === 'error') {
                establecerMensaje(null);
              }
            }}
            placeholder="ej.: ilia-topuria-perfil"
            disabled={cargando || deshabilitada}
            maxLength={LIMITE_ID_DOCUMENTO}
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-transparent disabled:opacity-50 disabled:cursor-not-allowed text-sm"
          />
          <p className="mt-1 text-xs text-gray-500">
            Se recomienda usar minúsculas, números y guiones. Reutilizar un ID
            reemplaza los fragmentos anteriores de ese perfil.
          </p>
        </div>

        <button
          type="submit"
          disabled={
            !archivo ||
            !idDocumento.trim() ||
            cargando ||
            deshabilitada
          }
          className="w-full flex items-center justify-center gap-2 bg-blue-600 text-white py-2 px-4 rounded-md hover:bg-blue-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors font-medium"
        >
          {cargando ? (
            <>
              <Loader2 className="w-4 h-4 animate-spin" />
              Procesando...
            </>
          ) : (
            <>
              <Upload className="w-4 h-4" />
              Subir e ingerir perfil
            </>
          )}
        </button>
      </form>

      {mensaje && (
        <div
          className={
            'mt-4 p-3 rounded-md flex items-start gap-2 ' +
            (mensaje.tipo === 'exito'
              ? 'bg-green-50 text-green-800 border border-green-200'
              : 'bg-red-50 text-red-800 border border-red-200')
          }
          role={mensaje.tipo === 'error' ? 'alert' : 'status'}
        >
          {mensaje.tipo === 'exito' ? (
            <CheckCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
          ) : (
            <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
          )}
          <p className="text-sm">{mensaje.texto}</p>
        </div>
      )}
    </div>
  );
};