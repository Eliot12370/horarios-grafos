package com.grafos.horarios.model;

import java.util.List;

public class Seccion {
    private final int idNodo;
    private final String cursoCodigo;
    private final String cursoNombre;
    private final int creditos;
    private final boolean esPrioritario;
    private final String codigoSeccion;
    private final String profesor;
    private final int prioridadOrden; // r(v): 1 = máxima preferencia
    private final double pesoNormalizado;
    private final List<BloqueHorario> bloques;

    public Seccion(int idNodo, String cursoCodigo, String cursoNombre, int creditos,
                   boolean esPrioritario, String codigoSeccion, String profesor,
                   int prioridadOrden, int totalSeccionesCurso, List<BloqueHorario> bloques) {
        this.idNodo = idNodo;
        this.cursoCodigo = cursoCodigo;
        this.cursoNombre = cursoNombre;
        this.creditos = creditos;
        this.esPrioritario = esPrioritario;
        this.codigoSeccion = codigoSeccion;
        this.profesor = profesor;
        this.prioridadOrden = prioridadOrden;
        double baseNormalizada = (double) (totalSeccionesCurso - prioridadOrden + 1) / totalSeccionesCurso;
        double alpha = esPrioritario ? 2.0 : 1.0;
        this.pesoNormalizado = baseNormalizada * alpha;
        this.bloques = bloques;
    }

    public boolean esCompatibleCon(Seccion otra) {
        if (this.cursoCodigo.equals(otra.cursoCodigo)) {
            return false;
        }
        for (BloqueHorario b1 : this.bloques) {
            for (BloqueHorario b2 : otra.bloques) {
                if (b1.seSolapaCon(b2)) {
                    return false;
                }
            }
        }
        return true;
    }

    public int getIdNodo() { return idNodo; }
    public String getCursoCodigo() { return cursoCodigo; }
    public String getCursoNombre() { return cursoNombre; }
    public int getCreditos() { return creditos; }
    public boolean isEsPrioritario() { return esPrioritario; }
    public String getCodigoSeccion() { return codigoSeccion; }
    public String getProfesor() { return profesor; }
    public int getPrioridadOrden() { return prioridadOrden; }
    public double getPesoNormalizado() { return pesoNormalizado; }
    public List<BloqueHorario> getBloques() { return bloques; }
}