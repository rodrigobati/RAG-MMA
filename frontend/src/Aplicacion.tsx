import { useCallback, useEffect, useState } from 'react';
import {
  BookOpen,
  CheckCircle,
  Loader2,
  RotateCw,
  XCircle,
} from 'lucide-react';
import { CargaPdf } from './componentes/CargaPdf';
import { InterfazConsulta } from './componentes/InterfazConsulta';
import { IncorporacionCve } from './componentes/IncorporacionCve';
import {
  inicializarColeccion,
  obtenerMensajeErrorApi,
  obtenerUrlBaseApi,
} from './servicios/api';

type EstadoInicializacion = 'cargando' | 'lista' | 'error';

function Aplicacion() {
  const [estadoInicializacion, establecerEstadoInicializacion] =
    useState<EstadoInicializacion>('cargando');
  const [errorInicializacion, establecerErrorInicializacion] = useState('');
  const [claveActualizacion, establecerClaveActualizacion] = useState(0);

  const inicializar = useCallback(async () => {
    establecerEstadoInicializacion('cargando');
    establecerErrorInicializacion('');
    try {
      await inicializarColeccion();
      establecerEstadoInicializacion('lista');
    } catch (error) {
      establecerEstadoInicializacion('error');
      establecerErrorInicializacion(
        obtenerMensajeErrorApi(
          error,
          'No se pudo inicializar la base documental'
        )
      );
    }
  }, []);

  useEffect(() => {
    void inicializar();
  }, [inicializar]);

  const registrarCargaCompleta = () => {
    establecerClaveActualizacion((anterior) => anterior + 1);
  };

  return (
    <div className="min-h-screen bg-gradient-to-br from-gray-50 to-gray-100">
      <div className="max-w-5xl mx-auto px-4 py-8">
        <header className="mb-8">
          <div className="flex items-center gap-3 mb-2">
            <BookOpen className="w-8 h-8 text-blue-600" />
            <h1 className="text-3xl font-bold text-gray-900">
              RAG de ciberseguridad
            </h1>
          </div>
          <p className="text-gray-600">
            Cargá PDF o incorporá CVE de NVD y consultá sus datos y fuentes.
          </p>

          {estadoInicializacion === 'lista' && (
            <div
              className="mt-4 inline-flex items-center gap-2 rounded-full bg-green-100 px-3 py-1.5 text-sm font-medium text-green-800"
              role="status"
            >
              <CheckCircle className="w-4 h-4" />
              Base documental inicializada
            </div>
          )}

          {estadoInicializacion === 'cargando' && (
            <div
              className="mt-4 inline-flex items-center gap-2 rounded-full bg-gray-100 px-3 py-1.5 text-sm font-medium text-gray-700"
              role="status"
            >
              <Loader2 className="w-4 h-4 animate-spin" />
              Inicializando...
            </div>
          )}

          {estadoInicializacion === 'error' && (
            <div
              className="mt-4 flex max-w-2xl flex-col gap-3 rounded-lg border border-red-200 bg-red-50 p-4 text-red-800 sm:flex-row sm:items-center sm:justify-between"
              role="alert"
            >
              <div className="flex items-start gap-2">
                <XCircle className="mt-0.5 h-5 w-5 flex-shrink-0" />
                <div>
                  <p className="text-sm font-semibold">
                    No se pudo inicializar la base documental
                  </p>
                  <p className="mt-1 text-sm">{errorInicializacion}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => void inicializar()}
                className="inline-flex flex-shrink-0 items-center justify-center gap-2 rounded-md border border-red-300 bg-white px-3 py-2 text-sm font-medium hover:bg-red-100 focus:outline-none focus:ring-2 focus:ring-red-500"
              >
                <RotateCw className="h-4 w-4" />
                Reintentar
              </button>
            </div>
          )}
        </header>

        <div className="mb-6">
          <CargaPdf
            alCompletarCarga={registrarCargaCompleta}
            deshabilitada={estadoInicializacion !== 'lista'}
          />
        </div>

        <IncorporacionCve alCompletarCarga={registrarCargaCompleta}
          deshabilitada={estadoInicializacion !== 'lista'} />

        <div key={claveActualizacion}>
          <InterfazConsulta
            deshabilitada={estadoInicializacion !== 'lista'}
          />
        </div>

        <footer className="mt-12 pt-6 border-t border-gray-200">
          <p className="text-center text-sm text-gray-600 mb-2">
            Dominio: ciberseguridad
          </p>
          <p className="text-center text-sm text-gray-500">
            Conectado a la API en{' '}
            <code className="px-2 py-1 bg-gray-100 rounded text-xs">
              {obtenerUrlBaseApi()}
            </code>
          </p>
        </footer>
      </div>
    </div>
  );
}

export default Aplicacion;
