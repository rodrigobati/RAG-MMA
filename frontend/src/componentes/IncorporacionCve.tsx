import { useState } from 'react';
import { incorporarCve, obtenerMensajeErrorApi } from '../servicios/api';

interface PropiedadesIncorporacionCve {
  deshabilitada: boolean;
  alCompletarCarga: () => void;
}

export const IncorporacionCve = ({ deshabilitada, alCompletarCarga }: PropiedadesIncorporacionCve) => {
  const [identificador, establecerIdentificador] = useState('');
  const [cargando, establecerCargando] = useState(false);
  const [mensaje, establecerMensaje] = useState('');
  const [error, establecerError] = useState('');

  const incorporar = async (evento: React.FormEvent) => {
    evento.preventDefault();
    establecerMensaje('');
    establecerError('');
    const cve = identificador.trim().toUpperCase();
    if (!/^CVE-\d{4}-\d{4,}$/.test(cve)) {
      establecerError('Ingresá un identificador como CVE-2021-44224.');
      return;
    }
    establecerCargando(true);
    try {
      const resultado = await incorporarCve(cve);
      establecerMensaje(resultado.mensaje);
      alCompletarCarga();
    } catch (fallo) {
      establecerError(obtenerMensajeErrorApi(fallo, 'No se pudo incorporar la CVE'));
    } finally {
      establecerCargando(false);
    }
  };

  return (
    <section className="mb-6 rounded-lg border border-gray-200 bg-white p-6 shadow-sm">
      <h2 className="mb-2 text-lg font-semibold text-gray-900">Incorporar una CVE desde NVD</h2>
      <p id="ayuda-cve" className="mb-4 text-sm text-gray-600">
        Guarda el documento para el RAG y sus fechas para las consultas estructuradas.
      </p>
      <form onSubmit={incorporar} className="flex flex-wrap items-end gap-3" noValidate>
        <div className="grow">
          <label htmlFor="identificador-cve" className="mb-1 block text-sm font-medium">Identificador CVE</label>
          <input id="identificador-cve" value={identificador}
            onChange={(evento) => establecerIdentificador(evento.target.value)}
            placeholder="CVE-2021-44224" aria-describedby="ayuda-cve"
            disabled={deshabilitada || cargando}
            className="w-full rounded-md border border-gray-300 p-2" />
        </div>
        <button type="submit" disabled={deshabilitada || cargando || !identificador.trim()}
          className="rounded-md bg-blue-600 px-4 py-2 text-white disabled:opacity-50">
          {cargando ? 'Incorporando...' : 'Incorporar CVE'}
        </button>
      </form>
      {mensaje && <p role="status" className="mt-3 text-sm text-green-800">{mensaje}</p>}
      {error && <p role="alert" className="mt-3 text-sm text-red-800">{error}</p>}
    </section>
  );
};
