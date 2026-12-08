package com.grafos.horarios.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "secciones")
public class SeccionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String codigoSeccion;
    private String profesor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "curso_id")
    @JsonIgnore
    private CursoEntity curso;

    @OneToMany(mappedBy = "seccion", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<BloqueEntity> bloques = new ArrayList<>();

    public SeccionEntity() {}

    public SeccionEntity(String codigoSeccion, String profesor, CursoEntity curso) {
        this.codigoSeccion = codigoSeccion;
        this.profesor = profesor;
        this.curso = curso;
    }

    public Long getId() { return id; }
    public String getCodigoSeccion() { return codigoSeccion; }
    public void setCodigoSeccion(String codigoSeccion) { this.codigoSeccion = codigoSeccion; }
    public String getProfesor() { return profesor; }
    public void setProfesor(String profesor) { this.profesor = profesor; }
    public CursoEntity getCurso() { return curso; }
    public void setCurso(CursoEntity curso) { this.curso = curso; }
    public List<BloqueEntity> getBloques() { return bloques; }
    public void setBloques(List<BloqueEntity> bloques) { this.bloques = bloques; }
}