package com.grafos.horarios.algorithm;

import com.grafos.horarios.model.BloqueHorario;
import com.grafos.horarios.model.Seccion;

import java.util.*;

public class SolucionHorario implements Comparable<SolucionHorario> {
    private static final double EPSILON_HORAS_MUERTAS = 1e-4;

    private final List<Seccion> seccionesElegidas;
    private final List<String> cursosOmitidos;
    private final List<String> cursosPrioritariosOmitidos;
    private final int cursosPrioritariosIncluidos;
    private final int totalCursosPrioritariosSolicitados;
    private final int totalCursosIncluidos;
    private final int totalCreditos;
    private final double puntajePreferencia;
    private final int horasMuertas;
    private final double aptitudExtendida;

    public SolucionHorario(List<Seccion> seccionesElegidas,
                           List<String> cursosOmitidos,
                           List<String> cursosPrioritariosOmitidos,
                           int totalCursosPrioritariosSolicitados) {
        this.seccionesElegidas = new ArrayList<>(seccionesElegidas);
        this.cursosOmitidos = new ArrayList<>(cursosOmitidos);
        this.cursosPrioritariosOmitidos = new ArrayList<>(cursosPrioritariosOmitidos);
        this.totalCursosPrioritariosSolicitados = totalCursosPrioritariosSolicitados;
        this.totalCursosIncluidos = seccionesElegidas.size();
        this.cursosPrioritariosIncluidos = (int) seccionesElegidas.stream()
                .filter(Seccion::isEsPrioritario)
                .count();
        this.totalCreditos = seccionesElegidas.stream().mapToInt(Seccion::getCreditos).sum();
        this.puntajePreferencia = seccionesElegidas.stream().mapToDouble(Seccion::getPesoNormalizado).sum();
        this.horasMuertas = calcularHorasMuertas(seccionesElegidas);
        this.aptitudExtendida = this.puntajePreferencia - (EPSILON_HORAS_MUERTAS * this.horasMuertas);
    }

    private int calcularHorasMuertas(List<Seccion> secciones) {
        Map<Integer, List<BloqueHorario>> porDia = new HashMap<>();
        for (Seccion s : secciones) {
            for (BloqueHorario b : s.getBloques()) {
                porDia.computeIfAbsent(b.getDia(), k -> new ArrayList<>()).add(b);
            }
        }
        int muertos = 0;
        for (List<BloqueHorario> bloquesDia : porDia.values()) {
            bloquesDia.sort(Comparator.comparingInt(BloqueHorario::getInicioHora));
            for (int i = 1; i < bloquesDia.size(); i++) {
                int hueco = bloquesDia.get(i).getInicioHora() - bloquesDia.get(i - 1).getFinHora();
                if (hueco > 0) muertos += hueco;
            }
        }
        return muertos;
    }

    @Override
    public int compareTo(SolucionHorario otra) {
        if (this.cursosPrioritariosIncluidos != otra.cursosPrioritariosIncluidos) {
            return Integer.compare(otra.cursosPrioritariosIncluidos, this.cursosPrioritariosIncluidos);
        }
        if (this.totalCursosIncluidos != otra.totalCursosIncluidos) {
            return Integer.compare(otra.totalCursosIncluidos, this.totalCursosIncluidos);
        }
        return Double.compare(otra.aptitudExtendida, this.aptitudExtendida);
    }

    public List<Seccion> getSeccionesElegidas() { return seccionesElegidas; }
    public List<String> getCursosOmitidos() { return cursosOmitidos; }
    public List<String> getCursosPrioritariosOmitidos() { return cursosPrioritariosOmitidos; }
    public int getCursosPrioritariosIncluidos() { return cursosPrioritariosIncluidos; }
    public int getTotalCursosPrioritariosSolicitados() { return totalCursosPrioritariosSolicitados; }
    public int getTotalCursosIncluidos() { return totalCursosIncluidos; }
    public int getTotalCreditos() { return totalCreditos; }
    public double getPuntajePreferencia() { return puntajePreferencia; }
    public int getHorasMuertas() { return horasMuertas; }
    public int getMinutosMuertos() { return horasMuertas * 60; }
    public double getAptitudExtendida() { return aptitudExtendida; }
}