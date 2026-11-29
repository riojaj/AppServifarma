package com.example.proyecto.app.service.impl;

import com.example.proyecto.app.dto.request.FabricanteRequest;
import com.example.proyecto.app.dto.response.FabricanteResponse;
import com.example.proyecto.app.entity.AuditoriaEvento;
import com.example.proyecto.app.entity.Fabricante;
import com.example.proyecto.app.exception.BusinessException;
import com.example.proyecto.app.exception.DuplicadoException;
import com.example.proyecto.app.exception.ResourceNotFoundException;
import com.example.proyecto.app.mapper.FabricanteMapper;
import com.example.proyecto.app.repository.FabricanteRepository;
import com.example.proyecto.app.repository.ProductoRepository;
import com.example.proyecto.app.service.AuditoriaRegistroService;
import com.example.proyecto.app.service.FabricanteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FabricanteServiceImpl implements FabricanteService {

    private final FabricanteRepository fabricanteRepository;
    private final ProductoRepository productoRepository; // Inyectar
    private final FabricanteMapper fabricanteMapper;
    private final AuditoriaRegistroService auditoriaRegistroService;

    @Override
    @Transactional
    public FabricanteResponse crearFabricante(FabricanteRequest request) {
        if (fabricanteRepository.existsByNombreIgnoreCase(request.getNombre())) {
            throw new DuplicadoException("Ya existe un fabricante con el nombre: " + request.getNombre());
        }

        Fabricante fabricante = fabricanteMapper.toEntity(request);
        Fabricante saved = fabricanteRepository.save(fabricante);
        log.info("Fabricante creado: {} (ID: {})", saved.getNombre(), saved.getId());

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.FABRICANTE_CREADO, "FABRICANTES",
                "Fabricante creado: " + saved.getNombre(),
                null,
                "nombre=" + saved.getNombre(),
                "FABRICANTE:" + saved.getId());

        return fabricanteMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public FabricanteResponse actualizarFabricante(Integer id, FabricanteRequest request) {
        Fabricante fabricante = fabricanteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fabricante con ID " + id + " no encontrado."));

        if (!fabricante.getNombre().equalsIgnoreCase(request.getNombre()) &&
                fabricanteRepository.existsByNombreIgnoreCase(request.getNombre())) {
            throw new DuplicadoException("Ya existe otro fabricante con el nombre: " + request.getNombre());
        }

        String nombreAnterior = fabricante.getNombre();
        fabricante.setNombre(request.getNombre());
        fabricante.setContacto(request.getContacto());
        fabricante.setTelefono(request.getTelefono());
        fabricante.setEmail(request.getEmail());

        Fabricante updated = fabricanteRepository.save(fabricante);
        log.info("Fabricante actualizado: {} (ID: {})", updated.getNombre(), updated.getId());

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.FABRICANTE_ACTUALIZADO, "FABRICANTES",
                "Fabricante actualizado: " + updated.getNombre(),
                "nombre=" + nombreAnterior,
                "nombre=" + updated.getNombre(),
                "FABRICANTE:" + updated.getId());

        return fabricanteMapper.toResponse(updated);
    }

    @Override
    public FabricanteResponse obtenerFabricantePorId(Integer id) {
        Fabricante fabricante = fabricanteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fabricante con ID " + id + " no encontrado."));
        return fabricanteMapper.toResponse(fabricante);
    }

    @Override
    public List<FabricanteResponse> listarTodos() {
        return fabricanteRepository.findAllByOrderByNombreAsc().stream()
                .map(fabricanteMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<FabricanteResponse> buscarPorNombre(String nombre) {
        return fabricanteRepository.findByNombreContainingIgnoreCase(nombre).stream()
                .map(fabricanteMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void eliminarFabricante(Integer id) {
        Fabricante fabricante = fabricanteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fabricante con ID " + id + " no encontrado."));

        // Verificar si tiene productos asociados
        long count = productoRepository.countByFabricanteId(id);
        if (count > 0) {
            throw new BusinessException("No se puede eliminar el fabricante porque tiene " + count + " productos asociados.");
        }

        String nombreFabricante = fabricante.getNombre();
        fabricanteRepository.deleteById(id);
        log.info("Fabricante eliminado: {} (ID: {})", nombreFabricante, id);

        auditoriaRegistroService.registrar(
                AuditoriaEvento.Accion.FABRICANTE_ELIMINADO, "FABRICANTES",
                "Fabricante eliminado: " + nombreFabricante,
                "nombre=" + nombreFabricante,
                null,
                "FABRICANTE:" + id);
    }

    @Override
    public boolean existePorNombre(String nombre) {
        return fabricanteRepository.existsByNombreIgnoreCase(nombre);
    }
}