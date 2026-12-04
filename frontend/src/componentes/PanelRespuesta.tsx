import { Database, FileCheck2 } from 'lucide-react';
import { ModoRecuperacion, RespuestaConsulta, TipoConsulta } from '../tipos';
import { ListaCitas } from './ListaCitas';

interface PropiedadesPanelRespuesta {
  respuesta: RespuestaConsulta;
}

const etiquetasRecuperacion: Record<ModoRecuperacion, string> = {
  VECTORIAL: 'Búsqueda vectorial',
  LEXICA: 'Búsqueda léxica (BM25)',
  HIBRIDA: 'Búsqueda híbrida',
};

const etiquetasTipo: Record<TipoConsulta, string> = {
  SEMANTICA: 'Consulta semántica',
  ESTRUCTURADA: 'Consulta estructurada',
  ESTRUCTURADA_SEMANTICA: 'Consulta combinada',
};

const representarRespuesta = (
  textoRespuesta: string,
  idsCitas: Set<string>
) =>
  textoRespuesta.split(/(\[C\d+\])/gi).map((parte, indice) => {
    const coincidencia = /^\[(C\d+)\]$/i.exec(parte);
    if (!coincidencia) {
      return (
        <span key={String(indice) + '-' + parte.slice(0, 8)}>
          {parte}
        </span>
      );
    }

    const idCita = coincidencia[1].toUpperCase();
    if (!idsCitas.has(idCita)) {
      return (
        <span key={idCita + '-' + String(indice)}>
          {parte}
        </span>
      );
    }

    return (
      <a
        key={idCita + '-' + String(indice)}
        href={'#cita-' + idCita}
        className="mx-0.5 rounded bg-blue-100 px-1 py-0.5 font-semibold text-blue-800 hover:bg-blue-200 focus:outline-none focus:ring-2 focus:ring-blue-500"
        aria-label={'Ir a la fuente ' + idCita}
      >
        [{idCita}]
      </a>
    );
  });

export const PanelRespuesta = ({
  respuesta,
}: PropiedadesPanelRespuesta) => {
  const citas = Array.isArray(respuesta.citas) ? respuesta.citas : [];
  const idsCitas = new Set(
    citas.map((cita) => cita.id.toUpperCase())
  );
  const tieneCitas = citas.length > 0;

  return (
    <section className="space-y-4" aria-live="polite">
      <div className="rounded-lg border border-green-200 bg-gradient-to-br from-green-50 to-blue-50 p-6 shadow-sm">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-700">
            Respuesta
          </h3>
          <span
            className={
              'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium ' +
              (tieneCitas
                ? 'bg-blue-100 text-blue-800'
                : 'bg-slate-100 text-slate-700')
            }
          >
            {tieneCitas ? (
              <FileCheck2 className="h-3.5 w-3.5" />
            ) : (
              <Database className="h-3.5 w-3.5" />
            )}
            {tieneCitas
              ? 'Con evidencia documental'
              : 'Sin fragmentos documentales citados'}
          </span>
        </div>

        {respuesta.tipoConsulta && (
          <p className="mb-2 text-xs text-gray-600">{etiquetasTipo[respuesta.tipoConsulta]}</p>
        )}
        {respuesta.recuperacion && (
          <p className="mb-2 text-xs text-gray-600">
            {etiquetasRecuperacion[respuesta.recuperacion.modo]}
            {respuesta.recuperacion.degradada && ' · modo parcial'}
          </p>
        )}

        <p className="whitespace-pre-wrap leading-relaxed text-gray-900">
          {representarRespuesta(respuesta.respuesta, idsCitas)}
        </p>
      </div>

      {respuesta.tipoConsulta === 'ESTRUCTURADA' ? (
        <p className="text-sm text-gray-600">
          Este recorrido utiliza datos estructurados. Los listados incluyen las referencias de origen.
        </p>
      ) : (
        <ListaCitas citas={citas} />
      )}
    </section>
  );
};
