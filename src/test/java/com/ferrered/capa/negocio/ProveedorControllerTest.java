package com.ferrered.capa.negocio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ferrered.capa.datos.entidades.Proveedor;
import com.ferrered.capa.negocio.util.NegocioException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Pruebas unitarias de RF-10 (proveedores). No necesitan base de datos. */
class ProveedorControllerTest {

    private ProveedorController controller;
    private Proveedor p;

    @BeforeEach
    void preparar() {
        controller = new ProveedorController(null);
        p = new Proveedor();
        p.setRuc("20100000003");
        p.setRazonSocial("Aceros del Sur SAC");
        p.setTelefono("01 456-7890");
        p.setEmail("ventas@acerosdelsur.pe");
    }

    @Test
    void proveedorValidoPasa() {
        assertDoesNotThrow(() -> controller.validar(p));
    }

    @Test
    void rucConMenosDigitosFalla() {
        p.setRuc("2010000000");
        assertThrows(NegocioException.class, () -> controller.validar(p));
    }

    @Test
    void rucConPrefijoInvalidoFalla() {
        p.setRuc("30100000003");
        assertThrows(NegocioException.class, () -> controller.validar(p));
    }

    @Test
    void razonSocialVaciaFalla() {
        p.setRazonSocial(" ");
        NegocioException ex = assertThrows(NegocioException.class, () -> controller.validar(p));
        assertEquals("Ingrese la razón social", ex.getMessage());
    }

    @Test
    void telefonoConLetrasFalla() {
        p.setTelefono("abc123");
        assertThrows(NegocioException.class, () -> controller.validar(p));
    }

    @Test
    void filtraPorRucORazonSocial() {
        p.setIdProveedor(1);
        p.setEstado(true);
        List<Proveedor> lista = List.of(p);
        assertEquals(1, controller.filtrar(lista, "aceros").size());
        assertEquals(1, controller.filtrar(lista, "201000").size());
        assertEquals(0, controller.filtrar(lista, "pinturas").size());
    }
}
