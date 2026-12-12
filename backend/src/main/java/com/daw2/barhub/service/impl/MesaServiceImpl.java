package com.daw2.barhub.service.impl;

import com.daw2.barhub.mesas.TokenMesa;
import com.daw2.barhub.model.entity.Mesa;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.service.MesaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class MesaServiceImpl implements MesaService {

    /** Numero mas alto que puede llevar una mesa. */
    public static final int NUMERO_MAXIMO = 999;

    @Autowired
    private MesaRepository mesaRepository;

    @Override
    public Mesa save(Mesa entity) {
        // Toda mesa nueva sale con su token de QR
        if (entity.getTokenQr() == null) {
            entity.setTokenQr(TokenMesa.nuevo());
        }
        // Y con su numero: el siguiente al mas alto
        if (entity.getNumero() == null) {
            entity.setNumero(mesaRepository.numeroMasAlto() + 1);
        }
        return mesaRepository.save(entity);
    }

    /**
     * Lo que impide poner este numero a la mesa (null si se puede): tiene que ir de 1 a 999 y no
     * tenerlo otra mesa.
     *
     * @param id la mesa que lo lleva, o null si es nueva
     */
    public String problemaConNumero(Integer numero, Long id) {
        if (numero == null) {
            return null;
        }
        if (numero < 1 || numero > NUMERO_MAXIMO) {
            return "El número de la mesa tiene que ir del 1 al " + NUMERO_MAXIMO + ".";
        }
        boolean repetido = id == null ? mesaRepository.existsByNumero(numero)
                : mesaRepository.existsByNumeroAndIdNot(numero, id);
        return repetido ? "Ya hay otra mesa con el número " + numero + "." : null;
    }

    @Override
    public List<Mesa> findAll() {
        return mesaRepository.findAll();
    }

    @Override
    public Mesa findById(long id) {
        return mesaRepository.findById(id);
    }

    @Override
    public void delete(long id) {
        Mesa mesa = mesaRepository.findById(id);
        if(mesa != null) {
            mesaRepository.delete(mesa);
        }
    }

    @Override
    public Mesa update(long id, Mesa entity) {
        Mesa mesaExistente = mesaRepository.findById(id);

        if(mesaExistente!= null) {
            mesaExistente.setCodigoqr(entity.getCodigoqr());
            mesaExistente.setEstado(entity.getEstado());
            if (entity.getNumero() != null) {
                mesaExistente.setNumero(entity.getNumero());
            }
            return mesaRepository.save(mesaExistente);
        } else {
            return null;
        }
    }
}