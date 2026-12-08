package com.grafos.horarios.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public class BloqueHorario {
    public static final int HORA_BASE = 8;   // 08:00 -> índice 0
    public static final int HORA_MAX = 14;   // 22:00 -> índice 14

    private final int dia;        // 1 = Lunes ... 7 = Domingo
    private final int inicioHora; // Índice en [0, 13]
    private final int finHora;    // Índice en [1, 14]

    public BloqueHorario(int dia, int inicioHora, int finHora) {
        if (inicioHora < 0 || finHora > HORA_MAX || inicioHora >= finHora) {
            throw new IllegalArgumentException(
                    "Horario fuera de rango permitido (08:00 a 22:00 -> [0, 14]): [" + inicioHora + ", " + finHora + ")"
            );
        }
        this.dia = dia;
        this.inicioHora = inicioHora;
        this.finHora = finHora;
    }

    /**
     * Comprueba solapamiento en el mismo día usando intervalos semiabiertos [a, b).
     * Ejemplo: [0, 2) (08:00-10:00) y [2, 4) (10:00-12:00) NO se solapan.
     */
    public boolean seSolapaCon(BloqueHorario otro) {
        if (this.dia != otro.dia) {
            return false;
        }
        return this.inicioHora < otro.finHora && otro.inicioHora < this.finHora;
    }

    public int getDia() { return dia; }
    public int getInicioHora() { return inicioHora; }
    public int getFinHora() { return finHora; }

    // Mantiene compatibilidad automática con app.js sin modificar el frontend
    @JsonProperty("inicioMinutos")
    public int getInicioMinutos() {
        return (inicioHora + HORA_BASE) * 60;
    }

    @JsonProperty("finMinutos")
    public int getFinMinutos() {
        return (finHora + HORA_BASE) * 60;
    }
}