# Plan de mantenimiento de Velox Courier

## Rutinas

| Frecuencia | Actividad | Evidencia |
|---|---|---|
| Cada 5 minutos | Consultar `/api/health/live` y `/api/health/ready` | Historial de disponibilidad en APM |
| Diaria, 02:00 | Backup completo con `backup-sqlserver.ps1` | Archivo `.bak` y `RESTORE VERIFYONLY` |
| Semanal | Restauracion de prueba con `restore-sqlserver.ps1` | Resultado de `DBCC CHECKDB` |
| Semanal | Revisar errores 5xx, latencia, memoria y conexiones | Panel APM y `/api/metrics` |
| Mensual | Actualizar dependencias en una rama y ejecutar `mvn clean verify` | Reporte de pruebas y commit |

## Retencion y recuperacion

- Se conservan los 14 respaldos diarios mas recientes.
- RPO objetivo: 24 horas. RTO objetivo para el entorno academico: 2 horas.
- La restauracion se prueba primero en `velox_courier_restore_test`; no reemplaza la base activa.
- Los secretos viven en `.env` o variables del servicio y nunca se agregan a Git.

## Atencion de incidentes

1. Confirmar liveness y readiness.
2. Revisar el registro de WildFly y las metricas HTTP/JVM.
3. Probar `VeloxDS` desde `jboss-cli`.
4. Corregir en una rama, ejecutar `mvn clean verify` y desplegar el WAR versionado.
5. Restaurar el ultimo `.bak` verificado solo cuando la integridad de datos lo requiera.
