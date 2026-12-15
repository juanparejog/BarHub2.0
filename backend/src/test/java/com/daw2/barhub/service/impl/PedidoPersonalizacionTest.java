package com.daw2.barhub.service.impl;

import com.daw2.barhub.ajustes.ReglasDelLocal;
import com.daw2.barhub.auth.repository.UserRepository;
import com.daw2.barhub.factura.Facturacion;
import com.daw2.barhub.model.dto.DetallePedidoDto;
import com.daw2.barhub.model.dto.PedidoDto;
import com.daw2.barhub.model.entity.DetallePedido;
import com.daw2.barhub.model.entity.IngredienteProducto;
import com.daw2.barhub.model.entity.Pedido;
import com.daw2.barhub.model.entity.Producto;
import com.daw2.barhub.model.enums.TipoPedido;
import com.daw2.barhub.model.repository.MesaRepository;
import com.daw2.barhub.model.repository.PedidoRepository;
import com.daw2.barhub.model.repository.ProductoRepository;
import com.daw2.barhub.pago.VerificacionPago;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.daw2.barhub.service.StockService;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Lineas con ingredientes quitados y con nota: lo que el cliente puede pedir y como se guarda. */
@ExtendWith(MockitoExtension.class)
class PedidoPersonalizacionTest {

    private static final Long TORTILLA = 20L;

    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private MesaRepository mesaRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProductoRepository productoRepository;
    @Mock
    private VerificacionPago verificacionPago;
    @Mock
    private ReglasDelLocal reglasDelLocal;

    @Mock
    private StockService stockService;
    @Mock
    private Facturacion facturacion;

    @InjectMocks
    private PedidoServiceImpl servicio;

    private static Producto tortilla() {
        Producto producto = new Producto();
        producto.setId(TORTILLA);
        producto.setNombre("Tortilla");
        producto.setPrecio(3.5);
        producto.indicarIngredientes(List.of(
                new IngredienteProducto("Patata", false),
                new IngredienteProducto("Cebolla", true),
                new IngredienteProducto("Pimiento", true)));
        return producto;
    }

    private static PedidoDto pedido(List<String> sin, String nota) {
        DetallePedidoDto linea = new DetallePedidoDto();
        linea.setIdProducto(TORTILLA);
        linea.setCantidad(2);
        linea.setSin(sin);
        linea.setNota(nota);
        PedidoDto dto = new PedidoDto();
        dto.setTipoPedido(TipoPedido.RECOGER);
        dto.setMetodoPago("efectivo");
        dto.setDetalles(new ArrayList<>(List.of(linea)));
        return dto;
    }

    private DetallePedido crearLinea(List<String> sin, String nota) {
        when(productoRepository.findById(TORTILLA)).thenReturn(Optional.of(tortilla()));
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
        return servicio.crearPedidoSeguro(pedido(sin, nota), null).getDetalles().get(0);
    }

    @Test
    void quitaLosIngredientesQuitablesConSuNombreYEnElOrdenDeLaCartaSinCambiarElPrecio() {
        DetallePedido linea = crearLinea(List.of(" pimiento", "CEBOLLA", "cebolla"), null);

        assertEquals("Cebolla, Pimiento", linea.getSinIngredientes());
        assertEquals(0, new BigDecimal("3.50").compareTo(linea.getPrecioUnitario()));
        assertEquals(List.of("Cebolla", "Pimiento"), DetallePedidoDto.from(linea).getSin());
    }

    @Test
    void sinNadaQueQuitarNiNotaLaLineaQuedaComoSiempre() {
        DetallePedido linea = crearLinea(List.of(), "   ");

        assertNull(linea.getSinIngredientes());
        assertNull(linea.getNota());
        assertTrue(DetallePedidoDto.from(linea).getSin().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Patata", "Jamón", ""})
    void noSePuedeQuitarUnIngredienteQueNoEsQuitableNiUnoQueNoTiene(String ingrediente) {
        when(productoRepository.findById(TORTILLA)).thenReturn(Optional.of(tortilla()));
        PedidoDto dto = pedido(List.of(ingrediente), null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> servicio.crearPedidoSeguro(dto, null));

        assertTrue(error.getMessage().contains("No se puede quitar"));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void laNotaQuedaEnUnaLineaYNoPuedePasarDeCienCaracteres() {
        DetallePedido linea = crearLinea(List.of(), "  poco\n\thecha  <b>porfa</b> ");
        assertEquals("poco hecha <b>porfa</b>", linea.getNota());
    }

    @Test
    void unaNotaDeMasDeCienCaracteresNoSeAcepta() {
        when(productoRepository.findById(TORTILLA)).thenReturn(Optional.of(tortilla()));
        PedidoDto dto = pedido(List.of(), "a".repeat(101));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> servicio.crearPedidoSeguro(dto, null));

        assertTrue(error.getMessage().contains("100 caracteres"));
        verify(pedidoRepository, never()).save(any());
    }
}
