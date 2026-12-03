package com.mantenimiento.springItv.config;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Arranque solo para los tests de la capa web (@WebMvcTest) de este paquete.
 * SpringItvApplication declara un @ComponentScan propio que se salta el filtro de
 * @WebMvcTest y carga todos los servicios y repositorios (y con ellos la base de datos).
 * Esta clase usa el escaneo normal de @SpringBootApplication, que sí respeta el filtro.
 */
@SpringBootApplication(scanBasePackages = "com.mantenimiento.springItv")
class AplicacionPruebasWeb {
}
