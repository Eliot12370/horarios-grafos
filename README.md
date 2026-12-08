# Optimizador de horarios universitarios

Aplicación web para organizar horarios universitarios a partir de cursos, secciones y bloques horarios. El servidor construye un grafo de compatibilidad N-partito y utiliza `ForwardCheckingSolver` para buscar combinaciones que respeten los cruces de horario y el límite de créditos, dando prioridad a los cursos marcados como prioritarios.

## Descripción

Cada curso seleccionado aporta una partición de vértices; cada vértice corresponde a una sección posible del curso. Una arista une dos secciones de cursos distintos cuando sus bloques horarios son compatibles. El motor busca conjuntos de secciones mutuamente compatibles, con a lo sumo una sección por curso, y devuelve las soluciones de mayor prioridad y cardinalidad encontradas, ordenadas por preferencia y horas muertas.

La aplicación expone una interfaz web servida desde los recursos estáticos de Spring Boot. Permite cargar una oferta desde Excel o registrar cursos manualmente, elegir cursos y preferencias de sección, configurar créditos máximos y solicitar horarios y la visualización del grafo.

## Características principales

- Importación de oferta académica desde archivos `.xlsx` y descarga de una plantilla.
- Catálogo de cursos con filtro por ciclo o búsqueda por código y nombre.
- Registro manual de cursos, secciones y bloques horarios.
- Selección de cursos prioritarios, orden y activación de secciones preferidas.
- Búsqueda con retroceso recursivo, selección de variables MRV jerárquica, Forward Checking y podas Branch & Bound.
- Visualización de horarios en una grilla y de las particiones y aristas del grafo.
- Límite de créditos, ranking de soluciones y métricas de búsqueda en la respuesta del optimizador.

## Arquitectura y estructura del proyecto

El código Java se encuentra en el paquete raíz `com.grafos.horarios`:

| Paquete | Responsabilidad | Clases principales |
|---|---|---|
| `com.grafos.horarios` | Punto de entrada Spring Boot | `HorariosGrafosApplication` |
| `com.grafos.horarios.controller` | Endpoints REST y construcción de la instancia que se optimiza | `HorarioController` |
| `com.grafos.horarios.service` | Ingesta de hojas Excel | `ExcelImportService` |
| `com.grafos.horarios.model` | Grafo, secciones y bloques horarios usados por el algoritmo | `GrafoNPartito`, `Seccion`, `BloqueHorario` |
| `com.grafos.horarios.algorithm` | Búsqueda y representación de resultados | `ForwardCheckingSolver`, `SolucionHorario` |
| `com.grafos.horarios.entity` | Entidades persistidas mediante JPA | `CursoEntity`, `SeccionEntity`, `BloqueEntity` |
| `com.grafos.horarios.repository` | Acceso al catálogo persistido | `CursoRepository` |

Recursos relevantes:

```text
src/main/resources/
├── application.properties
└── static/
    ├── index.html
    ├── app.js
    └── styles.css
```

`HorarioController` expone las rutas bajo `/api/horarios`. `index.html`, `app.js` y `styles.css` implementan la interfaz servida por Spring Boot. `CursoRepository` persiste el catálogo; `ExcelImportService` transforma el archivo importado en entidades. Al optimizar, el controlador convierte la selección del usuario en objetos del modelo, construye las aristas de compatibilidad y llama a `ForwardCheckingSolver.resolver`.

### API disponible

| Método | Ruta | Uso |
|---|---|---|
| `GET` | `/api/horarios/catalogo` | Obtiene el catálogo de cursos. |
| `POST` | `/api/horarios/cursos` | Registra un curso con secciones y bloques horarios en JSON. |
| `POST` | `/api/horarios/importar-excel` | Importa un `.xlsx` enviado como multipart en el campo `file`. |
| `GET` | `/api/horarios/plantilla-excel` | Descarga `plantilla_horarios.xlsx`. |
| `POST` | `/api/horarios/optimizar` | Ejecuta el solver y devuelve resultados y datos del grafo. |

La petición de optimización contiene `creditosMaximos`, `topK` y `cursos`. Cada elemento de `cursos` incluye `cursoId`, `esPrioritario` y `seccionesIdsOrdenadas`, cuya posición determina el orden de preferencia. La respuesta incluye `resultado` —con soluciones y métricas— y `grafo`, con las particiones y la lista de aristas.

## Modelo matemático y algoritmo

### Grafo N-partito ponderado

`GrafoNPartito` representa las particiones como cursos seleccionados y sus vértices como secciones disponibles:

$$
V = \bigcup_{i=1}^{N} V_i
$$

Una arista conecta dos vértices de cursos distintos solo si sus secciones no se solapan en ningún bloque horario. Se almacena en la matriz booleana simétrica `matrizAdyacencia`. No se crean aristas entre secciones del mismo curso. La densidad relativa se calcula entre pares de particiones:

$$
\rho = \frac{|E|}{\sum_{1 \le i < j \le N} |V_i|\,|V_j|}
$$

Si no existen pares posibles, la densidad es `0`.

### Secciones, bloques y pesos

`Seccion` guarda el curso, sección, profesor, créditos, indicador `esPrioritario`, orden de preferencia `prioridadOrden` y lista de bloques. `BloqueHorario` usa índices enteros desde `0` hasta `14`: el índice `0` corresponde a las 08:00 y el `14` a las 22:00. Los bloques son intervalos semiabiertos `[inicioHora, finHora)`, de modo que `[0, 2)` y `[2, 4)` son contiguos y no se solapan. El constructor verifica los límites del intervalo y que el inicio sea menor que el fin.

La granularidad implementada es de horas enteras: el importador Excel extrae el componente de hora de `Hora_Inicio` y `Hora_Fin`, y el registro web convierte minutos a horas mediante división entera. Los minutos distintos de `:00` no se conservan como precisión adicional.

Para un curso con `m` secciones consideradas, la sección de rango `r`, donde `r = prioridadOrden` y `1` es la preferida, recibe el peso:

$$
w(v) = \frac{m-r+1}{m}\,\alpha,\qquad
\alpha =
\begin{cases}
2 & \text{si el curso es prioritario}\\
1 & \text{en otro caso}
\end{cases}
$$

### Búsqueda y criterios de orden

`ForwardCheckingSolver.resolver` prepara los dominios ordenados por rango y llama a la búsqueda recursiva `backtrackMaxCliqueRelajado`. La heurística MRV es jerárquica: primero selecciona entre particiones prioritarias la de menor dominio residual; cuando no quedan prioritarias pendientes, elige la partición de menor dominio entre las restantes. Al incluir una sección, Forward Checking filtra los dominios pendientes y conserva solo las secciones adyacentes a la elegida. También existe una rama de omisión de curso, sujeta a las reglas específicas del solver para particiones prioritarias, y la inclusión está condicionada por `creditosMaximos`.

Las podas Branch & Bound usan cotas superiores de cursos prioritarios alcanzables y, en caso de empate, de cardinalidad total. Las soluciones se comparan en este orden:

1. Mayor número de cursos prioritarios incluidos.
2. Mayor número total de cursos incluidos.
3. Mayor aptitud extendida, calculada como preferencia total menos una penalización pequeña por las horas muertas.

`SolucionHorario` calcula:

$$
\text{aptitud extendida}
= \sum_{v \in K} w(v) - \varepsilon\,H_{\text{muertas}},
\qquad \varepsilon = 10^{-4}
$$

Las horas muertas se obtienen sumando los huecos positivos entre bloques consecutivos de cada día; se exponen como horas enteras y como minutos. El solver informa nodos evaluados, ramas podadas, tiempo en milisegundos, densidad, vértices, aristas y cantidades de cursos prioritarios y totales. El `topK` se aplica después de ordenar las soluciones registradas.

## Stack tecnológico

| Tecnología | Uso / versión declarada |
|---|---|
| Java | 21, mediante toolchain de Gradle |
| Spring Boot | Plugin y dependencias `4.2.0` |
| Gradle | Wrapper `9.9.2` |
| Spring MVC | Aplicación web y endpoints REST mediante `spring-boot-starter-webmvc` |
| Spring Data JPA | Persistencia del catálogo mediante `spring-boot-starter-data-jpa` |
| Hibernate | Proveedor JPA configurado a través de Spring Boot |
| H2 | Base de datos local en archivo |
| Apache POI | Lectura y generación de archivos `.xlsx` (`poi-ooxml` `5.2.5`) |
| Microsoft SQL Server JDBC | Dependencia runtime declarada; la configuración actual de la aplicación usa H2 |
| HTML, CSS y JavaScript | Interfaz web en `src/main/resources/static` |

La configuración de `application.properties` usa `jdbc:h2:file:./data/cursos`, usuario `sa` sin contraseña y `spring.jpa.hibernate.ddl-auto=update`. El tamaño máximo configurado para la petición multipart y para cada archivo es `10MB`. Aunque el driver de SQL Server está declarado como dependencia runtime, no es la base seleccionada por la configuración actual.

## Requisitos e instalación

- JDK 21 instalado.
- Acceso a Maven Central durante la primera resolución de dependencias de Gradle.
- Windows PowerShell o una terminal compatible con el Gradle Wrapper incluido.

Clona o descarga el proyecto, abre una terminal en la raíz y ejecuta:

```powershell
.\gradlew.bat bootRun
```

Gradle compila el proyecto y arranca Spring Boot. Abre `http://localhost:8080` en el navegador para usar la interfaz. Para compilar sin iniciar la aplicación:

```powershell
.\gradlew.bat build
```

## Uso

### Ingesta desde Excel

1. En la interfaz, descarga **Plantilla** o utiliza el endpoint `GET /api/horarios/plantilla-excel`.
2. Completa la primera hoja del `.xlsx` con estas columnas, en este orden: `Ciclo`, `Codigo`, `Curso`, `Creditos`, `Seccion`, `Profesor`, `Dia`, `Hora_Inicio`, `Hora_Fin`. Cada fila representa un bloque horario; las filas con el mismo código de curso y código de sección se agrupan.
3. Carga el archivo con **Cargar Excel (.xlsx)**. El endpoint de importación recibe el archivo en el campo multipart `file`.
4. La importación actual elimina primero los cursos almacenados y luego guarda la oferta leída del archivo; por tanto, reemplaza el catálogo existente. Las horas se expresan como horas enteras dentro del rango 08:00 a 22:00, con inicio anterior al fin. El importador reconoce nombres de día de lunes a sábado y domingo; el día que no coincide con los patrones reconocidos se asigna a domingo. La grilla de la interfaz muestra lunes a sábado.

También se pueden crear cursos manualmente con **Registrar Curso**, indicando ciclo, código, nombre, créditos, secciones, profesor y bloques.

### Generación de horarios

1. Selecciona cursos del catálogo; puedes filtrar por ciclo o buscar por nombre/código.
2. Marca como obligatorio/prioritario cualquier curso que deba tener preferencia en la búsqueda.
3. Abre **Secciones** para reordenar secciones, desactivar las que no deseas incluir y guardar las preferencias. La primera sección activa recibe el rango de preferencia más alto.
4. Configura los créditos máximos y el número `Top K` de soluciones que deseas mostrar.
5. Pulsa **Generar Horario y Grafo**. La interfaz presenta el horario seleccionado, el ranking disponible, las métricas y una vista del grafo.

**Nota sobre el estado de la interfaz:** `app.js` intenta registrar un listener para el elemento `btnBdAddBloque`, que no está definido en `index.html`. Al no existir el elemento, la inicialización JavaScript se detiene en ese punto; la interfaz tal como está puede no cargar el catálogo ni responder a sus controles. Esta observación describe el código actual y no se corrige desde este README.

La API `POST /api/horarios/optimizar` también se puede invocar directamente con un cuerpo como:

```json
{
  "creditosMaximos": 22,
  "topK": 5,
  "cursos": [
    {
      "cursoId": 1,
      "esPrioritario": true,
      "seccionesIdsOrdenadas": [10, 11]
    }
  ]
}
```

Los valores del ejemplo son ilustrativos; `cursoId` y los identificadores de sección deben corresponder a datos existentes en el catálogo.

## Autores

Integrantes de **UNI - FIIS**:

- `[Nombre y apellidos del integrante 1]`
- `[Nombre y apellidos del integrante 2]`
- `[Nombre y apellidos del integrante 3]`
