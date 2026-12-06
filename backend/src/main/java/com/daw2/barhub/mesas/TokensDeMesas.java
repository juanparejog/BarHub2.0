package com.daw2.barhub.mesas;

import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.repository.MesaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Al arrancar, da un token de QR a las mesas que aun no lo tienen (las de antes de la 2.2). */
@Slf4j
@Component
public class TokensDeMesas {

    private final MesaRepository mesas;

    public TokensDeMesas(MesaRepository mesas) {
        this.mesas = mesas;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void completar() {
        List<Mesa> sinToken = mesas.findAll().stream().filter(m -> m.getTokenQr() == null).toList();
        sinToken.forEach(m -> m.setTokenQr(TokenMesa.nuevo()));
        mesas.saveAll(sinToken);
        if (!sinToken.isEmpty()) {
            log.info("Token de QR creado para {} mesas", sinToken.size());
        }
    }
}
