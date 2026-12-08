package com.grafos.horarios.algorithm;

import com.grafos.horarios.model.GrafoNPartito;
import com.grafos.horarios.model.Seccion;

import java.util.*;

public class ForwardCheckingSolver {

    public static class ResultadoOptimizacion {
        public final List<SolucionHorario> topSoluciones;
        public final long nodosEvaluados;
        public final long ramasPodadas;
        public final double tiempoMs;
        public final double densidadGrafo;
        public final int totalVertices;
        public final int totalAristas;
        public final int maxCursosLogrados;
        public final int cursosSolicitados;
        public final int maxPrioritariosLogrados;
        public final int totalPrioritariosSolicitados;
        public final boolean todosPrioritariosIncluidos;

        public ResultadoOptimizacion(List<SolucionHorario> topSoluciones, long nodosEvaluados,
                                     long ramasPodadas, double tiempoMs, GrafoNPartito grafo,
                                     int maxPrioritariosLogrados, int totalPrioritariosSolicitados) {
            this.topSoluciones = topSoluciones;
            this.nodosEvaluados = nodosEvaluados;
            this.ramasPodadas = ramasPodadas;
            this.tiempoMs = tiempoMs;
            this.densidadGrafo = grafo.calcularDensidadNPartita();
            this.totalVertices = grafo.getTotalVertices();
            this.totalAristas = grafo.getTotalAristas();
            this.cursosSolicitados = grafo.getNumeroCursos();
            this.maxCursosLogrados = topSoluciones.isEmpty() ? 0 : topSoluciones.get(0).getTotalCursosIncluidos();
            this.maxPrioritariosLogrados = maxPrioritariosLogrados;
            this.totalPrioritariosSolicitados = totalPrioritariosSolicitados;
            this.todosPrioritariosIncluidos = (maxPrioritariosLogrados == totalPrioritariosSolicitados);
        }
    }

    private long nodosEvaluados;
    private long ramasPodadas;
    private int mejorPrioritarios;
    private int mejorCardinalidad;
    private int totalPrioritariosSolicitados;
    private final List<SolucionHorario> solucionesValidas = new ArrayList<>();

    public ResultadoOptimizacion resolver(GrafoNPartito grafo, int creditosMaximos, int topK) {
        this.nodosEvaluados = 0;
        this.ramasPodadas = 0;
        this.mejorPrioritarios = 0;
        this.mejorCardinalidad = 0;
        this.solucionesValidas.clear();

        long inicio = System.nanoTime();
        int n = grafo.getNumeroCursos();
        boolean[][] adj = grafo.getMatrizAdyacencia();

        List<List<Seccion>> dominiosIniciales = new ArrayList<>();
        boolean[] esParticionPrioritaria = new boolean[n];
        int[] creditosParticion = new int[n];
        int contPrioritarios = 0;

        for (int i = 0; i < n; i++) {
            List<Seccion> secs = new ArrayList<>(grafo.getParticion(i));
            secs.sort(Comparator.comparingInt(Seccion::getPrioridadOrden));
            dominiosIniciales.add(secs);
            if (!secs.isEmpty()) {
                esParticionPrioritaria[i] = secs.get(0).isEsPrioritario();
                creditosParticion[i] = secs.get(0).getCreditos();
                if (esParticionPrioritaria[i]) contPrioritarios++;
            }
        }
        this.totalPrioritariosSolicitados = contPrioritarios;

        boolean[] procesada = new boolean[n];
        backtrackMaxCliqueRelajado(
                grafo, adj, dominiosIniciales, procesada,
                esParticionPrioritaria, creditosParticion,
                new ArrayList<>(), 0, 0, creditosMaximos
        );

        Collections.sort(solucionesValidas);
        List<SolucionHorario> top = solucionesValidas.size() > topK
                ? solucionesValidas.subList(0, topK)
                : new ArrayList<>(solucionesValidas);

        double tiempoMs = (System.nanoTime() - inicio) / 1_000_000.0;
        return new ResultadoOptimizacion(
                top, nodosEvaluados, ramasPodadas, tiempoMs,
                grafo, mejorPrioritarios, totalPrioritariosSolicitados
        );
    }

    private void backtrackMaxCliqueRelajado(
            GrafoNPartito grafo,
            boolean[][] adj,
            List<List<Seccion>> dominios,
            boolean[] procesada,
            boolean[] esParticionPrioritaria,
            int[] creditosParticion,
            List<Seccion> cliqueActual,
            int prioritariosActuales,
            int creditosActuales,
            int creditosMaximos) {

        int n = dominios.size();
        int pendientesTotales = 0;
        int pendientesPrioritarias = 0;
        for (int i = 0; i < n; i++) {
            if (!procesada[i]) {
                pendientesTotales++;
                if (esParticionPrioritaria[i]) pendientesPrioritarias++;
            }
        }

        // Poda Branch & Bound 1: cota superior de cursos prioritarios alcanzables
        if (prioritariosActuales + pendientesPrioritarias < mejorPrioritarios) {
            ramasPodadas++;
            return;
        }

        // Poda Branch & Bound 2: si empatamos mejorPrioritarios, verificar cota de cardinalidad total
        if (prioritariosActuales + pendientesPrioritarias == mejorPrioritarios
                && cliqueActual.size() + pendientesTotales < mejorCardinalidad) {
            ramasPodadas++;
            return;
        }

        // Caso base: todas las particiones evaluadas
        if (pendientesTotales == 0) {
            if (!cliqueActual.isEmpty()) {
                if (prioritariosActuales > mejorPrioritarios) {
                    mejorPrioritarios = prioritariosActuales;
                    mejorCardinalidad = cliqueActual.size();
                } else if (prioritariosActuales == mejorPrioritarios && cliqueActual.size() > mejorCardinalidad) {
                    mejorCardinalidad = cliqueActual.size();
                }

                if (prioritariosActuales == mejorPrioritarios && cliqueActual.size() == mejorCardinalidad) {
                    Set<String> incluidos = new HashSet<>();
                    for (Seccion s : cliqueActual) incluidos.add(s.getCursoCodigo());

                    List<String> omitidos = new ArrayList<>();
                    List<String> prioritariosOmitidos = new ArrayList<>();
                    for (int i = 0; i < n; i++) {
                        List<Seccion> p = grafo.getParticion(i);
                        if (!p.isEmpty()) {
                            String etiqueta = p.get(0).getCursoCodigo() + " - " + p.get(0).getCursoNombre();
                            if (!incluidos.contains(p.get(0).getCursoCodigo())) {
                                omitidos.add(etiqueta);
                                if (p.get(0).isEsPrioritario()) {
                                    prioritariosOmitidos.add(etiqueta);
                                }
                            }
                        }
                    }
                    solucionesValidas.add(new SolucionHorario(
                            cliqueActual, omitidos, prioritariosOmitidos, totalPrioritariosSolicitados
                    ));
                }
            }
            return;
        }

        // Heurística MRV (Fail-First): priorizar primero particiones prioritarias con menor dominio residual
        int varSeleccionada = -1;
        int minDominio = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            if (!procesada[i] && esParticionPrioritaria[i]) {
                int tam = dominios.get(i).size();
                if (tam < minDominio) {
                    minDominio = tam;
                    varSeleccionada = i;
                }
            }
        }
        if (varSeleccionada == -1) {
            for (int i = 0; i < n; i++) {
                if (!procesada[i]) {
                    int tam = dominios.get(i).size();
                    if (tam < minDominio) {
                        minDominio = tam;
                        varSeleccionada = i;
                    }
                }
            }
        }

        procesada[varSeleccionada] = true;
        List<Seccion> candidatos = dominios.get(varSeleccionada);
        boolean esPrioritaria = esParticionPrioritaria[varSeleccionada];
        int creditosCurso = creditosParticion[varSeleccionada];
        boolean cabePorCreditos = (creditosActuales + creditosCurso <= creditosMaximos);

        boolean algunaInclusionViableParaPrioritarios = false;

        // RAMA 1: Incluir una sección del curso si no excede C_max
        if (cabePorCreditos && !candidatos.isEmpty()) {
            for (Seccion v : candidatos) {
                nodosEvaluados++;

                List<List<Seccion>> nuevosDominios = new ArrayList<>(n);
                boolean dejaOtroPrioritarioVacio = false;

                for (int j = 0; j < n; j++) {
                    if (procesada[j]) {
                        nuevosDominios.add(dominios.get(j));
                    } else {
                        List<Seccion> filtrado = new ArrayList<>();
                        for (Seccion u : dominios.get(j)) {
                            if (adj[v.getIdNodo()][u.getIdNodo()]) {
                                filtrado.add(u);
                            }
                        }
                        if (esParticionPrioritaria[j] && filtrado.isEmpty()) {
                            dejaOtroPrioritarioVacio = true;
                        }
                        nuevosDominios.add(filtrado);
                    }
                }

                if (!dejaOtroPrioritarioVacio) {
                    algunaInclusionViableParaPrioritarios = true;
                }

                cliqueActual.add(v);
                backtrackMaxCliqueRelajado(
                        grafo, adj, nuevosDominios, procesada,
                        esParticionPrioritaria, creditosParticion,
                        cliqueActual,
                        prioritariosActuales + (esPrioritaria ? 1 : 0),
                        creditosActuales + v.getCreditos(),
                        creditosMaximos
                );
                cliqueActual.remove(cliqueActual.size() - 1);
            }
        } else if (!cabePorCreditos && !candidatos.isEmpty()) {
            ramasPodadas++;
        }

        // RAMA 2: Omitir este curso
        // Si es prioritario, SOLO se permite omitirlo si excede C_max, no tiene candidatos
        // o todas sus secciones dejan en 0 el dominio de otro curso prioritario pendiente.
        boolean puedeOmitirse = !esPrioritaria || !cabePorCreditos || candidatos.isEmpty() || !algunaInclusionViableParaPrioritarios;

        if (puedeOmitirse) {
            int nuevoPendPrioritarias = pendientesPrioritarias - (esPrioritaria ? 1 : 0);
            int nuevoPendTotales = pendientesTotales - 1;

            boolean valeLaPenaOmitir = (prioritariosActuales + nuevoPendPrioritarias > mejorPrioritarios)
                    || (prioritariosActuales + nuevoPendPrioritarias == mejorPrioritarios
                    && cliqueActual.size() + nuevoPendTotales >= mejorCardinalidad);

            if (valeLaPenaOmitir) {
                backtrackMaxCliqueRelajado(
                        grafo, adj, dominios, procesada,
                        esParticionPrioritaria, creditosParticion,
                        cliqueActual, prioritariosActuales, creditosActuales, creditosMaximos
                );
            } else {
                ramasPodadas++;
            }
        } else {
            ramasPodadas++;
        }

        procesada[varSeleccionada] = false;
    }
}