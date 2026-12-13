package com.daw2.barhub.controller;

import com.daw2.barhub.imagenes.ImagenesSubidas;
import com.daw2.barhub.model.dto.ErrorDto;
import com.daw2.barhub.model.dto.ProductoDto;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.service.IngredienteService;
import com.daw2.barhub.service.StockService;
import com.daw2.barhub.service.impl.ProductoServiceImpl;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/productos")
public class ProductoController {

    @Autowired
    private ProductoServiceImpl productoService;

    @Autowired
    private StockService stockService;

    @Autowired
    private IngredienteService ingredienteService;

    @Value("${app.upload.productos:../frontend/src/assets/images/productos/}")
    private String uploadDir;

    @GetMapping("/")
    public List<ProductoDto> index() {
        return ProductoDto.from(productoService.findAll(), stockService.activo(), stockService.ingredientesActivos());
    }

    /** Ids de lo agotado ahora, para que la carta abierta lo vaya marcando sin recargarla entera. */
    @GetMapping("/agotados")
    public List<Long> agotados() {
        return stockService.sinExistencias();
    }

    /**
     * Nombres (en espanol) de los ingredientes agotados, para que la carta abierta marque «Sin cebolla
     * (agotada)» sin recargarla entera. Vacia si el local no lleva los ingredientes.
     */
    @GetMapping("/ingredientes-agotados")
    public List<String> ingredientesAgotados() {
        return ingredienteService.agotados();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping(value = "/", consumes = { MediaType.MULTIPART_FORM_DATA_VALUE })
    public ResponseEntity<?> create(
            @RequestPart("producto") @Valid ProductoDto productoDto,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        Path subido = null;
        try {
            subido = aplicarImagen(productoDto, file);

            Producto producto = productoDto.to();
            productoService.save(producto);
            return ResponseEntity.status(HttpStatus.OK).body(ProductoDto.from(producto));
        } catch (IllegalArgumentException e) {
            ImagenesSubidas.borrarFichero(subido);
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (Exception e) {
            log.error("Error al crear producto: ", e);
            ImagenesSubidas.borrarFichero(subido);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ErrorDto.from("Producto no guardado"));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> show(@PathVariable Long id) {
        Producto producto = null;
        try {
            producto = productoService.findById(id);
        } catch (Exception e) {
            log.warn("Producto {} no encontrado", id);
        }
        if (producto == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ErrorDto.from("Producto no encontrado"));
        }
        return ResponseEntity.ok(ProductoDto.from(producto, stockService.activo(), stockService.ingredientesActivos()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping(value = "/{id}", consumes = { MediaType.MULTIPART_FORM_DATA_VALUE })
    public ResponseEntity<?> update(
            @PathVariable Long id,
            @RequestPart("producto") @Valid ProductoDto productoDto,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        Path subido = null;
        try {
            Producto anterior = productoService.findById(id);
            String imagenAnterior = anterior != null ? anterior.getImagen() : null;

            subido = aplicarImagen(productoDto, file);
            if (subido == null && (productoDto.getImagen() == null || productoDto.getImagen().isBlank())) {
                productoDto.setImagen(imagenAnterior); // sin imagen nueva se conserva la actual
            }

            Producto producto = productoDto.to();
            producto.setId(id);
            Producto actualizado = productoService.update(id, producto);

            // La imagen anterior ya no se usa: se borra para no dejar ficheros huerfanos
            if (imagenAnterior != null && !imagenAnterior.equals(actualizado.getImagen())) {
                borrarImagenGuardada(imagenAnterior);
            }
            return ResponseEntity.status(HttpStatus.OK).body(ProductoDto.from(actualizado));
        } catch (IllegalArgumentException e) {
            ImagenesSubidas.borrarFichero(subido);
            return ResponseEntity.badRequest().body(ErrorDto.from(e.getMessage()));
        } catch (Exception e) {
            log.error("Error al actualizar producto: ", e);
            ImagenesSubidas.borrarFichero(subido);
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ErrorDto.from("Producto no encontrado"));
        }
    }

    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        try {
            Producto producto = productoService.findById(id);
            if (producto != null) {
                borrarImagenGuardada(producto.getImagen());
            }
        } catch (Exception e) {
            log.error("No se pudo eliminar la imagen del producto con ID {}", id, e);
        }

        productoService.delete(id);

        return ResponseEntity.noContent().build();
    }

    // ---------- imagenes ----------

    /** Borra una imagen guardada por su nombre (ver ImagenesSubidas). */
    private void borrarImagenGuardada(String nombre) {
        ImagenesSubidas.borrar(carpeta(), nombre);
    }

    private Path carpeta() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    /**
     * Guarda la imagen subida (devolviendo su ruta) o, si no hay fichero, valida el nombre
     * de imagen que llega en el JSON (devolviendo null).
     */
    private Path aplicarImagen(ProductoDto dto, MultipartFile file) throws IOException {
        if (file != null && !file.isEmpty()) {
            String nombre = ImagenesSubidas.guardar(file, carpeta(), ImagenesSubidas.limpiar(dto.getNombre(), "producto"));
            dto.setImagen(nombre);
            return carpeta().resolve(nombre);
        }
        if (dto.getImagen() != null && !dto.getImagen().isBlank()
                && !ImagenesSubidas.NOMBRE_VALIDO.matcher(dto.getImagen()).matches()) {
            throw new IllegalArgumentException("Nombre de imagen no valido");
        }
        return null;
    }
}
