import { Database, FileText, TrendingUp } from 'lucide-react';
import { Cita } from '../tipos';

interface PropiedadesListaCitas {
  citas: Cita[];
}

const formatearPuntuacion = ({ puntuacion, tipo_puntuacion }: Cita) => {
  switch (tipo_puntuacion) {
    case 'BM25':
      return `BM25 ${puntuacion.toFixed(3)}`;
    case 'RRF':
      return `RRF ${puntuacion.toFixed(6)}`;
    case 'VECTORIAL':
      return `Puntaje vectorial ${puntuacion.toFixed(3)}`;
    case 'SIMILITUD_COSENO':
    case undefined:
      return `Similitud ${(Math.max(0, Math.min(1, puntuacion)) * 100).toFixed(1)}%`;
  }
};

export const ListaCitas = ({ citas }: PropiedadesListaCitas) => {
  if (citas.length === 0) {
    return (
      <div className="flex items-start gap-3 rounded-lg border border-slate-200 bg-slate-50 p-4 text-slate-700">
        <Database className="mt-0.5 h-5 w-5 flex-shrink-0" />
        <div>
          <h3 className="text-sm font-semibold">Sin fragmentos citados</h3>
          <p className="mt-1 text-sm">
            La respuesta puede provenir de los datos estructurados de los
            luchadores o indicar que no hay evidencia documental suficiente.
          </p>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-white rounded-lg shadow-sm border border-gray-200 p-6">
      <div className="flex items-center gap-2 mb-4">
        <FileText className="w-5 h-5 text-gray-600" />
        <h3 className="text-lg font-semibold text-gray-900">
          Fuentes citadas ({citas.length})
        </h3>
      </div>

      <div className="space-y-3">
        {citas.map((cita) => (
          <div
            key={cita.id_punto || cita.localizador || cita.id}
            id={'cita-' + cita.id.toUpperCase()}
            className="border border-gray-200 rounded-lg p-4 hover:border-gray-300 transition-colors"
          >
            <div className="flex items-start justify-between gap-3 mb-2">
              <div className="flex-1 min-w-0">
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="inline-flex items-center px-2 py-1 rounded-md bg-blue-100 text-blue-800 text-xs font-medium">
                    [{cita.id}]
                  </span>
                  <span className="text-sm font-medium text-gray-800">
                    {cita.nombre_fuente || cita.id_documento}
                  </span>
                  {cita.pagina !== null && (
                    <span className="text-xs text-gray-600">
                      Página {cita.pagina}
                    </span>
                  )}
                  {cita.indice_fragmento !== null && (
                    <span className="text-xs text-gray-600">
                      Fragmento {cita.indice_fragmento}
                    </span>
                  )}
                </div>
              </div>
              {Number.isFinite(cita.puntuacion) && (
                <div className="flex items-center gap-1 flex-shrink-0">
                  <TrendingUp className="w-3 h-3 text-green-600" />
                  <span className="text-xs font-medium text-green-700">
                    {formatearPuntuacion(cita)}
                  </span>
                </div>
              )}
            </div>
            {(cita.localizador ||
              (cita.caracter_inicio !== null &&
                cita.caracter_inicio !== undefined &&
                cita.caracter_fin !== null &&
                cita.caracter_fin !== undefined)) && (
              <p className="mb-2 font-mono text-xs text-gray-500">
                {cita.localizador}
                {cita.caracter_inicio !== null &&
                cita.caracter_inicio !== undefined &&
                cita.caracter_fin !== null &&
                cita.caracter_fin !== undefined
                  ? ' · caracteres ' +
                    cita.caracter_inicio +
                    '-' +
                    cita.caracter_fin
                  : ''}
              </p>
            )}
            <blockquote className="border-l-2 border-blue-200 pl-3 text-sm leading-relaxed text-gray-700">
              {cita.texto}
            </blockquote>
          </div>
        ))}
      </div>
    </div>
  );
};
