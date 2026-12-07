package com.example.proyecto.app.repository;

import com.example.proyecto.app.entity.Ubicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UbicacionRepository extends JpaRepository<Ubicacion, Integer>,
        JpaSpecificationExecutor<Ubicacion> {

    Optional<Ubicacion> findByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCase(String codigo);

    Optional<Ubicacion> findFirstByTipoAndEsDefectoTrueAndActivaTrue(Ubicacion.TipoUbicacion tipo);

    List<Ubicacion> findByTipoAndActivaTrueOrderByCodigoAsc(Ubicacion.TipoUbicacion tipo);

    List<Ubicacion> findByActivaTrueOrderByCodigoAsc();

    long countByTipoAndEsDefectoTrue(Ubicacion.TipoUbicacion tipo);

    long countByTipoAndEsDefectoTrueAndIdNot(Ubicacion.TipoUbicacion tipo, Integer id);

    List<Ubicacion> findByTipoAndEsDefectoTrue(Ubicacion.TipoUbicacion tipo);
}
