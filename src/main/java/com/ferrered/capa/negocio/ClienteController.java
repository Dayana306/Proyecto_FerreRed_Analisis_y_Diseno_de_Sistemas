package com.ferrered.capa.negocio;

import com.ferrered.capa.datos.dao.ClienteDAO;
import com.ferrered.capa.datos.dao.impl.ClienteDAOImpl;
import com.ferrered.capa.datos.entidades.Cliente;
import com.ferrered.capa.negocio.util.NegocioException;
import com.ferrered.capa.negocio.util.Validador;

/**
 * Clientes usados en CUS-04 (incluye "Cliente Varios" por defecto).
 * Responsable: Módulo B - Ventas y Devoluciones.
 */
public class ClienteController {

    private final ClienteDAO clienteDAO;

    public ClienteController() {
        this(new ClienteDAOImpl());
    }

    public ClienteController(ClienteDAO clienteDAO) {
        this.clienteDAO = clienteDAO;
    }

    /** Cliente por defecto de cada venta nueva. */
    public Cliente obtenerClienteVarios() throws Exception {
        Cliente c = clienteDAO.buscarClienteVarios();
        if (c == null) {
            throw new NegocioException("No existe el cliente \"Cliente Varios\". Ejecute 02_datos_prueba.sql");
        }
        return c;
    }

    /** Devuelve el cliente o null si no está registrado. */
    public Cliente buscarPorDocumento(String documento) throws Exception {
        validarDocumento(documento);
        return clienteDAO.buscarPorDocumento(documento.trim());
    }

    /**
     * Registro rápido desde la pantalla de ventas.
     * Con DNI: nombres y apellidos. Con RUC: la razón social va en "nombres" y apellidos queda vacío.
     */
    public Cliente registrarRapido(String documento, String nombres, String apellidos) throws Exception {
        validarDocumento(documento);
        String doc = documento.trim();
        if (Validador.vacio(nombres)) {
            throw new NegocioException(Validador.esRuc(doc) ? "Ingrese la razón social" : "Ingrese los nombres");
        }
        if (nombres.trim().length() > 100 || (apellidos != null && apellidos.trim().length() > 100)) {
            throw new NegocioException("Nombres y apellidos no pueden superar los 100 caracteres");
        }
        if (Validador.esDni(doc) && Validador.vacio(apellidos)) {
            throw new NegocioException("Ingrese los apellidos");
        }
        if (clienteDAO.buscarPorDocumento(doc) != null) {
            throw new NegocioException("Ya existe un cliente con el documento " + doc);
        }
        Cliente c = new Cliente();
        c.setDniRuc(doc);
        c.setNombres(nombres.trim());
        c.setApellidos(Validador.esRuc(doc) || Validador.vacio(apellidos) ? null : apellidos.trim());
        clienteDAO.insertar(c);
        return c;
    }

    private void validarDocumento(String documento) throws NegocioException {
        if (!Validador.esDni(documento) && !Validador.esRuc(documento)) {
            throw new NegocioException("Ingrese un DNI (8 dígitos) o un RUC (11 dígitos)");
        }
    }
}
