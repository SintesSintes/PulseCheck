# PulseCheck

**PulseCheck** es una aplicación web para monitorear la disponibilidad (*uptime*) y la latencia de APIs y servicios HTTP en tiempo real.

Permite registrar endpoints, ejecutar comprobaciones periódicas de forma concurrente y no bloqueante, guardar el historial de resultados y ver los cambios de estado al instante en un dashboard sin necesidad de recargar la página.

---

## ¿Por qué este proyecto?

El objetivo principal de PulseCheck es aplicar en un caso de uso real una arquitectura reactiva de extremo a extremo:

* Ejecutar múltiples peticiones HTTP en paralelo sin bloquear hilos usando **Spring WebFlux** y `WebClient`.
* Transmitir actualizaciones en vivo hacia el navegador mediante **Server-Sent Events (SSE)**.
* Trabajar con persistencia no bloqueante en **MongoDB**.
* Incorporar prácticas de calidad de código como **testing reactivo (`StepVerifier`)**, **Mutation Testing (PIT)** y análisis estático con **SonarQube**.

---

## Funcionalidades principales

* **Gestión de monitores:** Alta, edición, listado, pausa/reanudación y eliminación de endpoints a monitorear.
* **Chequeos concurrentes:** Evaluación periódica de URLs activas controlando códigos HTTP esperados, errores de conexión y *timeouts*.
* **Tiempo real (SSE):** Actualización automática del estado (`UP`, `DOWN`, `TIMEOUT`) y la latencia en el dashboard.
* **Historial y métricas:** Consulta de los últimos chequeos, porcentaje de *uptime* y latencia promedio por servicio.

---

## Stack tecnológico

**Backend**
* Java 21
* Spring Boot 4 & Spring WebFlux (Project Reactor)
* Spring Security (WebFlux)
* Spring Data Reactive MongoDB

**Frontend**
* Angular (Standalone Components, Signals y RxJS)
* Consumo de SSE mediante `EventSource`

**Testing y calidad**
* JUnit 5, Mockito y `StepVerifier`
* PIT (Pitest) para *Mutation Testing*
* SonarQube para análisis estático

**Infraestructura**
* Docker y Docker Compose
* GitHub Actions (CI)

---

## Estructura del repositorio

```text
pulsecheck/
├── backend/            # API REST reactiva y motor de health checks (Java 21 / WebFlux)
│   └── src/main/java/com/pulsecheck/
│       ├── config/
│       ├── controller/
│       ├── dto/
│       │   ├── request/
│       │   └── response/
│       ├── entity/
│       ├── exception/
│       ├── mapper/
│       ├── repository/
│       ├── security/
│       ├── service/
│       │   └── impl/
│       └── util/
├── frontend/           # Dashboard web en Angular
└── docker-compose.yml  # Servicios de base de datos, app y herramientas de calidad
```

---

## Endpoints principales

Todos los recursos se exponen bajo `/api/`:

| Método | Endpoint | Descripción |
| :--- | :--- | :--- |
| `POST` | `/api/monitors` | Registrar un nuevo monitor |
| `GET` | `/api/monitors` | Listar todos los monitores |
| `GET` | `/api/monitors/{id}` | Obtener detalle de un monitor |
| `PUT` | `/api/monitors/{id}` | Actualizar configuración de un monitor |
| `PATCH` | `/api/monitors/{id}/toggle` | Activar o pausar un monitor |
| `DELETE` | `/api/monitors/{id}` | Eliminar un monitor y su historial |
| `GET` | `/api/monitors/{id}/history` | Historial de chequeos y métricas |
| `GET` | `/api/monitors/stream` | Stream de eventos en tiempo real (SSE) |

---

## Estado del proyecto

En desarrollo activo. Próximamente se agregarán:
* Instrucciones de levantamiento local con Docker Compose.
* Capturas y demo del dashboard en vivo.
* Reportes de cobertura, Mutation Testing (PIT) y Quality Gate de SonarQube.

---

## Autor

**Pablo Sintes**  
[LinkedIn](https://www.linkedin.com/in/pablo-sintes-b75131248/)
