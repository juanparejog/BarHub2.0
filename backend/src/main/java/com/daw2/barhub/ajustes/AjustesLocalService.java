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
        return AjustesLocalDto.from(repository.findById(AjustesLocal.FILA_UNICA).orElseGet(AjustesLocal::porDefecto));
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
        AjustesLocal ajustes = repository.findById(AjustesLocal.FILA_UNICA).orElseGet(AjustesLocal::porDefecto);
        AjustesLocalDto actuales = AjustesLocalDto.from(ajustes);
        limpios = limpios.conImagenesDe(actuales);
        List<String> cambiados = AjustesLocalDto.cambios(actuales, limpios);
        limpios.aplicarA(ajustes);
        repository.save(ajustes);
        return cambiados;
    }

    /**
     * Pone (o quita, con null) la imagen de un hueco. Devuelve el nombre de la que habia, para que el
     * controlador borre el fichero.
     */
    @Transactional
    public String cambiarImagen(HuecoImagen hueco, String nombre) {
        AjustesLocal ajustes = repository.findById(AjustesLocal.FILA_UNICA).orElseGet(AjustesLocal::porDefecto);
        String anterior = hueco.leer(ajustes);
        hueco.poner(ajustes, nombre);
        repository.save(ajustes);
        return anterior;
    }

    /** Si el personal tiene que usar la verificacion en dos pasos. Mientras no se diga lo contrario, si. */
    @Transactional(readOnly = true)
    public boolean dosPasosObligatoria() {
        return repository.findById(AjustesLocal.FILA_UNICA).map(AjustesLocal::isDosPasosObligatoria).orElse(true);
    }

    /** Devuelve si ha cambiado (para la auditoria). */
    @Transactional
    public boolean cambiarDosPasosObligatoria(boolean obligatoria) {
        AjustesLocal ajustes = repository.findById(AjustesLocal.FILA_UNICA).orElseGet(AjustesLocal::porDefecto);
        if (ajustes.isDosPasosObligatoria() == obligatoria) {
            return false;
        }
        ajustes.setDosPasosObligatoria(obligatoria);
        repository.save(ajustes);
        return true;
    }

    /**
     * Guarda los ajustes de un bar en piloto, solo si el bar aun no tiene los suyos.
     *
     * @return false si ya los tenia y no se ha tocado nada
     */
    @Transactional
    public boolean prepararPiloto(String nombre) {
        if (repository.existsById(AjustesLocal.FILA_UNICA)) {
            return false;
        }
        repository.save(AjustesLocal.dePiloto(nombre));
        return true;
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
