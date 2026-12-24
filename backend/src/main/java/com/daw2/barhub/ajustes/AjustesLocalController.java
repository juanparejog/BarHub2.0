package com.daw2.barhub.ajustes;

import com.daw2.barhub.auditoria.AccionAuditoria;
import com.daw2.barhub.auditoria.Auditar;
import com.daw2.barhub.auditoria.Auditoria;
import com.daw2.barhub.auth.reautenticacion.RequiereReautenticacion;
import com.daw2.barhub.imagenes.ImagenesSubidas;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Ajustes del local: los lee cualquiera (portada, carta, contacto y aviso legal) y solo el
 * administrador los cambia (ver SecurityConfig).
 */
@Slf4j
@RestController
@RequestMapping("/ajustes")
public class AjustesLocalController {

    private static final String MENSAJE = "message";

    private final AjustesLocalService service;

    @Value("${app.upload.local:../frontend/src/assets/images/local/}")
    private String uploadDir;

    public AjustesLocalController(AjustesLocalService service) {
        this.service = service;
    }

    @GetMapping
    public AjustesLocalDto obtener() {
        return service.obtener();
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping
    @Auditar(AccionAuditoria.AJUSTES_CAMBIADOS)
    public ResponseEntity<?> guardar(@RequestBody AjustesLocalDto ajustes) {
        try {
            List<String> cambiados = service.guardar(ajustes);
            Auditoria.detalle(cambiados.isEmpty() ? "Sin cambios" : "Cambiados: " + String.join(", ", cambiados));
            return ResponseEntity.ok(service.obtener());
        } catch (AjustesLocalService.AjustesNoValidosException e) {
            return ResponseEntity.badRequest().body(Map.of(MENSAJE, e.getMessage(), "errores", e.getErrores()));
        }
    }

    /** Como entra el personal. Aparte de los demas ajustes, que son publicos: esto no tiene que saberlo cualquiera. */
    public record AccesoPersonal(@NotNull Boolean dosPasosObligatoria) {
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/acceso")
    public AccesoPersonal acceso() {
        return new AccesoPersonal(service.dosPasosObligatoria());
    }

    /** Exige o deja de exigir la verificacion en dos pasos al personal. A quien ya la tiene se le sigue pidiendo. */
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/acceso")
    @RequiereReautenticacion
    @Auditar(AccionAuditoria.AJUSTES_CAMBIADOS)
    public AccesoPersonal cambiarAcceso(@Valid @RequestBody AccesoPersonal acceso) {
        boolean cambiado = service.cambiarDosPasosObligatoria(acceso.dosPasosObligatoria());
        String estado = Boolean.TRUE.equals(acceso.dosPasosObligatoria()) ? "obligatoria" : "opcional";
        Auditoria.detalle(cambiado ? "Verificación en dos pasos del personal: " + estado : "Sin cambios");
        return acceso();
    }

    /**
     * Sube la imagen de un hueco (logo, carrusel1, carrusel2, carrusel3 o interior) y borra la que
     * hubiera. Solo jpg, png o webp de hasta 5 MB, comprobando la firma del fichero.
     */
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping(value = "/imagenes/{hueco}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Auditar(AccionAuditoria.AJUSTES_CAMBIADOS)
    public ResponseEntity<?> subirImagen(@PathVariable String hueco, @RequestPart("file") MultipartFile file) {
        Optional<HuecoImagen> destino = HuecoImagen.de(hueco);
        if (destino.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(MENSAJE, "No existe ese hueco de imagen."));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(MENSAJE, "Falta la imagen."));
        }
        String nombre = null;
        try {
            nombre = ImagenesSubidas.guardar(file, carpeta(), destino.get().ruta());
            String anterior = service.cambiarImagen(destino.get(), nombre);
            ImagenesSubidas.borrar(carpeta(), anterior);
            Auditoria.detalle("Imagen: " + destino.get().ruta());
            return ResponseEntity.ok(service.obtener());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(MENSAJE, e.getMessage()));
        } catch (IOException | RuntimeException e) {
            // Si algo falla despues de guardar el fichero, no se queda huerfano
            ImagenesSubidas.borrar(carpeta(), nombre);
            log.error("No se pudo guardar la imagen {} del local", hueco, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(MENSAJE, "No se pudo guardar la imagen."));
        }
    }

    /** Quita la imagen de un hueco: la web vuelve a la del bar de demostracion. */
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/imagenes/{hueco}")
    @Auditar(AccionAuditoria.AJUSTES_CAMBIADOS)
    public ResponseEntity<?> quitarImagen(@PathVariable String hueco) {
        Optional<HuecoImagen> destino = HuecoImagen.de(hueco);
        if (destino.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(MENSAJE, "No existe ese hueco de imagen."));
        }
        String anterior = service.cambiarImagen(destino.get(), null);
        ImagenesSubidas.borrar(carpeta(), anterior);
        Auditoria.detalle("Imagen quitada: " + destino.get().ruta());
        return ResponseEntity.ok(service.obtener());
    }

    private Path carpeta() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }
}
