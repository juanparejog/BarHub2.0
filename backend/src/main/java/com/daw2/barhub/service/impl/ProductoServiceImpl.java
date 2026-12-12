package com.daw2.barhub.service.impl;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.service.IngredienteService;
import com.daw2.barhub.service.ProductoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class ProductoServiceImpl implements ProductoService {

    @Autowired
    private ProductoRepository productoRepository;

    @Autowired
    private IngredienteService ingredienteService;

    /** Sus ingredientes se buscan en el catalogo por su nombre (los nuevos se anaden). */
    @Override
    @Transactional
    public Producto save(Producto entity) {
        entity.indicarIngredientes(ingredienteService.enCatalogo(entity.getIngredientes()));
        return productoRepository.save(entity);
    }

    @Override
    public List<Producto> findAll() {
        return productoRepository.findAll();
    }

    @Override
    public Producto findById(long id) {
        return productoRepository.findById(id);
    }

    @Override
    public void delete(long id) {
        Producto producto = productoRepository.findById(id);
        if (producto != null) {
            productoRepository.delete(producto);
        }
    }

    @Override
    @Transactional
    public Producto update(long id, Producto entity) {
        Producto productoExistente = productoRepository.findById(id);

        if (productoExistente != null) {
            productoExistente.setNombre(entity.getNombre());
            productoExistente.setDescripcion(entity.getDescripcion());
            productoExistente.setNombrePt(entity.getNombrePt());
            productoExistente.setNombreEn(entity.getNombreEn());
            productoExistente.setDescripcionPt(entity.getDescripcionPt());
            productoExistente.setDescripcionEn(entity.getDescripcionEn());
            if (!Objects.equals(productoExistente.getPrecio(), entity.getPrecio())) {
                // Un cambio de precio queda en la auditoria, con el de antes y el nuevo
                Auditoria.accion(AccionAuditoria.PRODUCTO_PRECIO_CAMBIADO);
                Auditoria.objetivo("Producto #" + id);
                Auditoria.detalle(productoExistente.getNombre() + ": " + euros(productoExistente.getPrecio())
                        + " a " + euros(entity.getPrecio()));
            }
            productoExistente.setPrecio(entity.getPrecio());
            productoExistente.setImagen(entity.getImagen());
            productoExistente.setTipoProducto(entity.getTipoProducto());
            productoExistente.indicarAlergenos(entity.alergenosIndicados());
            productoExistente.indicarIngredientes(ingredienteService.enCatalogo(entity.getIngredientes()));
            return productoRepository.save(productoExistente);
        } else {
            return null;
        }
    }

    private static String euros(Double precio) {
        return precio == null ? "sin precio" : String.format(Locale.forLanguageTag("es-ES"), "%.2f €", precio);
    }
}
