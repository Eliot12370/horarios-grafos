package com.grafos.horarios.model;

import java.util.ArrayList;
import java.util.List;

public class GrafoNPartito {
    private final List<List<Seccion>> particiones = new ArrayList<>();
    private final List<Seccion> todosLosVertices = new ArrayList<>();
    private boolean[][] matrizAdyacencia;
    private int totalAristas = 0;

    public void agregarParticion(List<Seccion> particion) {
        particiones.add(particion);
        todosLosVertices.addAll(particion);
    }

    public void construirAristasCompatibilidad() {
        int n = todosLosVertices.size();
        matrizAdyacencia = new boolean[n][n];
        totalAristas = 0;

        for (int i = 0; i < n; i++) {
            Seccion u = todosLosVertices.get(i);
            for (int j = i + 1; j < n; j++) {
                Seccion v = todosLosVertices.get(j);
                if (u.esCompatibleCon(v)) {
                    matrizAdyacencia[u.getIdNodo()][v.getIdNodo()] = true;
                    matrizAdyacencia[v.getIdNodo()][u.getIdNodo()] = true;
                    totalAristas++;
                }
            }
        }
    }

    /**
     * Calcula la densidad relativa N-partita:
     * rho = |E| / sum_{1 <= i < j <= N} |V_i| * |V_j|
     */
    public double calcularDensidadNPartita() {
        int paresPosibles = 0;
        int numParticiones = particiones.size();
        for (int i = 0; i < numParticiones; i++) {
            for (int j = i + 1; j < numParticiones; j++) {
                paresPosibles += particiones.get(i).size() * particiones.get(j).size();
            }
        }
        if (paresPosibles == 0) return 0.0;
        return (double) totalAristas / paresPosibles;
    }

    public List<int[]> obtenerListaAristas() {
        List<int[]> aristas = new ArrayList<>();
        int n = todosLosVertices.size();
        if (matrizAdyacencia == null) return aristas;

        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (matrizAdyacencia[i][j]) {
                    aristas.add(new int[]{i, j});
                }
            }
        }
        return aristas;
    }

    public int getNumeroCursos() {
        return particiones.size();
    }

    public List<Seccion> getParticion(int indiceCurso) {
        return particiones.get(indiceCurso);
    }

    public List<List<Seccion>> getParticiones() {
        return particiones;
    }

    public boolean[][] getMatrizAdyacencia() {
        return matrizAdyacencia;
    }

    public int getTotalVertices() {
        return todosLosVertices.size();
    }

    public int getTotalAristas() {
        return totalAristas;
    }
}