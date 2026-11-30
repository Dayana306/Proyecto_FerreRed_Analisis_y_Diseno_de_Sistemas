package com.ferrered.capa.datos.conexion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Proporciona conexiones JDBC a PostgreSQL.
 * Uso: try (Connection cn = Conexion.getConexion()) { ... }
 *
 * Orden de búsqueda de la configuración:
 *  1. db.properties en la carpeta desde donde se ejecuta el programa (junto a ferrered.jar).
 *     Permite cambiar usuario/clave/servidor en la ferretería SIN recompilar.
 *  2. db.properties dentro del proyecto (src/main/resources), usado durante el desarrollo.
 */
public final class Conexion {

    private static final String ARCHIVO = "db.properties";
    private static final Properties PROPS = new Properties();

    static {
        try {
            Path externo = Paths.get(ARCHIVO);
            if (Files.isRegularFile(externo)) {
                try (InputStream in = Files.newInputStream(externo)) {
                    PROPS.load(in);
                }
            } else {
                try (InputStream in = Conexion.class.getClassLoader().getResourceAsStream(ARCHIVO)) {
                    if (in == null) {
                        throw new IllegalStateException("No se encontró " + ARCHIVO);
                    }
                    PROPS.load(in);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Error leyendo " + ARCHIVO, e);
        }
    }

    private Conexion() {
    }

    public static Connection getConexion() throws SQLException {
        return DriverManager.getConnection(
                PROPS.getProperty("db.url"),
                PROPS.getProperty("db.user"),
                PROPS.getProperty("db.password"));
    }
}
