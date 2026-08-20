package com.rag.repositorio;

import com.rag.dominio.Luchador;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RepositorioLuchadores extends JpaRepository<Luchador, Long> {

    @Query("SELECT l FROM Luchador l WHERE l.idDocumento = :idDocumento")
    Optional<Luchador> buscarPorIdDocumento(@Param("idDocumento") String idDocumento);

    @Query("SELECT l FROM Luchador l WHERE l.nacionalidad = :nacionalidad")
    List<Luchador> buscarPorNacionalidad(@Param("nacionalidad") String nacionalidad);

    @Query("SELECT l FROM Luchador l WHERE LOWER(l.nacionalidad) LIKE LOWER(CONCAT('%', :nacionalidad, '%'))")
    List<Luchador> buscarPorNacionalidadParcial(@Param("nacionalidad") String nacionalidad);

    @Query("SELECT l FROM Luchador l WHERE l.categoriaPeso = :categoriaPeso")
    List<Luchador> buscarPorCategoriaPeso(@Param("categoriaPeso") String categoriaPeso);

    @Query("SELECT l FROM Luchador l WHERE LOWER(l.categoriaPeso) IN :alias")
    List<Luchador> buscarPorAliasCategoriaPeso(@Param("alias") Collection<String> alias);

    @Query("SELECT l FROM Luchador l WHERE l.estiloPelea = :estiloPelea")
    List<Luchador> buscarPorEstiloPelea(@Param("estiloPelea") String estiloPelea);

    @Query("SELECT l FROM Luchador l WHERE LOWER(l.estiloPelea) LIKE LOWER(CONCAT('%', :estiloPelea, '%'))")
    List<Luchador> buscarPorEstiloPeleaParcial(@Param("estiloPelea") String estiloPelea);

    @Query("SELECT l FROM Luchador l WHERE l.poseeTitulo = true")
    List<Luchador> buscarConTitulo();

    @Query("SELECT l FROM Luchador l WHERE l.poseeTitulo = false")
    List<Luchador> buscarSinTitulo();

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales = :victorias")
    List<Luchador> buscarPorVictoriasTotales(@Param("victorias") Integer victorias);

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales > :victorias")
    List<Luchador> buscarPorVictoriasMayoresA(@Param("victorias") Integer victorias);

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales >= :victorias")
    List<Luchador> buscarPorVictoriasMayoresOIgualesA(@Param("victorias") Integer victorias);

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales < :victorias")
    List<Luchador> buscarPorVictoriasMenoresA(@Param("victorias") Integer victorias);

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales <= :victorias")
    List<Luchador> buscarPorVictoriasMenoresOIgualesA(@Param("victorias") Integer victorias);

    @Query("SELECT l FROM Luchador l WHERE l.derrotasTotales = :derrotas")
    List<Luchador> buscarPorDerrotasTotales(@Param("derrotas") Integer derrotas);

    @Query("SELECT l FROM Luchador l WHERE l.derrotasTotales > :derrotas")
    List<Luchador> buscarPorDerrotasMayoresA(@Param("derrotas") Integer derrotas);

    @Query("SELECT l FROM Luchador l WHERE l.derrotasTotales >= :derrotas")
    List<Luchador> buscarPorDerrotasMayoresOIgualesA(@Param("derrotas") Integer derrotas);

    @Query("SELECT l FROM Luchador l WHERE l.derrotasTotales < :derrotas")
    List<Luchador> buscarPorDerrotasMenoresA(@Param("derrotas") Integer derrotas);

    @Query("SELECT l FROM Luchador l WHERE l.derrotasTotales <= :derrotas")
    List<Luchador> buscarPorDerrotasMenoresOIgualesA(@Param("derrotas") Integer derrotas);

    @Query("SELECT l FROM Luchador l WHERE l.fechaNacimiento > :fecha")
    List<Luchador> buscarNacidosDespuesDe(@Param("fecha") LocalDate fecha);

    @Query("SELECT l FROM Luchador l WHERE l.fechaNacimiento < :fecha")
    List<Luchador> buscarNacidosAntesDe(@Param("fecha") LocalDate fecha);

    @Query("SELECT l FROM Luchador l WHERE l.fechaNacimiento BETWEEN :fechaInicio AND :fechaFin")
    List<Luchador> buscarNacidosEntre(
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin);

    @Query("SELECT l FROM Luchador l WHERE l.victoriasTotales + l.derrotasTotales + l.empatesTotales > :totalPeleas")
    List<Luchador> buscarPorTotalPeleasMayorA(@Param("totalPeleas") Integer totalPeleas);

    @Query("SELECT l FROM Luchador l WHERE l.posicionRanking IS NOT NULL AND l.posicionRanking <= :posicion")
    List<Luchador> buscarPorPosicionRankingHasta(@Param("posicion") Integer posicion);

    @Query("SELECT l FROM Luchador l WHERE l.altura >= :alturaMinima AND l.altura <= :alturaMaxima")
    List<Luchador> buscarPorAlturaEntre(
            @Param("alturaMinima") Integer alturaMinima,
            @Param("alturaMaxima") Integer alturaMaxima);

    @Query("SELECT l FROM Luchador l WHERE LOWER(l.nombre) LIKE LOWER(CONCAT('%', :nombre, '%'))")
    List<Luchador> buscarPorNombreParcial(@Param("nombre") String nombre);

    @Query("SELECT l FROM Luchador l WHERE l.debutUfc BETWEEN :fechaInicio AND :fechaFin")
    List<Luchador> buscarPorDebutUfcEntre(
            @Param("fechaInicio") LocalDate fechaInicio,
            @Param("fechaFin") LocalDate fechaFin);

    default List<Luchador> buscarTodos() {
        return findAll();
    }

    default Luchador guardar(Luchador luchador) {
        return save(luchador);
    }
}