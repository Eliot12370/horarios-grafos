package com.grafos.horarios.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;

@Entity
@Table(name = "bloques_horario")
public class BloqueEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int dia;
    private int inicioHora; // 0 = 08:00 ... 14 = 22:00
    private int finHora;    // 0 = 08:00 ... 14 = 22:00

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seccion_id")
    @JsonIgnore
    private SeccionEntity seccion;

    public BloqueEntity() {}

    public BloqueEntity(int dia, int inicioHora, int finHora, SeccionEntity seccion) {
        this.dia = dia;
        this.inicioHora = inicioHora;
        this.finHora = finHora;
        this.seccion = seccion;
    }

    public Long getId() { return id; }
    public int getDia() { return dia; }
    public void setDia(int dia) { this.dia = dia; }

    public int getInicioHora() { return inicioHora; }
    public void setInicioHora(int inicioHora) { this.inicioHora = inicioHora; }

    public int getFinHora() { return finHora; }
    public void setFinHora(int finHora) { this.finHora = finHora; }

    public SeccionEntity getSeccion() { return seccion; }
    public void setSeccion(SeccionEntity seccion) { this.seccion = seccion; }

    // Serialización compatible con app.js
    @JsonProperty("inicioMinutos")
    public int getInicioMinutos() { return (inicioHora + 8) * 60; }

    @JsonProperty("finMinutos")
    public int getFinMinutos() { return (finHora + 8) * 60; }
}