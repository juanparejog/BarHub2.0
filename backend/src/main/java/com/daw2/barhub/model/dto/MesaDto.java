package com.daw2.barhub.model.dto;

import com.daw2.barhub.model.enums.EstadoMesa;
import com.daw2.barhub.model.entity.Mesa;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * La mesa con su estado de verdad: Reservada si la ha reservado el personal; si no, Ocupada mientras
 * tenga la cuenta abierta; si no, Disponible. La nota de la reserva solo sale para el personal.
 */
@NoArgsConstructor
@AllArgsConstructor
@Data
public class MesaDto {
    private Long id;
    private String codigoqr;
    /** Numero que se ve («Mesa 7»). */
    private Integer numero;
    private EstadoMesa estado;

    @JsonProperty("nota_reserva")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String notaReserva;

    /** Sin saber si tiene la cuenta abierta: solo Disponible o Reservada. */
    public static MesaDto from(Mesa mesa) {
        return from(mesa, false, false);
    }

    public static MesaDto from(Mesa mesa, boolean conCuentaAbierta, boolean paraElPersonal) {
        MesaDto dto = null;

        if (mesa != null) {
            dto = new MesaDto();
            dto.setId(mesa.getId());
            dto.setCodigoqr(mesa.getCodigoqr());
            dto.setNumero(mesa.getNumero());
            dto.setEstado(estadoReal(mesa.getEstado(), conCuentaAbierta));
            if (paraElPersonal && mesa.getEstado() == EstadoMesa.RESERVADA) {
                dto.setNotaReserva(mesa.getNotaReserva());
            }
        }

        return dto;
    }

    public static List<MesaDto> from(List<Mesa> mesas) {
        return from(mesas, Set.of(), false);
    }

    public static List<MesaDto> from(List<Mesa> mesas, Set<Long> conCuentaAbierta, boolean paraElPersonal) {
        List<MesaDto> dtos = new ArrayList<>();

        if (mesas != null) {
            for (Mesa mesa : mesas) {
                dtos.add(from(mesa, conCuentaAbierta.contains(mesa.getId()), paraElPersonal));
            }
        }

        return dtos;
    }

    /** Reservada manda; si no, la cuenta abierta la ocupa. Una Ocupada guardada de antes es Disponible. */
    static EstadoMesa estadoReal(EstadoMesa guardado, boolean conCuentaAbierta) {
        if (guardado == EstadoMesa.RESERVADA) {
            return EstadoMesa.RESERVADA;
        }
        return conCuentaAbierta ? EstadoMesa.OCUPADA : EstadoMesa.DISPONIBLE;
    }

    public Mesa to() {
        Mesa mesa = new Mesa();

        mesa.setId(this.id);
        mesa.setCodigoqr(this.codigoqr);
        mesa.setNumero(this.numero);
        mesa.setEstado(this.estado);
        mesa.setNotaReserva(this.notaReserva);

        return mesa;
    }
}
