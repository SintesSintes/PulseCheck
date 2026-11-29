# PulseCheck

es una aplicación web para monitorear la disponibilidad (uptime) y la latencia de APIs y servicios HTTP en tiempo real.Permite registrar endpoints, ejecutar comprobaciones periódicas de forma concurrente y no bloqueante, guardar el historial de resultados y ver los cambios de estado al instante en un dashboard sin necesidad de recargar la página.

# ¿Por qué este proyecto?

El objetivo principal de PulseCheck es aplicar en un caso de uso real una arquitectura reactiva de extremo a extremo:Ejecutar múltiples peticiones HTTP en paralelo sin bloquear hilos usando Spring WebFlux y WebClient.Transmitir actualizaciones en vivo hacia el navegador mediante Server-Sent Events (SSE).
Trabajar con persistencia no bloqueante en MongoDB.Incorporar prácticas de calidad de código como testing reactivo (StepVerifier), Mutation Testing (PIT) y análisis estático con SonarQube.Funcionalidades principalesGestión de monitores: Alta, edición, listado, pausa/reanudación y eliminación de endpoints a monitorear.
Chequeos concurrentes: Evaluación periódica de URLs activas controlando códigos HTTP esperados, errores de conexión y timeouts.Tiempo real (SSE): Actualización automática del estado (UP, DOWN, TIMEOUT) y la latencia en el dashboard.Historial y métricas: Consulta de los últimos chequeos, porcentaje de uptime y latencia promedio por servicio.

# Stack tecnológico

Backend: Java 21Spring Boot 3 & Spring WebFlux (Project Reactor)Spring Security (WebFlux)Spring Data Reactive MongoDB
Frontend: Angular (Standalone Components, Signals y RxJS)Consumo de SSE mediante EventSource
Testing y calidad: JUnit 5, Mockito y StepVerifierPIT (Pitest) para Mutation TestingSonarQube para análisis estático
Infraestructura: Docker y Docker ComposeGitHub Actions (CI)
Estructura del repositorio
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

