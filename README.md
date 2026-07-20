# Velox Courier Jakarta EE

Migracion independiente del sistema Velox Courier a Java/Jakarta EE. El proyecto Node.js original permanece en `C:\Users\joune\Documents\New project`; esta version vive en `C:\Users\joune\Documents\VC!Java` y utiliza la misma base SQL Server.

## Arquitectura

- Presentacion: JSP, HTML5, CSS3 y JavaScript.
- Controladores: Servlets bajo `/api/*`.
- Negocio: EJB `@Stateless`.
- Persistencia/DAO: JPA con Hibernate y entidades para las nueve tablas existentes.
- Servicios transversales: CDI para JSON, PBKDF2, tokens, metricas y PDFBox.
- Servidor: WildFly 39 con datasource JNDI `java:/jdbc/VeloxDS`.

No es Spring Boot. Es una aplicacion Jakarta EE empaquetada como WAR, con Maven para compilacion, pruebas y dependencias.

## Construir y desplegar

La configuracion privada de esta version vive en `VC!Java\.env` y esta excluida de Git. En una instalacion nueva, se parte de `.env.example`; el despliegue genera y conserva automaticamente la clave de firma de sesiones cuando aun no existe.

```powershell
cd "C:\Users\joune\Documents\VC!Java"
powershell -ExecutionPolicy Bypass -File .\deploy\build-and-deploy.ps1
```

El script ejecuta `mvn clean verify`, instala el driver JDBC, configura el datasource, despliega `target\velox-courier.war` y deja el sistema en:

- Aplicacion: `http://localhost:3000/index.html`
- Liveness: `http://localhost:3000/api/health/live`
- Readiness SQL Server: `http://localhost:3000/api/health/ready`
- Metricas Prometheus/APM: `http://localhost:3000/api/metrics`

Para detener WildFly:

```powershell
.\deploy\stop-velox.ps1
```

## Seguridad

- Contraseñas PBKDF2-HMAC-SHA512 compatibles con los registros generados por Node.
- Regla validada en frontend y backend: 8 a 15 caracteres, mayuscula, minuscula, numero y simbolo.
- Token HMAC con vigencia de ocho horas y alcance por rol, tienda y motorizado.
- Cinco intentos de login por IP cada quince minutos.
- Consultas SQL parametrizadas mediante JPA/Hibernate.
- Cabeceras CSP, `X-Frame-Options`, `nosniff`, `Referrer-Policy` y un ID por solicitud.

## Pruebas

```powershell
mvn clean verify
```

Las pruebas cubren politica de contraseñas, compatibilidad con hashes Node actuales y heredados, firma de tokens, presencia de JPA/EJB y generacion/apertura del PDF.

## Informes y monitoreo

Se conservan nueve informes: reporte formal, novedades, ficha individual, entregas, motorizados, costos y calidad, resumen anual, tendencias mensuales y continuidad operativa. La vista, impresion y PDF usan el mismo snapshot durante quince minutos.

ManageEngine puede registrar:

- URL monitor: `/api/health/live` y `/api/health/ready`.
- Java Runtime/JVM: CPU, heap, hilos y GC del proceso WildFly.
- SQL Server: disponibilidad y tiempos del datasource.
- APM: solicitudes, errores, latencia y transacciones de Servlets/EJB.

El plan de backups, restauracion, tareas programadas y retencion esta en `maintenance\PLAN-MANTENIMIENTO.md`.
