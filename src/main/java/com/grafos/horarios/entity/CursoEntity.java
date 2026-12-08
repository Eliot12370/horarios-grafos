package com.grafos.horarios.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cursos")
public class CursoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ciclo;

    @Column(unique = true, nullable = false)
    private String codigo;

    private String nombre;
    private int creditos;

    @OneToMany(mappedBy = "curso", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<SeccionEntity> secciones = new ArrayList<>();

    public CursoEntity() {}

    public CursoEntity(String ciclo, String codigo, String nombre, int creditos) {
        this.ciclo = (ciclo == null || ciclo.isBlank()) ? "General" : ciclo;
        this.codigo = codigo;
        this.nombre = nombre;
        this.creditos = creditos;
    }

    // Constructor de compatibilidad por si DataSeeder inserta cursos sin especificar ciclo
    public CursoEntity(String codigo, String nombre, int creditos) {
        this("Ciclo V", codigo, nombre, creditos);
    }

    public Long getId() { return id; }

    public String getCiclo() { return ciclo; }
    public void setCiclo(String ciclo) { this.ciclo = ciclo; }

    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public int getCreditos() { return creditos; }
    public void setCreditos(int creditos) { this.creditos = creditos; }

    public List<SeccionEntity> getSecciones() { return secciones; }
    public void setSecciones(List<SeccionEntity> secciones) { this.secciones = secciones; }
}