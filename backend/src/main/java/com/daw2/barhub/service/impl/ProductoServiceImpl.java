package com.daw2.barhub.service.impl;

import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.service.ProductoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductoServiceImpl implements ProductoService {

    @Autowired
    private ProductoRepository productoRepository;


    @Override
    public Producto save(Producto entity) {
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
    public Producto update(long id, Producto entity) {
        Producto productoExistente = productoRepository.findById(id);

        if (productoExistente != null) {
            productoExistente.setNombre(entity.getNombre());
            productoExistente.setDescripcion(entity.getDescripcion());
            productoExistente.setNombrePt(entity.getNombrePt());
            productoExistente.setNombreEn(entity.getNombreEn());
            productoExistente.setDescripcionPt(entity.getDescripcionPt());
            productoExistente.setDescripcionEn(entity.getDescripcionEn());
            productoExistente.setPrecio(entity.getPrecio());
            productoExistente.setImagen(entity.getImagen());
            productoExistente.setTipoProducto(entity.getTipoProducto());
            productoExistente.indicarAlergenos(entity.alergenosIndicados());
            productoExistente.indicarIngredientes(entity.getIngredientes());
            return productoRepository.save(productoExistente);
        } else {
            return null;
        }
    }
}