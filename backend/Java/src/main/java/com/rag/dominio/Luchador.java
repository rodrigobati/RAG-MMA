package com.rag.dominio;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "fighters")
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonAutoDetect(
        fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE,
        setterVisibility = JsonAutoDetect.Visibility.NONE)
public class Luchador {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "doc_id", nullable = false, unique = true)
    private String idDocumento;

    @Column(name = "name", nullable = false)
    private String nombre;

     @Column(name = "nickname")
    private String apodo;

    @Column(name = "birth_date")
    private LocalDate fechaNacimiento;

    @Column(name = "nationality")
    private String nacionalidad;

    @Column(name = "weight_class")
    private String categoriaPeso;

    @Column(name = "stance")
    private String guardia;

    @Column(name = "height")
    private Integer altura;

    @Column(name = "reach")
    private Integer alcance;

    @Column(name = "total_wins")
    private Integer victoriasTotales;

    @Column(name = "total_losses")
    private Integer derrotasTotales;

    @Column(name = "total_draws")
    private Integer empatesTotales;

    @Column(name = "ko_wins")
    private Integer victoriasKo;

    @Column(name = "submission_wins")
    private Integer victoriasSumision;

    @Column(name = "decision_wins")
    private Integer victoriasDecision;

    @Column(name = "fight_style")
    private String estiloPelea;

    @Column(name = "ufc_debut")
    private LocalDate debutUfc;

    @Column(name = "title_holder")
    private Boolean poseeTitulo;

    @Column(name = "rank_position")
    private Integer posicionRanking;

    @Column(name = "notes", length = 2000)
    private String notas;

    public Long id() {
        return id;
    }

    public String idDocumento() {
        return idDocumento;
    }

    public String nombre() {
        return nombre;
    }

    public String apodo() {
        return apodo;
    }

    public LocalDate fechaNacimiento() {
        return fechaNacimiento;
    }

    public String nacionalidad() {
        return nacionalidad;
    }

    public CategoriaPeso categoriaPeso() {
        return categoriaPeso == null || categoriaPeso.isBlank()
                ? null
                : new CategoriaPeso(categoriaPeso);
    }

    public String nombreCategoriaPeso() {
        return categoriaPeso;
    }

    public Guardia guardia() {
        return guardia == null || guardia.isBlank()
                ? null
                : new Guardia(guardia);
    }

    public String nombreGuardia() {
        return guardia;
    }

    public void actualizarGuardia(Guardia nuevaGuardia) {
        guardia = nuevaGuardia == null ? null : nuevaGuardia.nombre();
    }

    public Integer altura() {
        return altura;
    }

    public Integer alcance() {
        return alcance;
    }

    public Integer victoriasTotales() {
        return victoriasTotales;
    }

    public Integer derrotasTotales() {
        return derrotasTotales;
    }

    public Integer empatesTotales() {
        return empatesTotales;
    }

    public Integer victoriasKo() {
        return victoriasKo;
    }

    public Integer victoriasSumision() {
        return victoriasSumision;
    }

    public Integer victoriasDecision() {
        return victoriasDecision;
    }

    public Set<EstiloPelea> estilosPelea() {
        if (estiloPelea == null || estiloPelea.isBlank()) {
            return Set.of();
        }

        LinkedHashSet<EstiloPelea> estilos = new LinkedHashSet<>();
        for (String nombre : estiloPelea.split("/")) {
            if (!nombre.isBlank()) {
                estilos.add(new EstiloPelea(nombre));
            }
        }
        return Collections.unmodifiableSet(estilos);
    }

    public String descripcionEstilosPelea() {
        return estiloPelea;
    }

    public void actualizarCategoriaPeso(CategoriaPeso categoria) {
        categoriaPeso = categoria == null ? null : categoria.nombre();
    }

    public void actualizarEstilosPelea(Set<EstiloPelea> estilos) {
        if (estilos == null || estilos.isEmpty()) {
            estiloPelea = null;
            return;
        }

        estiloPelea = estilos.stream()
                .map(EstiloPelea::nombre)
                .reduce((primero, siguiente) -> primero + "/" + siguiente)
                .orElse(null);
    }

    public LocalDate debutUfc() {
        return debutUfc;
    }

    public Boolean poseeTitulo() {
        return poseeTitulo;
    }

    public Integer posicionRanking() {
        return posicionRanking;
    }

    public String notas() {
        return notas;
    }

    public RecordCombates recordCombates() {
        return RecordCombates.normalizado(
                victoriasTotales,
                derrotasTotales,
                empatesTotales,
                victoriasKo,
                victoriasSumision,
                victoriasDecision);
    }

    public void actualizarRecord(RecordCombates record) {
        if (record == null) {
            victoriasTotales = null;
            derrotasTotales = null;
            empatesTotales = null;
            victoriasKo = null;
            victoriasSumision = null;
            victoriasDecision = null;
            return;
        }

        victoriasTotales = record.victorias();
        derrotasTotales = record.derrotas();
        empatesTotales = record.empates();
        victoriasKo = record.victoriasPorKo();
        victoriasSumision = record.victoriasPorSumision();
        victoriasDecision = record.victoriasPorDecision();
    }

    public void confirmarNombre(String nombreConfirmado) {
        if (nombreConfirmado != null && !nombreConfirmado.isBlank()) {
            nombre = nombreConfirmado.trim();
        }
    }

    public void completarMetadatosCon(Luchador datosNuevos) {
        if (datosNuevos == null) {
            return;
        }

        nombre = conservarTextoOCompletar(nombre, datosNuevos.nombre);
        apodo = conservarTextoOCompletar(apodo, datosNuevos.apodo);
        fechaNacimiento = conservarOCompletar(fechaNacimiento, datosNuevos.fechaNacimiento);
        nacionalidad = conservarTextoOCompletar(nacionalidad, datosNuevos.nacionalidad);
        categoriaPeso = conservarTextoOCompletar(categoriaPeso, datosNuevos.categoriaPeso);
        guardia = conservarTextoOCompletar(guardia, datosNuevos.guardia);
        altura = conservarOCompletar(altura, datosNuevos.altura);
        alcance = conservarOCompletar(alcance, datosNuevos.alcance);
        victoriasTotales = conservarOCompletar(victoriasTotales, datosNuevos.victoriasTotales);
        derrotasTotales = conservarOCompletar(derrotasTotales, datosNuevos.derrotasTotales);
        empatesTotales = conservarOCompletar(empatesTotales, datosNuevos.empatesTotales);
        victoriasKo = conservarOCompletar(victoriasKo, datosNuevos.victoriasKo);
        victoriasSumision = conservarOCompletar(victoriasSumision, datosNuevos.victoriasSumision);
        victoriasDecision = conservarOCompletar(victoriasDecision, datosNuevos.victoriasDecision);
        estiloPelea = conservarTextoOCompletar(estiloPelea, datosNuevos.estiloPelea);
        debutUfc = conservarOCompletar(debutUfc, datosNuevos.debutUfc);
        poseeTitulo = conservarOCompletar(poseeTitulo, datosNuevos.poseeTitulo);
        posicionRanking = conservarOCompletar(posicionRanking, datosNuevos.posicionRanking);
        notas = conservarTextoOCompletar(notas, datosNuevos.notas);
    }

    private String conservarTextoOCompletar(String actual, String nuevo) {
        return actual == null || actual.isBlank() ? nuevo : actual;
    }

    private <T> T conservarOCompletar(T actual, T nuevo) {
        return actual == null ? nuevo : actual;
    }
}
