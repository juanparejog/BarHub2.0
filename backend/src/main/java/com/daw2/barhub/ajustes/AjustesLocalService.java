package com.daw2.barhub.ajustes;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Lee y guarda los ajustes del local (una sola fila). */
@Service
public class AjustesLocalService {

    private final AjustesLocalRepository repository;

    public AjustesLocalService(AjustesLocalRepository repository) {
        this.repository = repository;
    }

    /** Los guardados o, si el administrador aun no ha guardado ninguno, los del bar de demostracion. */
    @Transactional(readOnly = true)
    public AjustesLocalDto obtener() {
        return AjustesLocalDto.from(repository.findById(AjustesLocal.ID).orElseGet(AjustesLocal::porDefecto));
    }

    /**
     * Valida y guarda. Devuelve los campos que han cambiado (para la auditoria).
     *
     * @throws AjustesNoValidosException con la lista de errores si algo no se puede guardar
     */
    @Transactional
    public List<String> guardar(AjustesLocalDto nuevos) {
        AjustesLocalDto limpios = nuevos.normalizado();
        List<String> errores = limpios.errores();
        if (!errores.isEmpty()) {
            throw new AjustesNoValidosException(errores);
        }
        AjustesLocal ajustes = repository.findById(AjustesLocal.ID).orElseGet(AjustesLocal::porDefecto);
        List<String> cambiados = AjustesLocalDto.cambios(AjustesLocalDto.from(ajustes), limpios);
        limpios.aplicarA(ajustes);
        repository.save(ajustes);
        return cambiados;
    }

    /** Ajustes que no se pueden guardar, con un mensaje por cada problema. */
    public static class AjustesNoValidosException extends RuntimeException {
        private final transient List<String> errores;

        public AjustesNoValidosException(List<String> errores) {
            super(String.join(" ", errores));
            this.errores = List.copyOf(errores);
        }

        public List<String> getErrores() {
            return errores;
        }
    }
}
