# Interfaz web del RAG de MMA/UFC

Interfaz React y TypeScript del sistema. Permite inicializar la colección, subir perfiles PDF y consultar el RAG.

Desde la raíz del repositorio, el sistema completo se inicia con:

```powershell
docker compose up -d --build
```

La interfaz queda disponible en `http://localhost:5173`.

Para desarrollo local:

```powershell
cd frontend
npm ci
npm run dev
```

La variable `VITE_API_BASE_URL` permite reemplazar la dirección predeterminada de la API. La imagen Docker usa `/api`, que Nginx redirige al contenedor `java-api`.
