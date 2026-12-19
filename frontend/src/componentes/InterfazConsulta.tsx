import { useState } from 'react';
import {
  AlertCircle,
  Lightbulb,
  Loader2,
  MessageSquare,
  Search,
} from 'lucide-react';
import {
  consultar,
  obtenerMensajeErrorApi,
} from '../servicios/api';
import { ModoRecuperacion, RespuestaConsulta, TipoConsulta } from '../tipos';
import { PanelRespuesta } from './PanelRespuesta';

interface PropiedadesInterfazConsulta {
  deshabilitada?: boolean;
}

const LIMITE_PREGUNTA = 1000;
const PREGUNTAS_EJEMPLO = [
  '¿Qué CVE se publicaron después de 2021?',
  'Explicá las CVE publicadas entre 2021 y 2022',
  '¿Qué versiones afectadas menciona el documento?',
  '¿Qué mitigaciones recomienda el aviso de seguridad?',
  '¿Qué condiciones requiere la vulnerabilidad descrita?',
];

export const InterfazConsulta = ({
  deshabilitada = false,
}: PropiedadesInterfazConsulta) => {
  const [pregunta, establecerPregunta] = useState('');
  const [k, establecerK] = useState(30);
  const [tipo, establecerTipo] = useState<TipoConsulta | ''>('');
  const [modo, establecerModo] = useState<ModoRecuperacion | ''>('');
  const [cargando, establecerCargando] = useState(false);
  const [respuesta, establecerRespuesta] =
    useState<RespuestaConsulta | null>(null);
  const [error, establecerError] = useState<string | null>(null);

  const enviarConsulta = async (evento: React.FormEvent) => {
    evento.preventDefault();

    const preguntaNormalizada = pregunta.trim();

    if (!preguntaNormalizada) {
      establecerError('Ingresá una pregunta sobre la documentación');
      return;
    }
    if (preguntaNormalizada.length > LIMITE_PREGUNTA) {
      establecerError(
        'La pregunta no puede superar los ' +
          LIMITE_PREGUNTA +
          ' caracteres'
      );
      return;
    }

    establecerCargando(true);
    establecerError(null);
    establecerRespuesta(null);

    try {
      const resultado = await consultar({
        pregunta: preguntaNormalizada,
        k,
        tipoConsulta: tipo || undefined,
        modoRecuperacion: modo || undefined,
      });
      establecerRespuesta(resultado);
    } catch (errorCapturado) {
      establecerError(
        obtenerMensajeErrorApi(
          errorCapturado,
          'No se pudo procesar la consulta'
        )
      );
    } finally {
      establecerCargando(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="bg-white rounded-lg shadow-sm border border-gray-200 p-6">
        <div className="flex items-center gap-2 mb-4">
          <MessageSquare className="w-5 h-5 text-green-600" />
          <h2 className="text-lg font-semibold text-gray-900">
            Consultar ciberseguridad
          </h2>
        </div>

        <form onSubmit={enviarConsulta} className="space-y-4" noValidate>
          <div>
            <label
              htmlFor="pregunta"
              className="block text-sm font-medium text-gray-700 mb-2"
            >
              Pregunta de ciberseguridad
            </label>
            <textarea
              id="pregunta"
              value={pregunta}
              onChange={(evento) => {
                establecerPregunta(evento.target.value);
                if (error) establecerError(null);
              }}
              placeholder="¿Qué versiones afectadas menciona el documento?"
              disabled={cargando || deshabilitada}
              maxLength={LIMITE_PREGUNTA}
              aria-describedby="ayuda-pregunta conteo-pregunta"
              rows={3}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-2 focus:ring-green-500 focus:border-transparent disabled:opacity-50 disabled:cursor-not-allowed text-sm resize-none"
            />
            <div className="mt-1 flex justify-between gap-4 text-xs text-gray-500">
              <span id="ayuda-pregunta">
                Consultá documentos o los identificadores y fechas de las CVE incorporadas.
              </span>
              <span id="conteo-pregunta">
                {pregunta.length}/{LIMITE_PREGUNTA}
              </span>
            </div>
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <span className="inline-flex items-center gap-1 text-xs font-medium text-gray-600">
                <Lightbulb className="h-3.5 w-3.5" />
                Ejemplos:
              </span>
              {PREGUNTAS_EJEMPLO.map((ejemplo) => (
                <button
                  key={ejemplo}
                  type="button"
                  onClick={() => {
                    establecerPregunta(ejemplo);
                    establecerError(null);
                  }}
                  disabled={cargando || deshabilitada}
                  className="rounded-full border border-gray-200 bg-gray-50 px-2.5 py-1 text-left text-xs text-gray-700 hover:border-green-300 hover:bg-green-50 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {ejemplo}
                </button>
              ))}
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label htmlFor="tipo-consulta" className="mb-2 block text-sm font-medium text-gray-700">
                Tipo de consulta
              </label>
              <select id="tipo-consulta" value={tipo}
                onChange={(evento) => establecerTipo(evento.target.value as TipoConsulta | '')}
                disabled={cargando || deshabilitada}
                className="w-full rounded-md border border-gray-300 p-2 text-sm">
                <option value="">Automático</option>
                <option value="SEMANTICA">Semántica (documental)</option>
                <option value="ESTRUCTURADA">Estructurada (datos exactos)</option>
                <option value="ESTRUCTURADA_SEMANTICA">Combinada (datos y documentos)</option>
              </select>
            </div>
            <div>
              <label htmlFor="modo-recuperacion" className="mb-2 block text-sm font-medium text-gray-700">
                Recuperación documental
              </label>
              <select id="modo-recuperacion" value={modo}
                onChange={(evento) => establecerModo(evento.target.value as ModoRecuperacion | '')}
                disabled={cargando || deshabilitada || tipo === 'ESTRUCTURADA'}
                aria-describedby="ayuda-recuperacion"
                className="w-full rounded-md border border-gray-300 p-2 text-sm">
                <option value="">Configuración del servidor</option>
                <option value="VECTORIAL">Vectorial</option>
                <option value="LEXICA">Léxica (BM25)</option>
                <option value="HIBRIDA">Híbrida (RRF)</option>
              </select>
              <p id="ayuda-recuperacion" className="mt-1 text-xs text-gray-500">
                Se utiliza en consultas semánticas y combinadas.
              </p>
            </div>
          </div>

          <div>
            <label
              htmlFor="valor-k"
              className="block text-sm font-medium text-gray-700 mb-2"
            >
              Máximo de fragmentos documentales (k = {k})
            </label>
            <input
              id="valor-k"
              type="range"
              min="1"
              max="30"
              value={k}
              onChange={(evento) => establecerK(Number(evento.target.value))}
              disabled={cargando || deshabilitada || tipo === 'ESTRUCTURADA'}
              className="w-full h-2 bg-gray-200 rounded-lg appearance-none cursor-pointer accent-green-600 disabled:opacity-50 disabled:cursor-not-allowed"
            />
            <div className="flex justify-between text-xs text-gray-500 mt-1">
              <span>Menos contexto (1)</span>
              <span>Más contexto (30)</span>
            </div>
            <p className="mt-1 text-xs text-gray-500">
              Limita los pasajes documentales; no limita los resultados estructurados.
            </p>
          </div>

          <button
            type="submit"
            disabled={cargando || deshabilitada || !pregunta.trim()}
            className="w-full flex items-center justify-center gap-2 bg-green-600 text-white py-2 px-4 rounded-md hover:bg-green-700 disabled:opacity-50 disabled:cursor-not-allowed transition-colors font-medium"
          >
            {cargando ? (
              <>
                <Loader2 className="w-4 h-4 animate-spin" />
                Consultando...
              </>
            ) : (
              <>
                <Search className="w-4 h-4" />
                Buscar respuesta
              </>
            )}
          </button>
        </form>

        {error && (
          <div
            className="mt-4 flex items-start gap-2 rounded-md border border-red-200 bg-red-50 p-3 text-red-800"
            role="alert"
          >
            <AlertCircle className="mt-0.5 h-4 w-4 flex-shrink-0" />
            <p className="text-sm">{error}</p>
          </div>
        )}
      </div>

      {respuesta && <PanelRespuesta respuesta={respuesta} />}
    </div>
  );
};
